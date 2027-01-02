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
import kotlin.math.abs

class SimpMusicProvider(
    private val http: HttpClient,
    private val lrcParser: LrcLibProvider,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val vid = track.videoId ?: return@runCatching null
        val raw = http.get("https://api-lyrics.simpmusic.org/v1/$vid") {
            header("User-Agent", "Softify-KMP/5.1")
        }.bodyAsText()
        val data = HttpClientFactory.json.parseToJsonElement(raw).jsonObject["data"]?.jsonArray
            ?: return@runCatching null
        val targetSec = track.durationMs / 1000.0
        var plainCandidate: SyncedLyrics? = null
        for (item in data) {
            val obj = item.jsonObject
            val dur = obj["duration"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
            if (targetSec > 30.0 && dur > 0.0 && abs(dur - targetSec) > 25.0) continue
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.trim()
            val plain = obj["plainLyrics"]?.jsonPrimitive?.content?.trim()
            if (!synced.isNullOrEmpty()) {
                val lines = lrcParser.parseLrc(synced)
                if (lines.isNotEmpty()) {
                    return@runCatching SyncedLyrics(
                        trackId = track.id,
                        lines = lines,
                        plainLyrics = plain,
                        rawLrc = synced,
                        isSynced = true,
                        providerName = "SimpMusic",
                    )
                }
            } else if (plainCandidate == null && !plain.isNullOrEmpty()) {
                plainCandidate = SyncedLyrics(
                    trackId = track.id,
                    lines = emptyList(),
                    plainLyrics = plain,
                    isSynced = false,
                    providerName = "SimpMusic (Plain)",
                )
            }
        }
        plainCandidate
    }.getOrNull()
}
