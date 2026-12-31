package com.softify.data.search

import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

class SaavnSearchProvider(
    private val http: HttpClient,
) {
    suspend fun searchTracks(query: String, limit: Int = 15): List<Track> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url =
                "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=$limit&p=1&q=$encoded"
            val raw = http.get(url) {
                header("User-Agent", USER_AGENT)
            }.bodyAsText()
            parseSearchResults(raw, limit)
        }.getOrDefault(emptyList())
    }

    suspend fun recommendations(songId: String, limit: Int = 18): List<Track> {
        val cleanId = songId.removePrefix("saavn_").trim()
        if (cleanId.isEmpty()) return emptyList()
        return runCatching {
            val encoded = URLEncoder.encode(cleanId, "UTF-8")
            val url =
                "https://www.jiosaavn.com/api.php?__call=reco.getreco&_format=json&_marker=0&api_version=4&ctx=web6dot0&pid=$encoded"
            val raw = http.get(url) {
                header("User-Agent", USER_AGENT)
            }.bodyAsText()
            parseRecommendations(raw, limit)
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"

        fun parseSearchResults(rawJson: String, limit: Int = 15): List<Track> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson).jsonObject
            val results = root["results"]?.jsonArray ?: return@runCatching emptyList()
            parseSongArray(results, limit)
        }.getOrDefault(emptyList())

        fun parseRecommendations(rawJson: String, limit: Int = 18): List<Track> = runCatching {
            val el = HttpClientFactory.json.parseToJsonElement(rawJson)
            val arr = when (el) {
                is JsonArray -> el
                is JsonObject -> el["results"]?.jsonArray ?: el["data"]?.jsonArray ?: return@runCatching emptyList()
                else -> return@runCatching emptyList()
            }
            parseSongArray(arr, limit)
        }.getOrDefault(emptyList())

        private fun parseSongArray(arr: JsonArray, limit: Int): List<Track> {
            val out = mutableListOf<Track>()
            val seen = mutableSetOf<String>()
            for (item in arr) {
                if (out.size >= limit) break
                val obj = item as? JsonObject ?: continue
                val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (id.isEmpty() || !seen.add(id)) continue
                val title = unescape(obj["title"]?.jsonPrimitive?.content.orEmpty())
                if (title.isEmpty()) continue
                val mi = obj["more_info"]?.jsonObject
                val artist = mi?.get("artistMap")?.jsonObject
                    ?.get("primary_artists")?.jsonArray
                    ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.let(::unescape) }
                    ?.filter { it.isNotEmpty() }
                    ?.joinToString(", ")
                    ?.takeIf { it.isNotEmpty() }
                    ?: unescape(obj["subtitle"]?.jsonPrimitive?.content.orEmpty())
                        .split(" - ")
                        .firstOrNull()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    ?: "Unknown"
                val album = mi?.get("album")?.jsonPrimitive?.content
                    ?.let(::unescape)
                    ?.takeIf { it.isNotEmpty() }
                val durMs = (mi?.get("duration")?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) * 1000L
                val image = obj["image"]?.jsonPrimitive?.content
                    ?.replace("150x150", "500x500")
                    ?.replace("50x50", "500x500")
                    ?.replace("http://", "https://")
                out.add(
                    Track(
                        id = "saavn_$id",
                        sourceId = "saavn_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durMs,
                        coverUrl = image,
                    ),
                )
            }
            return out
        }

        private fun unescape(s: String): String = s
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}
