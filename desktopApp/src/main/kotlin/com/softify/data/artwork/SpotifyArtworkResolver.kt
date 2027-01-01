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
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves 640x640 album covers strictly from Spotify CDN (`i.scdn.co` / `*.spotifycdn.com`).
 *
 * Uses two sanctioned, zero-bypass paths:
 * 1. Official Spotify Web API Client Credentials (`api.spotify.com/v1/search`) when
 *    Client ID + Secret are configured (no user login required).
 * 2. Zero-auth Spotify oEmbed (`open.spotify.com/oembed`) for known Spotify track IDs/URIs.
 *
 * Never falls back to YouTube Music, JioSaavn, or Monochrome artwork.
 */
class SpotifyArtworkResolver(
    private val http: HttpClient,
    private val clientIdProvider: () -> String,
    private val clientSecretProvider: () -> String,
    private val cacheGet: (String) -> String? = { null },
    private val cachePut: (String, String) -> Unit = { _, _ -> },
    private val spotifyOnlyProvider: () -> Boolean = { true },
) {
    private val memCache = ConcurrentHashMap<String, String>()
    private val missCache = ConcurrentHashMap<String, Long>()
    private val tokenMutex = Mutex()
    private var cachedToken: String? = null
    private var tokenExpiresAtMs: Long = 0L
    private var tokenCredFingerprint: String = ""

    fun hasCredentials(): Boolean =
        clientIdProvider().trim().isNotEmpty() && clientSecretProvider().trim().isNotEmpty()

    fun isStrictSpotifyOnly(): Boolean = spotifyOnlyProvider() && hasCredentials()

    fun cacheKey(track: Track): String {
        val primaryArtist = track.artist
            .split(',', '&', ';', '|')
            .firstOrNull()
            .orEmpty()
        return "${normalizeKey(track.title)}|${normalizeKey(primaryArtist)}"
    }

    /**
     * Returns a track with strictly Spotify artwork when available (or `null` when strict mode
     * is active and no Spotify cover is cached yet).
     */
    fun applyCached(track: Track): Track {
        val existing = track.coverUrl
        if (isSpotifyCoverUrl(existing)) {
            return track.copy(coverUrl = upgradeSpotifyImageUrl(existing!!))
        }
        val key = cacheKey(track)
        val cached = memCache[key] ?: cacheGet(key)?.also { memCache[key] = it }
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

        if (!hasCredentials()) return null

        val lastMiss = missCache[key]
        if (lastMiss != null && System.currentTimeMillis() - lastMiss < MISS_TTL_MS) {
            return null
        }

        val token = getAccessToken() ?: return null
        val found = searchSpotifyCover(token, track)
        if (found != null) {
            val upgraded = upgradeSpotifyImageUrl(found)
            memCache[key] = upgraded
            runCatching { cachePut(key, upgraded) }
            return upgraded
        }
        missCache[key] = System.currentTimeMillis()
        return null
    }

    suspend fun enrichTracks(tracks: List<Track>, maxLookups: Int = 12): List<Track> = coroutineScope {
        if (tracks.isEmpty()) return@coroutineScope tracks
        val pre = tracks.map(::applyCached)
        if (!hasCredentials()) return@coroutineScope pre

        var budget = maxLookups
        val jobs = pre.map { t ->
            if (isSpotifyCoverUrl(t.coverUrl) || budget <= 0) {
                null
            } else {
                budget--
                async { t.id to resolveCoverUrl(t) }
            }
        }.filterNotNull().awaitAll().toMap()

        pre.map { t ->
            val sp = jobs[t.id]
            if (sp != null) t.copy(coverUrl = sp) else t
        }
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

    private suspend fun getAccessToken(): String? = tokenMutex.withLock {
        val cid = clientIdProvider().trim()
        val csec = clientSecretProvider().trim()
        if (cid.isEmpty() || csec.isEmpty()) return@withLock null
        val fp = "$cid:${csec.hashCode()}"
        val now = System.currentTimeMillis()
        if (cachedToken != null && tokenCredFingerprint == fp && now < tokenExpiresAtMs - 30_000L) {
            return@withLock cachedToken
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
            cachedToken = token
            tokenExpiresAtMs = now + expiresSec * 1_000L
            tokenCredFingerprint = fp
            token
        }.getOrNull()
    }

    private suspend fun searchSpotifyCover(token: String, track: Track): String? = runCatching {
        val cleanTitle = cleanTrackTitle(track.title)
        val primaryArtist = track.artist.split(',', '&', ';').firstOrNull().orEmpty().trim()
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
        cachedToken = null
        tokenExpiresAtMs = 0L
        missCache.clear()
    }

    companion object {
        private const val MISS_TTL_MS = 10 * 60_000L

        fun isSpotifyCoverUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val lower = url.lowercase()
            return lower.startsWith("https://i.scdn.co/image/") ||
                lower.startsWith("https://mosaic.scdn.co/") ||
                lower.contains(".spotifycdn.com/image/")
        }

        /** Upgrades Spotify 64x64 / 300x300 cover URLs to crisp 640x640 artwork. */
        fun upgradeSpotifyImageUrl(url: String): String = url
            .replace("ab67616d00004851", "ab67616d0000b273")
            .replace("ab67616d00001e02", "ab67616d0000b273")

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

                    var score = 0
                    val nt = normalizeKey(title)
                    val na = artists.joinToString(" ") { normalizeKey(it) }
                    if (nt == normTitle) score += 60
                    else if (nt.contains(normTitle) || normTitle.contains(nt)) score += 30
                    if (normArtist.isNotEmpty() && na.contains(normArtist)) score += 40
                    if (score > bestScore) {
                        bestScore = score
                        bestUrl = upgradeSpotifyImageUrl(bestImg)
                    }
                }
                bestUrl
            }.getOrNull()

        private fun extractSpotifyTrackId(track: Track): String? {
            val raw = when {
                track.sourceId.startsWith("spotify:track:") -> track.sourceId.removePrefix("spotify:track:")
                track.sourceId.startsWith("sp_") -> track.sourceId.removePrefix("sp_")
                track.id.startsWith("sp_") -> track.id.removePrefix("sp_")
                else -> return null
            }
            return raw.takeIf { it.length == 22 && it.all(Char::isLetterOrDigit) }
        }

        private fun cleanTrackTitle(title: String): String = title
            .replace(Regex("""\(From\s+"[^"]+"\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .trim()
            .ifEmpty { title.trim() }

        private fun normalizeKey(input: String): String = input
            .lowercase()
            .replace(Regex("""\(from\s+"[^"]+"\)"""), " ")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

        internal fun encodeQuery(q: String): String =
            URLEncoder.encode(q, StandardCharsets.UTF_8.name())
    }
}
