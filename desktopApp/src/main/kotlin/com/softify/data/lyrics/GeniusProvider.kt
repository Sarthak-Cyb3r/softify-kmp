package com.softify.data.lyrics

import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLEncoder

/**
 * Strictly matched Genius lyrics fallback (Rust matcher >= 0.68).
 */
class GeniusProvider(
    private val http: HttpClient,
    private val scoreMatch: (Track, String, String, Long, String) -> Float,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val primary = track.artist.split(',', '&', '/').firstOrNull()?.trim().orEmpty()
        val q = URLEncoder.encode("${track.title} $primary".trim(), "UTF-8")
        val raw = http.get("https://genius.com/api/search/multi?q=$q") {
            header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36")
        }.bodyAsText()
        val sections = HttpClientFactory.json.parseToJsonElement(raw)
            .jsonObject["response"]?.jsonObject?.get("sections")?.jsonArray ?: return@runCatching null

        var bestPath: String? = null
        var bestScore = 0.68f
        for (sec in sections) {
            val sObj = sec.jsonObject
            if (sObj["type"]?.jsonPrimitive?.content != "song") continue
            val hits = sObj["hits"]?.jsonArray ?: continue
            for (h in hits.take(6)) {
                val res = h.jsonObject["result"]?.jsonObject ?: continue
                val path = res["path"]?.jsonPrimitive?.content ?: continue
                if (!isSafeGeniusPath(path)) continue
                val title = res["title"]?.jsonPrimitive?.content.orEmpty()
                val artist = res["artist_names"]?.jsonPrimitive?.content.orEmpty()
                val sc = scoreMatch(track, title, artist, 0L, "")
                if (sc >= bestScore) {
                    bestScore = sc
                    bestPath = path
                }
            }
        }
        val path = bestPath?.takeIf(::isSafeGeniusPath) ?: return@runCatching null
        val html = http.get("https://genius.com$path") {
            header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36")
        }.bodyAsText()
        val regex = Regex("""<div[^>]*data-lyrics-container="true"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL))
        val text = regex.findAll(html).joinToString("\n") { m ->
            m.groupValues[1]
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("&#039;", "'")
                .replace("&apos;", "'")
                .trim()
        }.trim()
        if (text.isBlank()) return@runCatching null
        SyncedLyrics(
            trackId = track.id,
            lines = emptyList(),
            plainLyrics = text,
            isSynced = false,
            providerName = "Genius",
        )
    }.getOrNull()

    internal companion object {
        fun isSafeGeniusPath(path: String): Boolean {
            if (!path.startsWith("/") || path.startsWith("//") || path.contains('\\') || path.any { it.code < 0x20 }) {
                return false
            }
            return runCatching {
                val uri = URI("https://genius.com$path")
                uri.scheme.equals("https", ignoreCase = true) &&
                    uri.host.equals("genius.com", ignoreCase = true) &&
                    uri.userInfo == null &&
                    uri.port == -1
            }.getOrDefault(false)
        }
    }
}
