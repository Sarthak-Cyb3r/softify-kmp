package com.softify.playback

import com.softify.core.model.Track
import com.softify.data.search.CompositeSearchEngine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Isolated multi-tier autoplay recovery strategy so playback never stalls on an empty
 * radio response, multi-artist query mismatch, or duplicate-heavy catalog page.
 */
class AutoplayRecovery(
    private val fetchPrimary: suspend (seed: Track, existingQueue: List<Track>) -> List<Track>,
    private val searchByQuery: suspend (query: String, limit: Int) -> List<Track>,
    private val trendingQueries: List<String> = listOf(
        "top trending hindi songs",
        "top global hits",
    ),
) {
    private val fetchMutex = Mutex()

    suspend fun fetchFreshBatch(
        seed: Track,
        existingQueue: List<Track>,
        desiredMin: Int = 5,
    ): List<Track> = fetchMutex.withLock {
        if (seed.isPodcast) return@withLock emptyList()

        val blockedIds = mutableSetOf<String>()
        val blockedKeys = mutableSetOf<String>()
        for (t in existingQueue) {
            blockedIds.add(t.id)
            blockedIds.add(t.sourceId)
            blockedKeys.add(CompositeSearchEngine.dedupKey(t))
        }
        blockedIds.add(seed.id)
        blockedIds.add(seed.sourceId)
        blockedKeys.add(CompositeSearchEngine.dedupKey(seed))

        val collected = mutableListOf<Track>()
        fun accept(items: List<Track>) {
            for (t in items) {
                if (t.id in blockedIds || t.sourceId in blockedIds) continue
                val key = CompositeSearchEngine.dedupKey(t)
                if (key in blockedKeys) continue
                blockedIds.add(t.id)
                blockedIds.add(t.sourceId)
                blockedKeys.add(key)
                collected.add(t)
            }
        }

        // Tier 1: Primary coordinator (YTM Radio + Saavn Radio + context search)
        accept(runCatching { fetchPrimary(seed, existingQueue) }.getOrDefault(emptyList()))
        if (collected.size >= desiredMin) return@withLock collected

        // Tier 2: Normalized individual artist queries (fixes raw "A, B & C" failures)
        val artists = extractIndividualArtists(seed.artist)
        for (artist in artists.take(2)) {
            accept(runCatching { searchByQuery("$artist songs", 16) }.getOrDefault(emptyList()))
            if (collected.size >= desiredMin) return@withLock collected
        }

        // Tier 3: Global/regional trending fallback so autoplay never stops dead
        for (q in trendingQueries) {
            accept(runCatching { searchByQuery(q, 18) }.getOrDefault(emptyList()))
            if (collected.size >= desiredMin) return@withLock collected
        }

        collected
    }

    companion object {
        fun extractIndividualArtists(raw: String): List<String> = raw
            .split(',', '&', ';', '/', '|')
            .map { it.replace(Regex("""\bfeat\.?.*""", RegexOption.IGNORE_CASE), "").trim() }
            .filter { it.length >= 2 && !it.equals("unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }
}
