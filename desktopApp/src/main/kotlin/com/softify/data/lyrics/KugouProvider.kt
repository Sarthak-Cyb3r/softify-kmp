package com.softify.data.lyrics

import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

class KugouProvider(
    private val http: HttpClient,
    private val lrcParser: LrcLibProvider,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val kw = URLEncoder.encode("${track.title} ${track.artist.split(',').first().trim()}", StandardCharsets.UTF_8)
        val dur = track.durationMs.coerceAtLeast(0L)
        val searchRaw = http.get("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=$kw&duration=$dur")
            .bodyAsText()
        val first = HttpClientFactory.json.parseToJsonElement(searchRaw)
            .jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@runCatching null
        val id = first["id"]?.jsonPrimitive?.content ?: return@runCatching null
        val key = first["accesskey"]?.jsonPrimitive?.content ?: return@runCatching null
        val dlRaw = http.get("https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$key&fmt=lrc&charset=utf8")
            .bodyAsText()
        val b64 = HttpClientFactory.json.parseToJsonElement(dlRaw)
            .jsonObject["content"]?.jsonPrimitive?.content ?: return@runCatching null
        val lrc = String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8)
        val lines = lrcParser.parseLrc(lrc)
        if (lines.isEmpty()) return@runCatching null
        SyncedLyrics(
            trackId = track.id,
            lines = lines,
            rawLrc = lrc,
            isSynced = true,
            providerName = "Kugou",
        )
    }.getOrNull()
}
