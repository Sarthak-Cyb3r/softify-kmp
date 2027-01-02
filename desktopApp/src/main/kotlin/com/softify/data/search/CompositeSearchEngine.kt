package com.softify.data.search

import com.softify.core.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class SearchSourceFilter(val label: String) {
    ALL("All"),
    YOUTUBE("YouTube"),
    SAAVN("JioSaavn"),
    FLAC("FLAC"),
}

data class SearchResponse(
    val query: String,
    val results: List<Track>,
    val providersHit: List<String>,
)

/**
 * Parallel multi-engine Search Engine:
 * Fans out across YouTube Music, JioSaavn, and Monochrome Lossless FLAC in parallel,
 * deduplicates cross-provider hits, and ranks results by relevance + fidelity.
 */
class CompositeSearchEngine(
    private val ytSearch: suspend (String, Int) -> List<Track>,
    private val saavnSearch: suspend (String, Int) -> List<Track>,
    private val monochromeSearch: suspend (String, Int) -> List<Track> = { _, _ -> emptyList() },
    private val ytSuggest: suspend (String, Int) -> List<String> = { _, _ -> emptyList() },
    private val providerTimeoutMs: Long = 5_500L,
    private val scoreMatch: ((Track, String, String, Long, String) -> Float)? = null,
) {
    suspend fun suggest(query: String, limit: Int = 8): List<String> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        return withTimeoutOrNull(2_500L) {
            runCatching { ytSuggest(clean, limit) }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    suspend fun search(query: String, limit: Int = 30): SearchResponse = coroutineScope {
        val clean = query.trim()
        if (clean.isEmpty()) return@coroutineScope SearchResponse("", emptyList(), emptyList())

        val ytJob = async {
            withTimeoutOrNull(providerTimeoutMs) {
                runCatching { ytSearch(clean, 18) }.getOrDefault(emptyList())
            }.orEmpty()
        }
        val saavnJob = async {
            withTimeoutOrNull(providerTimeoutMs) {
                runCatching { saavnSearch(clean, 15) }.getOrDefault(emptyList())
            }.orEmpty()
        }
        val monoJob = async {
            withTimeoutOrNull(providerTimeoutMs) {
                runCatching { monochromeSearch(clean, 12) }.getOrDefault(emptyList())
            }.orEmpty()
        }

        val yt = ytJob.await()
        val saavn = saavnJob.await()
        val mono = monoJob.await()

        val providersHit = buildList {
            if (mono.isNotEmpty()) add("monochrome")
            if (saavn.isNotEmpty()) add("jiosaavn")
            if (yt.isNotEmpty()) add("ytmusic")
        }

        val ranked = rankAndDeduplicate(
            query = clean,
            batches = listOf(
                "monochrome" to mono,
                "jiosaavn" to saavn,
                "ytmusic" to yt,
            ),
            limit = limit,
        )
        SearchResponse(query = clean, results = ranked, providersHit = providersHit)
    }

    internal fun rankAndDeduplicate(
        query: String,
        batches: List<Pair<String, List<Track>>>,
        limit: Int = 30,
    ): List<Track> {
        val normQuery = normalizeSearchText(query)
        val queryTokens = normQuery.split(' ').filter { it.length > 1 }.toSet()
        val queryHasVariant = hasVariantToken(normQuery)
        val queryTarget = Track(id = "_q", sourceId = "_q", title = query, artist = "")

        data class Scored(val score: Int, val fidelity: Int, val track: Track)

        val deduped = LinkedHashMap<String, Scored>()
        for ((provider, tracks) in batches) {
            val providerFidelity = when (provider) {
                "ytmusic" -> 3
                "monochrome" -> 2
                else -> 1
            }
            // YouTube Music ranks by real global popularity & exact artist matching — never let
            // obscure Saavn indie covers or remixes bury real YTM hits.
            val providerTrustBoost = when (provider) {
                "ytmusic" -> 28
                "monochrome" -> 10
                else -> 0
            }
            for ((rank, track) in tracks.withIndex()) {
                val baseScore = scoreTrack(
                    query = normQuery,
                    queryTokens = queryTokens,
                    queryHasVariant = queryHasVariant,
                    rank = rank,
                    providerTrustBoost = providerTrustBoost,
                    track = track,
                    queryTarget = queryTarget,
                )
                val key = dedupKey(track)
                val existing = deduped[key]
                if (existing == null ||
                    baseScore > existing.score ||
                    (baseScore == existing.score && providerFidelity > existing.fidelity)
                ) {
                    val merged = if (existing == null) {
                        track
                    } else {
                        track.copy(
                            coverUrl = if (track.coverUrl.isNullOrBlank()) existing.track.coverUrl else track.coverUrl,
                            durationMs = if (track.durationMs <= 0L && existing.track.durationMs > 0L) existing.track.durationMs else track.durationMs,
                        )
                    }
                    deduped[key] = Scored(baseScore, providerFidelity, merged)
                }
            }
        }

        return deduped.values
            .sortedWith(compareByDescending<Scored> { it.score }.thenByDescending { it.fidelity })
            .take(limit)
            .map { it.track }
    }

    private fun scoreTrack(
        query: String,
        queryTokens: Set<String>,
        queryHasVariant: Boolean,
        rank: Int,
        providerTrustBoost: Int,
        track: Track,
        queryTarget: Track,
    ): Int {
        val normTitle = normalizeSearchText(track.title)
        val normArtist = normalizeSearchText(track.artist)
        val combinedTokens = "$normTitle $normArtist".split(' ').filter { it.length > 1 }.toSet()

        var score = (42 - rank * 3).coerceAtLeast(6) + providerTrustBoost

        when {
            normTitle == query -> score += 60
            normTitle.startsWith(query) -> score += 38
            normTitle.contains(query) -> score += 26
        }
        if (normArtist == query) {
            score += 35
        } else if (normArtist.contains(query)) {
            score += 18
        }

        if (queryTokens.isNotEmpty()) {
            val hits = queryTokens.count { it in combinedTokens }
            score += (hits * 32) / queryTokens.size
        }

        if (!queryHasVariant && hasVariantToken(normTitle)) {
            score -= 48
        }

        val matcher = scoreMatch
        if (matcher != null) {
            val nativeSim = runCatching {
                matcher.invoke(queryTarget, track.title, track.artist, track.durationMs, track.album.orEmpty())
            }.getOrDefault(0f)
            if (nativeSim > 0f) score += (nativeSim * 15f).toInt()
        }

        return score
    }

    companion object {
        private val VARIANT_TOKENS = listOf(
            "slowed", "sped up", "reverb", "reverbed", "karaoke", "remix",
            "lofi", "lo-fi", "instrumental", "cover", "8d", "nightcore",
            "jhankar", "mashup", "flip", "dance mix", "dj", "status",
        )

        fun filterBySource(tracks: List<Track>, filter: SearchSourceFilter): List<Track> = when (filter) {
            SearchSourceFilter.ALL -> tracks
            SearchSourceFilter.YOUTUBE -> tracks.filter { it.isYoutube }
            SearchSourceFilter.SAAVN -> tracks.filter { it.id.startsWith("saavn_") }
            SearchSourceFilter.FLAC -> tracks.filter { it.id.startsWith("mono_") }
        }

        fun normalizeSearchText(raw: String): String = raw
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun stripTitleSuffixes(title: String): String {
            var base = title.substringBefore('(')
            base = base.substringBefore('[')
            base = base.substringBefore(" - ")
            return base.trim()
        }

        fun dedupKey(track: Track): String {
            val primaryArtist = track.artist.split(',', '&', '/').firstOrNull().orEmpty()
            return "${normalizeSearchText(stripTitleSuffixes(track.title))}::${normalizeSearchText(primaryArtist)}"
        }

        fun hasVariantToken(normalizedTitle: String): Boolean {
            if (normalizedTitle.isEmpty()) return false
            val words = normalizedTitle.split(' ').toSet()
            return VARIANT_TOKENS.any { tok ->
                if (tok.contains(' ')) normalizedTitle.contains(tok) else tok in words
            }
        }
    }
}

/**
 * Lightweight settings-backed search history helper (zero DB schema migrations needed).
 */
object SearchHistoryStore {
    const val SETTINGS_KEY = "search_history_json"
    private const val MAX_ITEMS = 15
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun encode(items: List<String>): String = json.encodeToString(items.take(MAX_ITEMS))

    fun record(existing: List<String>, query: String): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return existing
        return (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX_ITEMS)
    }
}
