package com.softify.data.importer

import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import com.softify.data.artwork.SpotifyArtworkUrls
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import java.net.URI
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

enum class SpotifyEntityType { PLAYLIST, ALBUM, TRACK }

data class SpotifyEntityRef(val id: String, val type: SpotifyEntityType)

data class ImportedSpotifyCollection(
    val id: String,
    val name: String,
    val description: String? = null,
    val coverUrl: String? = null,
    val tracks: List<Track> = emptyList(),
    val notice: String? = null,
)

/**
 * Keyless, rate-limit-free Spotify playlist / album / track importer ported directly
 * from the original Softify Flutter `KeylessSpotifyImporter`.
 *
 * Uses `open.spotify.com/embed/{type}/{id}` (`__NEXT_DATA__` session token + metadata)
 * and paginates full 10,000+ track playlists via Pathfinder GraphQL `fetchPlaylist`.
 * Zero API keys, zero OAuth login, zero Premium requirement.
 */
class KeylessSpotifyImporter(
    private val http: HttpClient,
) {
    private val tokenMutex = Mutex()
    @Volatile private var sessionToken: String? = null
    @Volatile private var sessionExpiresAtMs: Long = 0L

    suspend fun importFromUrl(
        urlOrId: String,
        onProgress: ((loaded: Int, total: Int?) -> Unit)? = null,
    ): ImportedSpotifyCollection {
        var clean = urlOrId.trim()
        require(clean.isNotEmpty()) { "Paste a Spotify playlist, album, or track link." }

        if (isSpotifyShortLink(clean)) {
            runCatching {
                val resp = http.get(clean) { header("User-Agent", USER_AGENT) }
                val finalUrl = resp.call.request.url.toString()
                if (isAllowedSpotifyHost(finalUrl)) {
                    clean = finalUrl
                }
            }
        }

        val entity = parseSpotifyEntity(clean)
            ?: throw IllegalArgumentException("Unrecognized Spotify link or ID.")

        return when (entity.type) {
            SpotifyEntityType.ALBUM -> fetchEmbedEntity("album", entity.id)
            SpotifyEntityType.TRACK -> fetchEmbedEntity("track", entity.id)
            SpotifyEntityType.PLAYLIST -> fetchPlaylist(entity.id, onProgress)
        }
    }

    private suspend fun fetchPlaylist(
        playlistId: String,
        onProgress: ((loaded: Int, total: Int?) -> Unit)?,
    ): ImportedSpotifyCollection {
        val base = runCatching { fetchEmbedEntity("playlist", playlistId) }.getOrNull()
            ?: fetchOEmbed(playlistId)

        val token = getBestToken()
        if (token != null) {
            val full = runCatching { fetchPlaylistViaPathfinder(playlistId, token, onProgress) }.getOrNull()
            if (!full.isNullOrEmpty()) {
                return base.copy(tracks = full)
            }
        }
        val notice = if (base.tracks.size >= 100) {
            "Loaded first ${base.tracks.size} tracks (embed fallback)."
        } else {
            null
        }
        onProgress?.invoke(base.tracks.size, base.tracks.size)
        return base.copy(notice = notice)
    }

    private suspend fun fetchEmbedEntity(kind: String, id: String): ImportedSpotifyCollection {
        val html = http.get("https://open.spotify.com/embed/$kind/$id") {
            header("User-Agent", USER_AGENT)
        }.bodyAsText()
        val parsed = parseEmbedHtml(kind, id, html)
            ?: throw IllegalStateException("Could not parse Spotify $kind metadata.")
        parsed.sessionToken?.let { tok ->
            sessionToken = tok
            sessionExpiresAtMs = parsed.sessionExpiryMs
        }
        return parsed.collection
    }

    private suspend fun fetchOEmbed(playlistId: String): ImportedSpotifyCollection {
        val body = http.get("https://open.spotify.com/oembed") {
            parameter("url", "https://open.spotify.com/playlist/$playlistId")
        }.bodyAsText()
        val obj = HttpClientFactory.json.parseToJsonElement(body).jsonObject
        val title = obj["title"]?.jsonPrimitive?.content ?: "Imported Spotify Playlist"
        val thumb = obj["thumbnail_url"]?.jsonPrimitive?.content?.let(SpotifyArtworkUrls::toFullResUrl)
        return ImportedSpotifyCollection(
            id = playlistId,
            name = title,
            coverUrl = thumb,
            notice = "Metadata loaded from oEmbed; paste a public playlist link to read tracks.",
        )
    }

    private suspend fun fetchPlaylistViaPathfinder(
        playlistId: String,
        initialToken: String,
        onProgress: ((loaded: Int, total: Int?) -> Unit)?,
    ): List<Track> {
        val out = mutableListOf<Track>()
        var offset = 0
        var totalCount: Int? = null
        var token = initialToken
        var refreshed = false

        while (out.size < MAX_TRACKS) {
            val variables = buildJsonObject {
                put("uri", "spotify:playlist:$playlistId")
                put("offset", offset)
                put("limit", PAGE_SIZE)
                put("enableWatchFeedEntrypoint", false)
            }.toString()
            val extensions = buildJsonObject {
                put(
                    "persistedQuery",
                    buildJsonObject {
                        put("version", 1)
                        put("sha256Hash", SHA_FETCH_PLAYLIST)
                    },
                )
            }.toString()

            var resp = http.get(PATHFINDER_V1_URL) {
                parameter("operationName", "fetchPlaylist")
                parameter("variables", variables)
                parameter("extensions", extensions)
                header("Authorization", "Bearer $token")
                header("User-Agent", USER_AGENT)
                header("Accept", "application/json")
                header("app-platform", "WebPlayer")
            }
            if (resp.status == HttpStatusCode.Unauthorized && !refreshed) {
                refreshed = true
                token = fetchEmbedToken() ?: break
                resp = http.get(PATHFINDER_V1_URL) {
                    parameter("operationName", "fetchPlaylist")
                    parameter("variables", variables)
                    parameter("extensions", extensions)
                    header("Authorization", "Bearer $token")
                    header("User-Agent", USER_AGENT)
                    header("Accept", "application/json")
                    header("app-platform", "WebPlayer")
                }
            }
            if (resp.status != HttpStatusCode.OK) break

            val page = parsePathfinderPlaylistPage(resp.bodyAsText())
            totalCount = totalCount ?: page.totalCount
            if (page.tracks.isEmpty()) break
            out.addAll(page.tracks)
            offset += page.rawCount
            onProgress?.invoke(out.size, totalCount)
            if (totalCount != null && offset >= totalCount) break
            if (page.rawCount < PAGE_SIZE) break
        }
        return out
    }

    private suspend fun getBestToken(): String? = tokenMutex.withLock {
        val now = System.currentTimeMillis()
        if (sessionToken != null && now < sessionExpiresAtMs - 30_000L) {
            return@withLock sessionToken
        }
        fetchEmbedToken() ?: sessionToken
    }

    private suspend fun fetchEmbedToken(): String? = runCatching {
        val resp = http.get(EMBED_TOKEN_URL) {
            header("User-Agent", USER_AGENT)
            header("Accept", "application/json")
        }
        if (resp.status != HttpStatusCode.OK) return@runCatching null
        val obj = HttpClientFactory.json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val tok = obj["accessToken"]?.jsonPrimitive?.content?.takeIf { it.isNotEmpty() } ?: return@runCatching null
        val exp = obj["accessTokenExpirationTimestampMs"]?.jsonPrimitive?.longOrNull ?: 0L
        sessionToken = tok
        sessionExpiresAtMs = if (exp > 0L) exp else System.currentTimeMillis() + 20 * 60_000L
        tok
    }.getOrNull()

    companion object {
        private const val PAGE_SIZE = 100
        private const val MAX_TRACKS = 10_000
        private const val EMBED_TOKEN_URL = "https://open.spotify.com/embed/api/token"
        private const val PATHFINDER_V1_URL = "https://api-partner.spotify.com/pathfinder/v1/query"
        private const val SHA_FETCH_PLAYLIST =
            "a65e12194ed5fc443a1cdebed5fabe33ca5b07b987185d63c72483867ad13cb4"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

        internal data class ParsedEmbed(
            val collection: ImportedSpotifyCollection,
            val sessionToken: String?,
            val sessionExpiryMs: Long,
        )

        internal data class PathfinderPage(
            val tracks: List<Track>,
            val rawCount: Int,
            val totalCount: Int?,
        )

        internal fun isSpotifyShortLink(raw: String): Boolean = runCatching {
            val uri = URI(raw.trim())
            val host = uri.host?.lowercase() ?: return false
            uri.scheme?.equals("https", ignoreCase = true) == true &&
                host == "spotify.link" &&
                uri.userInfo == null
        }.getOrDefault(false)

        private fun isAllowedSpotifyHost(raw: String): Boolean = runCatching {
            val uri = URI(raw.trim())
            val host = uri.host?.lowercase() ?: return false
            uri.scheme?.equals("https", ignoreCase = true) == true &&
                (host == "open.spotify.com" || host == "spotify.link") &&
                uri.userInfo == null
        }.getOrDefault(false)

        fun parseSpotifyEntity(input: String): SpotifyEntityRef? {
            val clean = input.trim()
            if (clean.isEmpty()) return null
            Regex("""spotify:(playlist|album|track):([a-zA-Z0-9]+)""").find(clean)?.let { m ->
                return SpotifyEntityRef(m.groupValues[2], typeOf(m.groupValues[1]))
            }
            Regex("""open\.spotify\.com/(?:[^?\s]*/)?(playlist|album|track)/([a-zA-Z0-9]+)""").find(clean)?.let { m ->
                return SpotifyEntityRef(m.groupValues[2], typeOf(m.groupValues[1]))
            }
            if (Regex("""^[a-zA-Z0-9]{22}$""").matches(clean)) {
                return SpotifyEntityRef(clean, SpotifyEntityType.PLAYLIST)
            }
            return null
        }

        private fun typeOf(kind: String): SpotifyEntityType = when (kind.lowercase()) {
            "album" -> SpotifyEntityType.ALBUM
            "track" -> SpotifyEntityType.TRACK
            else -> SpotifyEntityType.PLAYLIST
        }

        internal fun parseEmbedHtml(kind: String, id: String, html: String): ParsedEmbed? = runCatching {
            val match = Regex("""<script id="__NEXT_DATA__" type="application/json">([^<]+)</script>""")
                .find(html) ?: return null
            val root = HttpClientFactory.json.parseToJsonElement(match.groupValues[1]).jsonObject
            val state = root["props"]?.jsonObject?.get("pageProps")?.jsonObject?.get("state")?.jsonObject
                ?: return null
            val session = state["settings"]?.jsonObject?.get("session")?.jsonObject
            val tok = session?.get("accessToken")?.jsonPrimitive?.content
            val exp = session?.get("accessTokenExpirationTimestampMs")?.jsonPrimitive?.longOrNull
                ?: (System.currentTimeMillis() + 20 * 60_000L)
            val entity = state["data"]?.jsonObject?.get("entity")?.jsonObject ?: return null

            val name = entity["name"]?.jsonPrimitive?.content
                ?: entity["title"]?.jsonPrimitive?.content
                ?: "Imported Spotify Playlist"
            val desc = entity["subtitle"]?.jsonPrimitive?.content
            val cover = extractLargestImage(entity["coverArt"]?.jsonObject?.get("sources")?.jsonArray)
                ?: extractLargestImage(entity["visualIdentity"]?.jsonObject?.get("image")?.jsonArray)

            val tracks = mutableListOf<Track>()
            val rawList = entity["trackList"]?.jsonArray
            if (rawList != null) {
                for (el in rawList) {
                    val t = el as? JsonObject ?: continue
                    val uri = t["uri"]?.jsonPrimitive?.content.orEmpty()
                    val tId = uri.substringAfterLast(':').ifBlank { "${id}_${tracks.size}" }
                    val title = t["title"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val artist = t["subtitle"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { "Unknown Artist" }
                    val dur = t["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                    val tCover = extractLargestImage(
                        t["albumOfTrack"]?.jsonObject?.get("coverArt")?.jsonObject?.get("sources")?.jsonArray,
                    ) ?: extractLargestImage(t["coverArt"]?.jsonObject?.get("sources")?.jsonArray)
                        ?: cover
                    val album = t["albumOfTrack"]?.jsonObject?.get("name")?.jsonPrimitive?.content
                        ?: t["album"]?.jsonObject?.get("name")?.jsonPrimitive?.content
                    tracks.add(
                        Track(
                            id = "spotify_$tId",
                            sourceId = "spotify_$tId",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = dur,
                            coverUrl = tCover?.let(SpotifyArtworkUrls::toFullResUrl),
                        ),
                    )
                }
            } else if (kind == "track") {
                val artist = entity["artists"]?.jsonArray
                    ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
                    ?.joinToString(", ")
                    ?.ifBlank { desc } ?: "Unknown Artist"
                val dur = entity["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                tracks.add(
                    Track(
                        id = "spotify_$id",
                        sourceId = "spotify_$id",
                        title = name,
                        artist = artist,
                        durationMs = dur,
                        coverUrl = cover?.let(SpotifyArtworkUrls::toFullResUrl),
                    ),
                )
            }

            ParsedEmbed(
                collection = ImportedSpotifyCollection(
                    id = id,
                    name = name,
                    description = desc,
                    coverUrl = cover?.let(SpotifyArtworkUrls::toFullResUrl),
                    tracks = tracks,
                ),
                sessionToken = tok,
                sessionExpiryMs = exp,
            )
        }.getOrNull()

        internal fun parsePathfinderPlaylistPage(rawJson: String): PathfinderPage = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson).jsonObject
            val content = root["data"]?.jsonObject
                ?.get("playlistV2")?.jsonObject
                ?.get("content")?.jsonObject ?: return PathfinderPage(emptyList(), 0, null)
            val total = content["totalCount"]?.jsonPrimitive?.intOrNull
            val items = content["items"]?.jsonArray ?: return PathfinderPage(emptyList(), 0, total)
            val out = mutableListOf<Track>()
            for (el in items) {
                val data = el.jsonObject["itemV2"]?.jsonObject?.get("data")?.jsonObject ?: continue
                if (data["__typename"]?.jsonPrimitive?.content == "Episode") continue
                val title = data["name"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (title.isEmpty()) continue
                val uri = data["uri"]?.jsonPrimitive?.content.orEmpty()
                val tId = uri.substringAfterLast(':')
                if (tId.isBlank()) continue
                val artists = data["artists"]?.jsonObject?.get("items")?.jsonArray
                    ?.mapNotNull { it.jsonObject["profile"]?.jsonObject?.get("name")?.jsonPrimitive?.content }
                    ?.joinToString(", ")
                    ?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
                val albumObj = data["albumOfTrack"]?.jsonObject
                val albumName = albumObj?.get("name")?.jsonPrimitive?.content
                val cover = extractLargestImage(albumObj?.get("coverArt")?.jsonObject?.get("sources")?.jsonArray)
                val durMs = data["trackDuration"]?.jsonObject?.get("totalMilliseconds")?.jsonPrimitive?.longOrNull
                    ?: data["duration"]?.jsonObject?.get("totalMilliseconds")?.jsonPrimitive?.longOrNull
                    ?: 0L
                out.add(
                    Track(
                        id = "spotify_$tId",
                        sourceId = "spotify_$tId",
                        title = title,
                        artist = artists,
                        album = albumName,
                        durationMs = durMs,
                        coverUrl = cover?.let(SpotifyArtworkUrls::toFullResUrl),
                    ),
                )
            }
            PathfinderPage(tracks = out, rawCount = items.size, totalCount = total)
        }.getOrDefault(PathfinderPage(emptyList(), 0, null))

        private fun extractLargestImage(sources: JsonArray?): String? {
            if (sources == null || sources.isEmpty()) return null
            return sources.mapNotNull {
                val o = it as? JsonObject ?: return@mapNotNull null
                val u = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val w = o["width"]?.jsonPrimitive?.intOrNull ?: o["height"]?.jsonPrimitive?.intOrNull ?: 0
                u to w
            }.maxByOrNull { it.second }?.first
        }
    }
}
