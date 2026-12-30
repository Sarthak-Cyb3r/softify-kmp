package com.softify.data.resolvers

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.withTimeoutOrNull

enum class ServerProbeStatus {
    REACHABLE,
    AUTH_REQUIRED,
    RATE_LIMITED,
    UNREACHABLE,
}

data class ServerProbeResult(
    val status: ServerProbeStatus,
    val httpCode: Int? = null,
    val latencyMs: Long = 0L,
)

/**
 * Pure Ktor health prober for user-configured Monochrome FLAC servers.
 * Compatible with Conductor v2, Streamer (HiFi API), and Relay endpoints.
 */
object MonochromeServerProbe {
    private const val PROBE_TIMEOUT_MS = 3_000L

    private val probePaths = listOf(
        "/catalog/search/tracks?q=test&limit=1",
        "/search/?s=test",
        "/search?q=test&n=1",
    )

    suspend fun probe(http: HttpClient, url: String): ServerProbeResult {
        val base = url.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return ServerProbeResult(status = ServerProbeStatus.UNREACHABLE, httpCode = null, latencyMs = 0L)
        }

        val overallStart = System.currentTimeMillis()
        var lastHttpCode: Int? = null

        for (path in probePaths) {
            val attemptStart = System.currentTimeMillis()
            val code = withTimeoutOrNull(PROBE_TIMEOUT_MS) {
                runCatching {
                    val response = http.get("$base$path") {
                        header(HttpHeaders.Accept, "application/json")
                        header(HttpHeaders.UserAgent, "Softify/5.0")
                    }
                    response.status.value
                }.getOrNull()
            }
            val elapsed = (System.currentTimeMillis() - attemptStart).coerceAtLeast(0L)

            if (code != null) {
                lastHttpCode = code
                when {
                    code in 200..299 -> return ServerProbeResult(ServerProbeStatus.REACHABLE, code, elapsed)
                    code == 401 || code == 403 -> return ServerProbeResult(ServerProbeStatus.AUTH_REQUIRED, code, elapsed)
                    code == 429 -> return ServerProbeResult(ServerProbeStatus.RATE_LIMITED, code, elapsed)
                }
            }
        }

        val totalElapsed = (System.currentTimeMillis() - overallStart).coerceAtLeast(0L)
        return ServerProbeResult(ServerProbeStatus.UNREACHABLE, lastHttpCode, totalElapsed)
    }
}
