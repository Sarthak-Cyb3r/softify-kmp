package com.softify.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Probes exact Linux audio output device model (e.g. `Rockerz 421`) via `wpctl` / `pactl`.
 */
object PipeWireDeviceProbe {
    private const val MAX_OUTPUT_BYTES = 64 * 1024

    suspend fun activeSinkName(): String = withContext(Dispatchers.IO) {
        runCommand(listOf("wpctl", "inspect", "@DEFAULT_AUDIO_SINK@"))
            ?.lineSequence()
            ?.firstOrNull { it.contains("node.description") || it.contains("media.name") }
            ?.substringAfter("=")
            ?.trim()
            ?.trim('"')
            ?.takeIf { it.isNotEmpty() }
            ?: runCommand(listOf("pactl", "get-default-sink"))?.trim()?.takeIf { it.isNotEmpty() }
            ?: "System Output"
    }

    private fun runCommand(cmd: List<String>): String? = runCatching {
        val proc = ProcessBuilder(cmd).start()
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
                    val chunk = ByteArray(4096)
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
        if (!proc.waitFor(2, TimeUnit.SECONDS)) {
            proc.destroyForcibly()
            readerThread.join(300)
            return null
        }
        readerThread.join(500)
        if (proc.exitValue() != 0) return null
        outBuf.toString(Charsets.UTF_8.name())
    }.getOrNull()
}
