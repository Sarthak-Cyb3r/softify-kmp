package com.softify.data.resolvers

import com.softify.core.model.StreamInfo
import com.softify.core.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Desktop `yt-dlp` resolver preferring AAC-LC M4A (`itag 140`) and forwarding
 * exact extracted `http_headers` so googlevideo URLs never fail with mismatched UA 403s.
 */
class YtDlpDesktopResolver {
    suspend fun resolve(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        if (!isValidVideoId(videoId)) return@withContext null
        runCatching {
            val proc = ProcessBuilder(
                "yt-dlp",
                "--no-warnings",
                "-j",
                "-f",
                "bestaudio[ext=m4a]/bestaudio",
                "https://www.youtube.com/watch?v=$videoId",
            ).start()
            Thread {
                runCatching {
                    proc.errorStream.use { err ->
                        val drop = ByteArray(4096)
                        while (err.read(drop) != -1) {
                            // discard stderr without buffering
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
            val outBuf = ByteArrayOutputStream()
            val readerThread = Thread {
                runCatching {
                    proc.inputStream.use { input ->
                        val chunk = ByteArray(8192)
                        var total = 0
                        while (total < MAX_OUTPUT_BYTES) {
                            val n = input.read(chunk, 0, minOf(chunk.size, MAX_OUTPUT_BYTES - total))
                            if (n <= 0) break
                            outBuf.write(chunk, 0, n)
                            total += n
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
            val finished = proc.waitFor(12, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                readerThread.join(500)
                return@withContext null
            }
            readerThread.join(1_000)
            if (proc.exitValue() != 0) return@withContext null
            val raw = outBuf.toString(Charsets.UTF_8.name()).trim()
            if (raw.isEmpty()) return@withContext null
            val obj = HttpClientFactory.json.parseToJsonElement(raw).jsonObject
            val url = obj["url"]?.jsonPrimitive?.content?.takeIf(::isSafeStreamUrl)
                ?: return@withContext null
            val ext = obj["ext"]?.jsonPrimitive?.content?.lowercase().orEmpty()
            val isWebm = ext == "webm" || url.contains("mime=audio%2Fwebm") || url.contains(".webm")
            val headers = buildMap {
                obj["http_headers"]?.jsonObject?.forEach { (k, v) ->
                    val cleanKey = k.trim()
                    val cleanVal = v.jsonPrimitive.content
                    if (cleanKey.lowercase() in ALLOWED_HEADERS &&
                        cleanVal.isNotEmpty() &&
                        cleanVal.none { it == '\r' || it == '\n' }
                    ) {
                        put(cleanKey, cleanVal)
                    }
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

    internal companion object {
        private const val MAX_OUTPUT_BYTES = 1024 * 1024
        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val ALLOWED_HEADERS = setOf("user-agent", "accept", "accept-language", "referer", "origin")

        fun isValidVideoId(id: String): Boolean = VIDEO_ID_REGEX.matches(id)

        fun isSafeStreamUrl(url: String): Boolean = runCatching {
            val uri = URI(url.trim())
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }
}
