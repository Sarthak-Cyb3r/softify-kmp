package com.softify.data.lyrics

import com.softify.core.model.LyricLine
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
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class LyricsPlusProvider(private val http: HttpClient) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val t = URLEncoder.encode(track.title, StandardCharsets.UTF_8)
        val a = URLEncoder.encode(track.artist.split(',').first().trim(), StandardCharsets.UTF_8)
        val d = if (track.durationMs > 0L) "&duration=${track.durationMs / 1000L}" else ""
        val url = "https://lyricsplus.prjktla.workers.dev/v2/lyrics/get?title=$t&artist=$a$d"
        val raw = http.get(url) { header("User-Agent", "Softify-KMP/5.1") }.bodyAsText()
        val arr = HttpClientFactory.json.parseToJsonElement(raw).jsonObject["lyrics"]?.jsonArray
            ?: return@runCatching null
        val lines = arr.mapNotNull { el ->
            val obj = el.jsonObject
            val time = obj["time"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val text = obj["text"]?.jsonPrimitive?.content?.trim().orEmpty()
            val dur = obj["duration"]?.jsonPrimitive?.longOrNull
            if (text.isEmpty()) null else LyricLine(time, text, dur?.let { time + it })
        }.sortedBy { it.timestampMs }
        if (lines.isEmpty()) return@runCatching null
        SyncedLyrics(
            trackId = track.id,
            lines = lines,
            isSynced = true,
            providerName = "LyricsPlus",
        )
    }.getOrNull()
}
