package com.softify.data.search

import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

class MonochromeSearchProvider(
    private val http: HttpClient,
    private val serversProvider: () -> List<String>,
) {
    suspend fun searchTracks(query: String, limit: Int = 12): List<Track> {
        val clean = query.trim()
        val servers = serversProvider()
        if (clean.isEmpty() || servers.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        for (base in servers) {
            val cleanBase = base.trimEnd('/')
            val parsed = runCatching {
                val raw = http.get("$cleanBase/search/?s=$encoded").bodyAsText()
                parseSearchResults(raw, limit)
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    companion object {
        fun parseSearchResults(rawJson: String, limit: Int = 12): List<Track> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson).jsonObject
            val items = root["data"]?.jsonObject?.get("items")?.jsonArray
                ?: root["items"]?.jsonArray
                ?: return@runCatching emptyList()
            val out = mutableListOf<Track>()
            val seen = mutableSetOf<String>()
            for (item in items) {
                if (out.size >= limit) break
                val obj = item as? JsonObject ?: continue
                val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (id.isEmpty() || !seen.add(id)) continue
                val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (title.isEmpty()) continue
                val artist = obj["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.content?.trim()
                    ?: obj["artists"]?.jsonArray
                        ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.joinToString(", ")
                        ?.takeIf { it.isNotEmpty() }
                    ?: "Unknown"
                val albumObj = obj["album"]?.jsonObject
                val album = albumObj?.get("title")?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
                val durMs = (obj["duration"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) * 1000L
                val coverUuid = albumObj?.get("cover")?.jsonPrimitive?.content?.trim()
                val coverUrl = coverUuid?.takeIf { it.isNotEmpty() }?.let {
                    if (it.startsWith("http")) it
                    else "https://resources.tidal.com/images/${it.replace("-", "/")}/640x640.jpg"
                }
                out.add(
                    Track(
                        id = "mono_$id",
                        sourceId = "mono_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durMs,
                        coverUrl = coverUrl,
                    ),
                )
            }
            out
        }.getOrDefault(emptyList())
    }
}
