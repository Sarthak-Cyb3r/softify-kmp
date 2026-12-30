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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Strictly matched JioSaavn studio lyrics (Rust matcher >= 0.68 prevents Prince/Veer-Zaara collisions).
 */
class SaavnLyricsProvider(
    private val http: HttpClient,
    private val scoreMatch: (Track, String, String, Long, String) -> Float,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val primary = track.artist.split(',', '&', '/').firstOrNull()?.trim().orEmpty()
        val q = URLEncoder.encode("${track.title} $primary".trim(), StandardCharsets.UTF_8)
        val searchRaw = http.get("https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=8&p=1&q=$q") {
            header("User-Agent", "Mozilla/5.0")
        }.bodyAsText()
        val results = HttpClientFactory.json.parseToJsonElement(searchRaw).jsonObject["results"]?.jsonArray
            ?: return@runCatching null

        var bestPid: String? = null
        var bestScore = 0.68f
        for (el in results) {
            val obj = el.jsonObject
            val mi = obj["more_info"]?.jsonObject ?: continue
            val title = unescape(obj["title"]?.jsonPrimitive?.content.orEmpty())
            val album = unescape(mi["album"]?.jsonPrimitive?.content.orEmpty())
            val durMs = (mi["duration"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) * 1000L
            val artists = mi["artistMap"]?.jsonObject?.get("primary_artists")?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.let(::unescape) }
                ?.joinToString(", ").orEmpty()
            val sc = scoreMatch(track, title, artists, durMs, album)
            val hasLyrics = mi["has_lyrics"]?.jsonPrimitive?.content == "true"
            val weighted = sc + if (hasLyrics) 0.04f else 0f
            if (sc >= 0.68f && weighted >= bestScore) {
                val lid = mi["lyrics_id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
                bestPid = lid ?: obj["id"]?.jsonPrimitive?.content
                bestScore = weighted
            }
        }
        val pid = bestPid ?: return@runCatching null
        val lyrRaw = http.get("https://www.jiosaavn.com/api.php?__call=lyrics.getLyrics&ctx=web6dot0&api_version=4&_format=json&_marker=0&lyrics_id=$pid") {
            header("User-Agent", "Mozilla/5.0")
        }.bodyAsText()
        val raw = HttpClientFactory.json.parseToJsonElement(lyrRaw).jsonObject["lyrics"]?.jsonPrimitive?.content
            ?: return@runCatching null
        val clean = unescape(raw.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n").replace(Regex("<[^>]+>"), ""))
        if (clean.isBlank()) return@runCatching null
        SyncedLyrics(
            trackId = track.id,
            lines = emptyList(),
            plainLyrics = clean,
            isSynced = false,
            providerName = "JioSaavn",
        )
    }.getOrNull()

    private fun unescape(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .trim()
}
