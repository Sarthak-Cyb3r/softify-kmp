package com.softify.data.recommend

import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Queries YouTube Music's real Up-Next / Song Radio (`RDAMVM<videoId>`) endpoint
 * to obtain collaborative-filtering radio neighbors for a seed track.
 */
class YtMusicRadioProvider(
    private val http: HttpClient,
) {
    suspend fun fetchUpNext(videoId: String, limit: Int = 20): List<Track> {
        val clean = videoId.removePrefix("ytm_").removePrefix("yt_").trim()
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            val body = buildJsonObject {
                put(
                    "context",
                    buildJsonObject {
                        put(
                            "client",
                            buildJsonObject {
                                put("clientName", "WEB_REMIX")
                                put("clientVersion", "1.20260707.12.00")
                                put("hl", "en")
                                put("gl", "US")
                            },
                        )
                    },
                )
                put("videoId", clean)
                put("playlistId", "RDAMVM$clean")
                put("isAudioOnly", true)
            }
            val raw = http.post("https://music.youtube.com/youtubei/v1/next?prettyPrint=false") {
                header("Content-Type", "application/json")
                header("User-Agent", USER_AGENT)
                setBody(body.toString())
            }.bodyAsText()
            parsePlaylistPanel(raw, excludeVideoId = clean, limit = limit)
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

        fun parsePlaylistPanel(rawJson: String, excludeVideoId: String? = null, limit: Int = 20): List<Track> =
            runCatching {
                val root = HttpClientFactory.json.parseToJsonElement(rawJson)
                val renderers = mutableListOf<JsonObject>()
                collectPanelVideos(root, renderers)
                val out = mutableListOf<Track>()
                val seen = mutableSetOf<String>()
                for (vr in renderers) {
                    if (out.size >= limit) break
                    val vid = vr["videoId"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (vid.isEmpty() || vid == excludeVideoId || !seen.add(vid)) continue
                    val title = vr["title"]?.jsonObject?.get("runs")?.jsonArray
                        ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                        ?.joinToString("")
                        ?.trim()
                        .orEmpty()
                    if (title.isEmpty()) continue
                    val bylineRuns = vr["longBylineText"]?.jsonObject?.get("runs")?.jsonArray
                        ?: vr["shortBylineText"]?.jsonObject?.get("runs")?.jsonArray
                    val byline = bylineRuns
                        ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                        ?.joinToString("")
                        ?.trim()
                        .orEmpty()
                    val parts = byline.split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
                    val artist = parts.firstOrNull() ?: "Unknown"
                    val album = if (parts.size >= 2) parts[1] else null
                    val durText = vr["lengthText"]?.jsonObject?.get("runs")?.jsonArray
                        ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content
                    val durMs = durText?.let(::parseDurationMs) ?: 0L
                    val cover = vr["thumbnail"]?.jsonObject
                        ?.get("thumbnails")?.jsonArray
                        ?.lastOrNull()?.jsonObject
                        ?.get("url")?.jsonPrimitive?.content
                    out.add(
                        Track(
                            id = "ytm_$vid",
                            sourceId = "ytm_$vid",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durMs,
                            coverUrl = cover,
                        ),
                    )
                }
                out
            }.getOrDefault(emptyList())

        private fun collectPanelVideos(el: JsonElement, out: MutableList<JsonObject>) {
            when (el) {
                is JsonObject -> {
                    el["playlistPanelVideoRenderer"]?.jsonObject?.let(out::add)
                    el.values.forEach { collectPanelVideos(it, out) }
                }
                is JsonArray -> el.forEach { collectPanelVideos(it, out) }
                else -> Unit
            }
        }

        private fun parseDurationMs(s: String): Long? {
            val p = s.split(":").mapNotNull { it.toLongOrNull() }
            return when (p.size) {
                2 -> (p[0] * 60 + p[1]) * 1000L
                3 -> (p[0] * 3600 + p[1] * 60 + p[2]) * 1000L
                else -> null
            }
        }
    }
}
