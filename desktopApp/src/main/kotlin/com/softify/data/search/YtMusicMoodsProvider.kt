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
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class YtmMoodCategory(
    val title: String,
    val stripeColorArgb: Long,
    val browseId: String,
    val params: String,
)

data class YtmMoodSection(
    val title: String,
    val items: List<YtmMoodCategory>,
)

data class YtmPlaylistCard(
    val title: String,
    val subtitle: String,
    val browseId: String,
    val coverUrl: String?,
)

data class YtmCategoryShelf(
    val title: String,
    val playlists: List<YtmPlaylistCard>,
)

/**
 * Fetches live Moods & Moments, Genres, Category Shelves, and Playlist Tracks
 * straight from YouTube Music's `FEmusic_moods_and_genres` browse endpoints (matching Mochy).
 */
class YtMusicMoodsProvider(
    private val http: HttpClient,
) {
    private var cachedSections: List<YtmMoodSection>? = null

    suspend fun fetchMoodsAndGenres(countryCode: String = "IN"): List<YtmMoodSection> {
        cachedSections?.takeIf { it.isNotEmpty() }?.let { return it }
        return runCatching {
            val body = buildJsonObject {
                put("context", context(countryCode))
                put("browseId", "FEmusic_moods_and_genres")
            }.toString()
            val raw = http.post(BROWSE_URL) {
                header("Content-Type", "application/json")
                header("User-Agent", USER_AGENT)
                setBody(body)
            }.bodyAsText()
            parseMoodsAndGenres(raw).also {
                if (it.isNotEmpty()) cachedSections = it
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchCategoryShelves(
        category: YtmMoodCategory,
        countryCode: String = "IN",
    ): List<YtmCategoryShelf> = runCatching {
        val body = buildJsonObject {
            put("context", context(countryCode))
            put("browseId", category.browseId)
            put("params", category.params)
        }.toString()
        val raw = http.post(BROWSE_URL) {
            header("Content-Type", "application/json")
            header("User-Agent", USER_AGENT)
            setBody(body)
        }.bodyAsText()
        parseCategoryShelves(raw)
    }.getOrDefault(emptyList())

    suspend fun fetchPlaylistTracks(
        browseId: String,
        countryCode: String = "IN",
        limit: Int = 50,
    ): List<Track> = runCatching {
        val body = buildJsonObject {
            put("context", context(countryCode))
            put("browseId", browseId)
        }.toString()
        val raw = http.post(BROWSE_URL) {
            header("Content-Type", "application/json")
            header("User-Agent", USER_AGENT)
            setBody(body)
        }.bodyAsText()
        YtMusicSearchProvider.parseSearchTracks(raw, limit)
    }.getOrDefault(emptyList())

    private fun context(countryCode: String): JsonObject = buildJsonObject {
        put(
            "client",
            buildJsonObject {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20260707.12.00")
                put("hl", "en")
                put("gl", countryCode)
            },
        )
    }

    companion object {
        private const val BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

        fun parseMoodsAndGenres(rawJson: String): List<YtmMoodSection> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson)
            val sections = mutableListOf<YtmMoodSection>()
            fun walk(el: JsonElement) {
                when (el) {
                    is JsonObject -> {
                        el["gridRenderer"]?.jsonObject?.let { gr ->
                            val title = gr["header"]?.jsonObject
                                ?.get("gridHeaderRenderer")?.jsonObject
                                ?.get("title")?.jsonObject
                                ?.get("runs")?.jsonArray
                                ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                                ?.trim()
                                .orEmpty()
                            val items = mutableListOf<YtmMoodCategory>()
                            gr["items"]?.jsonArray?.forEach { item ->
                                val btn = item.jsonObject["musicNavigationButtonRenderer"]?.jsonObject ?: return@forEach
                                val label = btn["buttonText"]?.jsonObject?.get("runs")?.jsonArray
                                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                                    ?.trim().orEmpty()
                                val color = btn["solid"]?.jsonObject?.get("leftStripeColor")?.jsonPrimitive?.longOrNull
                                    ?: 0xFF6B7280L
                                val ep = btn["clickCommand"]?.jsonObject?.get("browseEndpoint")?.jsonObject ?: return@forEach
                                val bid = ep["browseId"]?.jsonPrimitive?.content ?: return@forEach
                                val params = ep["params"]?.jsonPrimitive?.content ?: return@forEach
                                if (label.isNotEmpty()) {
                                    items.add(YtmMoodCategory(label, color, bid, params))
                                }
                            }
                            if (title.isNotEmpty() && items.isNotEmpty()) {
                                sections.add(YtmMoodSection(title, items))
                            }
                        }
                        el.values.forEach(::walk)
                    }
                    is JsonArray -> el.forEach(::walk)
                    else -> Unit
                }
            }
            walk(root)
            sections
        }.getOrDefault(emptyList())

        fun parseCategoryShelves(rawJson: String): List<YtmCategoryShelf> = runCatching {
            val root = HttpClientFactory.json.parseToJsonElement(rawJson)
            val shelves = mutableListOf<YtmCategoryShelf>()
            fun walk(el: JsonElement) {
                when (el) {
                    is JsonObject -> {
                        el["musicCarouselShelfRenderer"]?.jsonObject?.let { sr ->
                            val title = sr["header"]?.jsonObject
                                ?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
                                ?.get("title")?.jsonObject
                                ?.get("runs")?.jsonArray
                                ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                                ?.trim()
                                .orEmpty()
                            val cards = mutableListOf<YtmPlaylistCard>()
                            sr["contents"]?.jsonArray?.forEach { c ->
                                val tr = c.jsonObject["musicTwoRowItemRenderer"]?.jsonObject ?: return@forEach
                                val t = tr["title"]?.jsonObject?.get("runs")?.jsonArray
                                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                                    ?.trim().orEmpty()
                                val sub = tr["subtitle"]?.jsonObject?.get("runs")?.jsonArray
                                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                                    ?.trim().orEmpty()
                                val bid = tr["navigationEndpoint"]?.jsonObject
                                    ?.get("browseEndpoint")?.jsonObject
                                    ?.get("browseId")?.jsonPrimitive?.content ?: return@forEach
                                val thumb = tr["thumbnailRenderer"]?.jsonObject
                                    ?.get("musicThumbnailRenderer")?.jsonObject
                                    ?.get("thumbnail")?.jsonObject
                                    ?.get("thumbnails")?.jsonArray
                                    ?.lastOrNull()?.jsonObject
                                    ?.get("url")?.jsonPrimitive?.content
                                if (t.isNotEmpty()) {
                                    cards.add(YtmPlaylistCard(t, sub, bid, thumb))
                                }
                            }
                            if (title.isNotEmpty() && cards.isNotEmpty()) {
                                shelves.add(YtmCategoryShelf(title, cards))
                            }
                        }
                        el.values.forEach(::walk)
                    }
                    is JsonArray -> el.forEach(::walk)
                    else -> Unit
                }
            }
            walk(root)
            shelves
        }.getOrDefault(emptyList())
    }
}
