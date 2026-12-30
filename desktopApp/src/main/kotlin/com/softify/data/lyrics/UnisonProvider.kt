package com.softify.data.lyrics

import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class UnisonProvider(
    private val http: HttpClient,
    private val lrcParser: LrcLibProvider,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val params = buildList {
            add("s=${URLEncoder.encode(track.title, StandardCharsets.UTF_8)}")
            add("a=${URLEncoder.encode(track.artist.split(',').first().trim(), StandardCharsets.UTF_8)}")
            if (!track.album.isNullOrBlank()) {
                add("al=${URLEncoder.encode(track.album, StandardCharsets.UTF_8)}")
            }
            if (track.durationMs > 0L) add("d=${track.durationMs / 1000L}")
            track.videoId?.let { add("v=$it") }
        }.joinToString("&")
        val raw = http.get("https://unison.betterlyrics.org/getLyrics?$params") {
            header("User-Agent", "Softify-KMP/5.1")
        }.bodyAsText()
        val obj = HttpClientFactory.json.parseToJsonElement(raw).jsonObject
        val lrc = obj["lrc"]?.jsonPrimitive?.content?.trim()
            ?: obj["syncedLyrics"]?.jsonPrimitive?.content?.trim()
        if (!lrc.isNullOrEmpty()) {
            val lines = lrcParser.parseLrc(lrc)
            if (lines.isNotEmpty()) {
                return@runCatching SyncedLyrics(
                    trackId = track.id,
                    lines = lines,
                    rawLrc = lrc,
                    isSynced = true,
                    providerName = "Unison",
                )
            }
        }
        null
    }.getOrNull()
}
