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
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class NetEaseProvider(
    private val http: HttpClient,
    private val lrcParser: LrcLibProvider,
    private val scoreMatch: (Track, String, String, Long, String) -> Float,
) {
    suspend fun fetch(track: Track): SyncedLyrics? = runCatching {
        val q = URLEncoder.encode("${track.title} ${track.artist.split(',').first().trim()}", StandardCharsets.UTF_8)
        val searchRaw = http.get("https://music.163.com/api/search/get/web?type=1&limit=6&s=$q") {
            header("User-Agent", "Mozilla/5.0")
            header("Referer", "https://music.163.com/")
        }.bodyAsText()
        val songs = HttpClientFactory.json.parseToJsonElement(searchRaw)
            .jsonObject["result"]?.jsonObject?.get("songs")?.jsonArray ?: return@runCatching null

        var bestId: Long? = null
        var bestScore = 0.65f
        for (el in songs) {
            val s = el.jsonObject
            val id = s["id"]?.jsonPrimitive?.longOrNull ?: continue
            val title = s["name"]?.jsonPrimitive?.content.orEmpty()
            val dur = s["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val artists = s["artists"]?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
                ?.joinToString(", ").orEmpty()
            val album = s["album"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
            val sc = scoreMatch(track, title, artists, dur, album)
            if (sc >= bestScore) {
                bestScore = sc
                bestId = id
            }
        }
        val songId = bestId ?: return@runCatching null
        val lrcRaw = http.get("https://music.163.com/api/song/lyric?id=$songId&lv=1&tv=1") {
            header("User-Agent", "Mozilla/5.0")
            header("Referer", "https://music.163.com/")
        }.bodyAsText()
        val lrc = HttpClientFactory.json.parseToJsonElement(lrcRaw)
            .jsonObject["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.content?.trim()
            ?: return@runCatching null
        val lines = lrcParser.parseLrc(lrc)
        if (lines.isEmpty()) return@runCatching null
        SyncedLyrics(
            trackId = track.id,
            lines = lines,
            rawLrc = lrc,
            isSynced = true,
            providerName = "NetEase",
        )
    }.getOrNull()
}
