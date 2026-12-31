package com.softify.data.search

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

class YtMusicSearchProvider(
    private val http: HttpClient,
) {
    suspend fun suggest(query: String, limit: Int = 8): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            val body = buildJsonObject {
                put("context", webRemixContext())
                put("input", clean)
            }
            val text = http.post("https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false") {
                header("Content-Type", "application/json")
                header("User-Agent", USER_AGENT)
                setBody(body.toString())
            }.bodyAsText()
            parseSuggestions(text, limit)
        }.getOrDefault(emptyList())
    }

    suspend fun searchTracks(query: String, limit: Int = 18): List<Track> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            val body = buildJsonObject {
                put("context", webRemixContext())
                put("query", clean)
                put("params", SONGS_FILTER_PARAMS)
            }
            val text = http.post("https://music.youtube.com/youtubei/v1/search?prettyPrint=false") {
                header("Content-Type", "application/json")
                header("User-Agent", USER_AGENT)
                setBody(body.toString())
            }.bodyAsText()
            parseSearchTracks(text, limit)
        }.getOrDefault(emptyList())
    }

    private fun webRemixContext(): JsonObject = buildJsonObject {
        put(
            "client",
            buildJsonObject {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20260707.12.00")
                put("hl", "en")
                put("gl", "US")
            },
        )
    }

    companion object {
        private const val SONGS_FILTER_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ=="
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

        fun parseSuggestions(rawJson: String, limit: Int = 8): List<String> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson)
            val collected = linkedSetOf<String>()
            collectSuggestions(root, collected, limit)
            collected.toList()
        }.getOrDefault(emptyList())

        private fun collectSuggestions(el: JsonElement, out: MutableSet<String>, limit: Int) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    el["searchSuggestionRenderer"]?.jsonObject?.let { sr ->
                        val text = sr["navigationEndpoint"]?.jsonObject
                            ?.get("searchEndpoint")?.jsonObject
                            ?.get("query")?.jsonPrimitive?.content
                            ?: sr["suggestion"]?.jsonObject
                                ?.get("runs")?.jsonArray
                                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                                ?.joinToString("")
                        text?.trim()?.takeIf { it.isNotEmpty() }?.let(out::add)
                    }
                    el.values.forEach { collectSuggestions(it, out, limit) }
                }
                is JsonArray -> el.forEach { collectSuggestions(it, out, limit) }
                else -> Unit
            }
        }

        fun parseSearchTracks(rawJson: String, limit: Int = 18): List<Track> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson)
            val items = mutableListOf<JsonObject>()
            collectRenderers(root, items)
            val out = mutableListOf<Track>()
            val seen = mutableSetOf<String>()
            for (mr in items) {
                if (out.size >= limit) break
                val vid = mr["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.content
                    ?: continue
                if (!seen.add(vid)) continue
                val cols = mr["flexColumns"]?.jsonArray ?: continue
                val title = extractRuns(cols.getOrNull(0)) ?: continue
                val meta = extractRuns(cols.getOrNull(1)) ?: ""
                val parts = meta.split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
                val artist = parts.firstOrNull() ?: "Unknown"
                val durMs = parts.lastOrNull()?.let(::parseDurationMs) ?: 0L
                val album = if (parts.size >= 3) parts[1] else null
                val cover = mr["thumbnail"]?.jsonObject
                    ?.get("musicThumbnailRenderer")?.jsonObject
                    ?.get("thumbnail")?.jsonObject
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

        private fun collectRenderers(el: JsonElement, out: MutableList<JsonObject>) {
            when (el) {
                is JsonObject -> {
                    el["musicResponsiveListItemRenderer"]?.jsonObject?.let(out::add)
                    el.values.forEach { collectRenderers(it, out) }
                }
                is JsonArray -> el.forEach { collectRenderers(it, out) }
                else -> Unit
            }
        }

        private fun extractRuns(col: JsonElement?): String? {
            val runs = col?.jsonObject
                ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                ?.get("text")?.jsonObject
                ?.get("runs")?.jsonArray ?: return null
            return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                .joinToString("")
                .trim()
                .ifEmpty { null }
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
