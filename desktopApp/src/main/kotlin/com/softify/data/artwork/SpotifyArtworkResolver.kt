package com.softify.data.artwork

import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves 640x640 album covers strictly from Spotify CDN (`i.scdn.co` / `*.spotifycdn.com`).
 *
 * Resolution order (zero API keys or user login required):
 * 1. Keyless Spotify embed anonymous token (`open.spotify.com/embed/api/token`) +
 *    Pathfinder GraphQL `searchDesktop` (`v1/query` GET, `v2/query` POST fallback) —
 *    ported directly from the original Softify Flutter `SpotifyApiService`.
 * 2. Zero-auth Spotify oEmbed (`open.spotify.com/oembed`) for known Spotify track IDs/URIs.
 * 3. Optional official Spotify Web API Client Credentials if keys are supplied.
 *
 * Persists resolved URLs in SQLite so each track is looked up once. Never falls back
 * to YouTube Music, JioSaavn, or Monochrome artwork when Spotify-only mode is enabled.
 */
class SpotifyArtworkResolver(
    private val http: HttpClient,
    private val clientIdProvider: () -> String = { "" },
    private val clientSecretProvider: () -> String = { "" },
    private val cacheGet: (String) -> String? = { null },
    private val cachePut: (String, String) -> Unit = { _, _ -> },
    private val spotifyOnlyProvider: () -> Boolean = { true },
) {
    private val memCache = ConcurrentHashMap<String, String>()
    private val missCache = ConcurrentHashMap<String, Long>()
    private val lookupSemaphore = Semaphore(6)

    private val embedTokenMutex = Mutex()
    @Volatile private var embedToken: String? = null
    @Volatile private var embedTokenExpiresAtMs: Long = 0L

    private val apiTokenMutex = Mutex()
    @Volatile private var apiToken: String? = null
    @Volatile private var apiTokenExpiresAtMs: Long = 0L
    @Volatile private var apiTokenCredFingerprint: String = ""

    fun hasCredentials(): Boolean =
        clientIdProvider().trim().isNotEmpty() && clientSecretProvider().trim().isNotEmpty()

    /** Keyless Spotify Pathfinder is always ready — no API keys or Premium required. */
    fun isReady(): Boolean = true

    fun isStrictSpotifyOnly(): Boolean = spotifyOnlyProvider()

    fun cacheKey(track: Track): String {
        val primaryArtist = track.artist
            .split(',', '&', ';', '|')
            .firstOrNull()
            .orEmpty()
        return "${normalizeKey(track.title)}|${normalizeKey(primaryArtist)}"
    }

    /**
     * Returns a track with strictly Spotify artwork when cached (or `null` when Spotify-only
     * mode is active and the cover hasn't resolved yet).
     */
    fun applyCached(track: Track): Track {
        val existing = track.coverUrl
        if (isSpotifyCoverUrl(existing)) {
            return track.copy(coverUrl = upgradeSpotifyImageUrl(existing!!))
        }
        val key = cacheKey(track)
        val cached = memCache[key] ?: cacheGet(key)?.takeIf(::isSpotifyCoverUrl)?.also { memCache[key] = it }
        if (cached != null) {
            return track.copy(coverUrl = upgradeSpotifyImageUrl(cached))
        }
        return if (isStrictSpotifyOnly()) {
            track.copy(coverUrl = null)
        } else {
            track
        }
    }

    suspend fun resolveCoverUrl(track: Track): String? {
        val existing = track.coverUrl
        if (isSpotifyCoverUrl(existing)) {
            val upgraded = upgradeSpotifyImageUrl(existing!!)
            memCache[cacheKey(track)] = upgraded
            return upgraded
        }

        val key = cacheKey(track)
        if (key == "|") return null

        memCache[key]?.let { return it }
        cacheGet(key)?.takeIf(::isSpotifyCoverUrl)?.let {
            val upgraded = upgradeSpotifyImageUrl(it)
            memCache[key] = upgraded
            return upgraded
        }

        val spotifyId = extractSpotifyTrackId(track)
        if (spotifyId != null) {
            resolveByTrackId(spotifyId)?.let { url ->
                memCache[key] = url
                runCatching { cachePut(key, url) }
                return url
            }
        }

        val lastMiss = missCache[key]
        if (lastMiss != null && System.currentTimeMillis() - lastMiss < MISS_TTL_MS) {
            return null
        }

        val found = lookupSemaphore.withPermit {
            // Double-check cache and miss cache after acquiring semaphore
            memCache[key]?.let { return@withPermit it }
            val recheckMiss = missCache[key]
            if (recheckMiss != null && System.currentTimeMillis() - recheckMiss < MISS_TTL_MS) {
                return@withPermit null
            }
            searchPathfinderCover(track) ?: if (hasCredentials()) {
                getClientCredentialsToken()?.let { token -> searchWebApiCover(token, track) }
            } else {
                null
            }
        }

        if (found != null) {
            val upgraded = upgradeSpotifyImageUrl(found)
            memCache[key] = upgraded
            runCatching { cachePut(key, upgraded) }
            return upgraded
        }
        missCache[key] = System.currentTimeMillis()
        return null
    }

    suspend fun enrichTracks(tracks: List<Track>, maxLookups: Int = 20): List<Track> =
        enrichTracksProgressive(tracks, maxLookups)

    /**
     * Progressively resolves missing Spotify covers and invokes [onUpdate] as each cover lands
     * so UI tiles pop in immediately instead of waiting behind the slowest HTTP call.
     */
    suspend fun enrichTracksProgressive(
        tracks: List<Track>,
        maxLookups: Int = 20,
        onUpdate: ((List<Track>) -> Unit)? = null,
    ): List<Track> = coroutineScope {
        if (tracks.isEmpty()) return@coroutineScope tracks
        val current = tracks.map(::applyCached).toMutableList()
        onUpdate?.invoke(current.toList())

        val seenKeys = mutableSetOf<String>()
        var budget = maxLookups
        val keyToIndices = current.withIndex().groupBy({ cacheKey(it.value) }, { it.index })
        val mutex = Mutex()

        val jobs = current.mapNotNull { t ->
            val key = cacheKey(t)
            if (isSpotifyCoverUrl(t.coverUrl) || budget <= 0 || !seenKeys.add(key)) {
                null
            } else {
                budget--
                async {
                    val resolved = resolveCoverUrl(t) ?: return@async
                    val snapshot = mutex.withLock {
                        val idxs = keyToIndices[key].orEmpty()
                        for (i in idxs) {
                            current[i] = current[i].copy(coverUrl = resolved)
                        }
                        if (onUpdate != null) current.toList() else null
                    }
                    if (snapshot != null) onUpdate?.invoke(snapshot)
                }
            }
        }
        jobs.awaitAll()
        current.toList()
    }

    suspend fun resolveByTrackId(trackId: String): String? = runCatching {
        val body = http.get("https://open.spotify.com/oembed") {
            parameter("url", "https://open.spotify.com/track/$trackId")
        }.bodyAsText()
        val obj = HttpClientFactory.json.parseToJsonElement(body).jsonObject
        val thumb = obj["thumbnail_url"]?.jsonPrimitive?.content ?: return null
        if (!isSpotifyCoverUrl(thumb)) return null
        upgradeSpotifyImageUrl(thumb)
    }.getOrNull()

    private suspend fun getEmbedToken(forceRefresh: Boolean = false): String? = embedTokenMutex.withLock {
        val now = System.currentTimeMillis()
        if (!forceRefresh && embedToken != null && now < embedTokenExpiresAtMs - 45_000L) {
            return@withLock embedToken
        }
        runCatching {
            val resp = http.get(EMBED_TOKEN_ENDPOINT) {
                header("User-Agent", USER_AGENT)
                header("Accept", "application/json")
            }
            if (resp.status != HttpStatusCode.OK) return@runCatching null
            val obj = HttpClientFactory.json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val token = obj["accessToken"]?.jsonPrimitive?.content?.takeIf { it.isNotEmpty() }
                ?: return@runCatching null
            val expMs = obj["accessTokenExpirationTimestampMs"]?.jsonPrimitive?.longOrNull ?: 0L
            embedToken = token
            embedTokenExpiresAtMs = if (expMs > 0L) expMs else now + 20 * 60_000L
            token
        }.getOrNull()
    }

    private suspend fun searchPathfinderCover(track: Track): String? {
        val cleanTitle = cleanTrackTitle(track.title)
        val primaryArtist = track.artist.split(',', '&', ';', '|').firstOrNull().orEmpty().trim()
        val query = if (primaryArtist.isNotEmpty()) "$cleanTitle $primaryArtist" else cleanTitle
        if (query.isBlank()) return null

        var token = getEmbedToken() ?: return null
        val v1 = executePathfinderV1(token, query)
        if (v1 == PathfinderResult.Unauthorized) {
            token = getEmbedToken(forceRefresh = true) ?: return null
            val retry = executePathfinderV1(token, query)
            if (retry is PathfinderResult.Ok) {
                extractBestPathfinderCoverUrl(retry.body, cleanTitle, primaryArtist)?.let { return it }
            }
        } else if (v1 is PathfinderResult.Ok) {
            extractBestPathfinderCoverUrl(v1.body, cleanTitle, primaryArtist)?.let { return it }
        }

        // Fallback to Pathfinder v2 POST (live web-player hash) if v1 hash rotates or returns empty.
        val v2 = executePathfinderV2(token, query)
        if (v2 is PathfinderResult.Ok) {
            return extractBestPathfinderCoverUrl(v2.body, cleanTitle, primaryArtist)
        }
        return null
    }

    private sealed class PathfinderResult {
        data class Ok(val body: String) : PathfinderResult()
        data object Unauthorized : PathfinderResult()
        data object Failed : PathfinderResult()
    }

    private suspend fun executePathfinderV1(token: String, query: String): PathfinderResult = runCatching {
        val variables = buildJsonObject {
            put("searchTerm", query)
            put("offset", 0)
            put("limit", 5)
            put("numberOfTopResults", 5)
            put("includeAudiobooks", false)
        }.toString()
        val extensions = buildJsonObject {
            put(
                "persistedQuery",
                buildJsonObject {
                    put("version", 1)
                    put("sha256Hash", SHA_SEARCH_DESKTOP_V1)
                },
            )
        }.toString()
        val resp = http.get(PATHFINDER_V1_ENDPOINT) {
            parameter("operationName", "searchDesktop")
            parameter("variables", variables)
            parameter("extensions", extensions)
            header("Authorization", "Bearer $token")
            header("User-Agent", USER_AGENT)
            header("Accept", "application/json")
            header("app-platform", "WebPlayer")
        }
        when (resp.status) {
            HttpStatusCode.OK -> PathfinderResult.Ok(resp.bodyAsText())
            HttpStatusCode.Unauthorized -> PathfinderResult.Unauthorized
            else -> PathfinderResult.Failed
        }
    }.getOrDefault(PathfinderResult.Failed)

    private suspend fun executePathfinderV2(token: String, query: String): PathfinderResult = runCatching {
        val body = buildJsonObject {
            put(
                "variables",
                buildJsonObject {
                    put("searchTerm", query)
                    put("offset", 0)
                    put("limit", 5)
                    put("numberOfTopResults", 5)
                    put("includeAudiobooks", false)
                    put("includeArtistHasConcertsField", false)
                    put("includePreReleases", false)
                    put("includeAlbumPreReleases", false)
                    put("includeAuthors", false)
                    put("includeEpisodeContentRatingsV2", false)
                },
            )
            put("operationName", "searchDesktop")
            put(
                "extensions",
                buildJsonObject {
                    put(
                        "persistedQuery",
                        buildJsonObject {
                            put("version", 1)
                            put("sha256Hash", SHA_SEARCH_DESKTOP_V2)
                        },
                    )
                },
            )
        }.toString()
        val resp = http.post(PATHFINDER_V2_ENDPOINT) {
            header("Authorization", "Bearer $token")
            header("User-Agent", USER_AGENT)
            header("Accept", "application/json")
            header("app-platform", "WebPlayer")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        when (resp.status) {
            HttpStatusCode.OK -> PathfinderResult.Ok(resp.bodyAsText())
            HttpStatusCode.Unauthorized -> PathfinderResult.Unauthorized
            else -> PathfinderResult.Failed
        }
    }.getOrDefault(PathfinderResult.Failed)

    private suspend fun getClientCredentialsToken(): String? = apiTokenMutex.withLock {
        val cid = clientIdProvider().trim()
        val csec = clientSecretProvider().trim()
        if (cid.isEmpty() || csec.isEmpty()) return@withLock null
        val fp = "$cid:${csec.hashCode()}"
        val now = System.currentTimeMillis()
        if (apiToken != null && apiTokenCredFingerprint == fp && now < apiTokenExpiresAtMs - 30_000L) {
            return@withLock apiToken
        }
        runCatching {
            val basic = Base64.getEncoder().encodeToString("$cid:$csec".toByteArray(StandardCharsets.UTF_8))
            val text = http.post("https://accounts.spotify.com/api/token") {
                header("Authorization", "Basic $basic")
                contentType(ContentType.Application.FormUrlEncoded)
                setBody("grant_type=client_credentials")
            }.bodyAsText()
            val obj = HttpClientFactory.json.parseToJsonElement(text).jsonObject
            val token = obj["access_token"]?.jsonPrimitive?.content ?: return@runCatching null
            val expiresSec = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3_600L
            apiToken = token
            apiTokenExpiresAtMs = now + expiresSec * 1_000L
            apiTokenCredFingerprint = fp
            token
        }.getOrNull()
    }

    private suspend fun searchWebApiCover(token: String, track: Track): String? = runCatching {
        val cleanTitle = cleanTrackTitle(track.title)
        val primaryArtist = track.artist.split(',', '&', ';', '|').firstOrNull().orEmpty().trim()
        val query = if (primaryArtist.isNotEmpty()) {
            "track:$cleanTitle artist:$primaryArtist"
        } else {
            cleanTitle
        }
        val text = http.get("https://api.spotify.com/v1/search") {
            header("Authorization", "Bearer $token")
            parameter("q", query)
            parameter("type", "track")
            parameter("limit", "5")
        }.bodyAsText()
        extractBestCoverUrl(text, cleanTitle, primaryArtist)
    }.getOrNull()

    fun invalidateToken() {
        embedToken = null
        embedTokenExpiresAtMs = 0L
        apiToken = null
        apiTokenExpiresAtMs = 0L
        missCache.clear()
    }

    companion object {
        private const val EMBED_TOKEN_ENDPOINT = "https://open.spotify.com/embed/api/token"
        private const val PATHFINDER_V1_ENDPOINT = "https://api-partner.spotify.com/pathfinder/v1/query"
        private const val PATHFINDER_V2_ENDPOINT = "https://api-partner.spotify.com/pathfinder/v2/query"
        private const val SHA_SEARCH_DESKTOP_V1 =
            "eef7cc54888d91bdd6802623477873caa3948ae173a0c34fd86827b267e94c03"
        private const val SHA_SEARCH_DESKTOP_V2 =
            "dd4baf2c2759133c5422531bda654eadd8363589991778e0496abb8b9d9a40bc"
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
        private const val MISS_TTL_MS = 10 * 60_000L

        fun isSpotifyCoverUrl(url: String?): Boolean =
            SpotifyArtworkUrls.isSpotifyCoverUrl(url)

        /** Upgrades Spotify 64x64 / 300x300 cover URLs to crisp 640x640 artwork. */
        fun upgradeSpotifyImageUrl(url: String): String =
            SpotifyArtworkUrls.toFullResUrl(url)

        internal fun extractBestPathfinderCoverUrl(
            rawJson: String,
            targetTitle: String,
            targetArtist: String,
        ): String? = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson).jsonObject
            val items = root["data"]?.jsonObject
                ?.get("searchV2")?.jsonObject
                ?.get("tracksV2")?.jsonObject
                ?.get("items")?.jsonArray ?: return null
            val normTitle = normalizeKey(targetTitle)
            val normArtist = normalizeKey(targetArtist)

            var bestUrl: String? = null
            var bestScore = Int.MIN_VALUE
            for (raw in items) {
                val data = raw.jsonObject["item"]?.jsonObject?.get("data")?.jsonObject ?: continue
                val title = data["name"]?.jsonPrimitive?.content.orEmpty()
                val artists = data["artists"]?.jsonObject?.get("items")?.jsonArray
                    ?.mapNotNull { it.jsonObject["profile"]?.jsonObject?.get("name")?.jsonPrimitive?.content }
                    .orEmpty()
                val sources = data["albumOfTrack"]?.jsonObject
                    ?.get("coverArt")?.jsonObject
                    ?.get("sources")?.jsonArray ?: continue
                val bestImg = sources
                    .mapNotNull {
                        val o = it.jsonObject
                        val u = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val w = o["width"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                        u to w
                    }
                    .maxByOrNull { it.second }
                    ?.first ?: continue
                if (!isSpotifyCoverUrl(bestImg)) continue

                val score = scoreCandidate(title, artists, normTitle, normArtist)
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = upgradeSpotifyImageUrl(bestImg)
                }
            }
            bestUrl
        }.getOrNull()

        internal fun extractBestCoverUrl(rawJson: String, targetTitle: String, targetArtist: String): String? =
            runCatching {
                val root = HttpClientFactory.json.parseToJsonElement(rawJson).jsonObject
                val items = root["tracks"]?.jsonObject?.get("items")?.jsonArray ?: return null
                val normTitle = normalizeKey(targetTitle)
                val normArtist = normalizeKey(targetArtist)

                var bestUrl: String? = null
                var bestScore = Int.MIN_VALUE
                for (item in items) {
                    val obj = item.jsonObject
                    val title = obj["name"]?.jsonPrimitive?.content.orEmpty()
                    val artists = obj["artists"]?.jsonArray
                        ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
                        .orEmpty()
                    val images = obj["album"]?.jsonObject?.get("images")?.jsonArray ?: continue
                    val bestImg = images
                        .mapNotNull {
                            val o = it.jsonObject
                            val u = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            val w = o["width"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                            u to w
                        }
                        .maxByOrNull { it.second }
                        ?.first ?: continue
                    if (!isSpotifyCoverUrl(bestImg)) continue

                    val score = scoreCandidate(title, artists, normTitle, normArtist)
                    if (score > bestScore) {
                        bestScore = score
                        bestUrl = upgradeSpotifyImageUrl(bestImg)
                    }
                }
                bestUrl
            }.getOrNull()

        private fun scoreCandidate(
            title: String,
            artists: List<String>,
            normTitle: String,
            normArtist: String,
        ): Int {
            var score = 0
            val nt = normalizeKey(title)
            val na = artists.joinToString(" ") { normalizeKey(it) }
            if (nt == normTitle) score += 60
            else if (nt.contains(normTitle) || normTitle.contains(nt)) score += 30
            if (nt.contains("remix") && !normTitle.contains("remix")) score -= 18
            if (nt.contains("lofi") && !normTitle.contains("lofi")) score -= 18
            if (nt.contains("karaoke") && !normTitle.contains("karaoke")) score -= 25
            if (normArtist.isNotEmpty() && na.contains(normArtist)) score += 40
            return score
        }

        private fun extractSpotifyTrackId(track: Track): String? {
            val raw = when {
                track.sourceId.startsWith("spotify:track:") -> track.sourceId.removePrefix("spotify:track:")
                track.sourceId.startsWith("spotify_") -> track.sourceId.removePrefix("spotify_")
                track.sourceId.startsWith("sp_") -> track.sourceId.removePrefix("sp_")
                track.id.startsWith("spotify_") -> track.id.removePrefix("spotify_")
                track.id.startsWith("sp_") -> track.id.removePrefix("sp_")
                else -> return null
            }
            return raw.takeIf { it.length == 22 && it.all(Char::isLetterOrDigit) }
        }

        private fun cleanTrackTitle(title: String): String = title
            .replace(Regex("""\(From\s+"[^"]+"\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\(feat\.[^)]+\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .trim()
            .ifEmpty { title.trim() }

        private fun normalizeKey(input: String): String = input
            .lowercase()
            .replace(Regex("""\(from\s+"[^"]+"\)"""), " ")
            .replace(Regex("""\(feat\.[^)]+\)"""), " ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
    }
}
