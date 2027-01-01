package com.softify.data.resolvers

import com.softify.core.model.StreamInfo
import com.softify.core.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.TimeUnit

/**
 * Desktop `yt-dlp` resolver preferring AAC-LC M4A (`itag 140`) and forwarding
 * exact extracted `http_headers` so googlevideo URLs never fail with mismatched UA 403s.
 */
class YtDlpDesktopResolver {
    suspend fun resolve(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val proc = ProcessBuilder(
                "yt-dlp",
                "--no-warnings",
                "-j",
                "-f",
                "bestaudio[ext=m4a]/bestaudio",
                "https://www.youtube.com/watch?v=$videoId",
            ).start()
            val finished = proc.waitFor(12, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@withContext null
            }
            if (proc.exitValue() != 0) return@withContext null
            val raw = proc.inputStream.bufferedReader().readText().trim()
            if (raw.isEmpty()) return@withContext null
            val obj = HttpClientFactory.json.parseToJsonElement(raw).jsonObject
            val url = obj["url"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") }
                ?: return@withContext null
            val ext = obj["ext"]?.jsonPrimitive?.content?.lowercase().orEmpty()
            val isWebm = ext == "webm" || url.contains("mime=audio%2Fwebm") || url.contains(".webm")
            val headers = buildMap {
                obj["http_headers"]?.jsonObject?.forEach { (k, v) ->
                    v.jsonPrimitive.content.takeIf { it.isNotEmpty() }?.let { put(k, it) }
                }
            }
            StreamInfo(
                url = url,
                container = if (isWebm) "webm" else "m4a",
                codec = if (isWebm) "opus" else "aac",
                bitrateBps = if (isWebm) 160_000 else 129_000,
                providerName = "yt_dlp (desktop)",
                headers = headers,
            )
        }.getOrNull()
    }
}
