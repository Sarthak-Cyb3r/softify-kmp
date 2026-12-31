package com.softify.data.recommend

import com.softify.core.model.Track
import com.softify.data.search.CompositeSearchEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class RecommendationCandidate(
    val isRadio: Boolean,
    val rank: Int,
    val track: Track,
)

/**
 * 3-stage local Recommendation & Autoplay Radio engine mirroring Rust `crates/sfy-app/src/recommend.rs`:
 * Stage 1: Parallel retrieval from provider-native Song Radio + seed-context search.
 * Stage 2: Multi-factor scoring (radio rank, artist affinity, duration proximity, skip/completion feedback, anti-repeat, variant penalty).
 * Stage 3: BaRT-style diversity re-ranking (no consecutive same-artist runs, capped per-artist density).
 */
class RecommendationEngine(
    private val fetchYtRadio: suspend (videoId: String, limit: Int) -> List<Track>,
    private val fetchSaavnRadio: suspend (saavnId: String, limit: Int) -> List<Track> = { _, _ -> emptyList() },
    private val searchCatalog: suspend (query: String, limit: Int) -> List<Track>,
    val feedback: SessionFeedbackTracker = SessionFeedbackTracker(),
    private val timeoutMs: Long = 5_500L,
) {
    private data class CachedFeed(val tsMs: Long, val tracks: List<Track>)

    private val homeCache = ConcurrentHashMap<String, CachedFeed>()

    suspend fun generateUpNext(
        seed: Track,
        history: List<Track> = emptyList(),
        likes: List<Track> = emptyList(),
        existingQueue: List<Track> = emptyList(),
        desiredCount: Int = 15,
    ): List<Track> = coroutineScope {
        val queries = buildRetrievalQueries(seed)

        val radioJob = async {
            withTimeoutOrNull(timeoutMs) {
                buildList {
                    seed.videoId?.let { vid ->
                        addAll(runCatching { fetchYtRadio(vid, 20) }.getOrDefault(emptyList()))
                    }
                    if (seed.id.startsWith("saavn_")) {
                        addAll(runCatching { fetchSaavnRadio(seed.id, 18) }.getOrDefault(emptyList()))
                    }
                }
            }.orEmpty()
        }

        val searchJobs = queries.mapIndexed { qIdx, q ->
            async {
                val items = withTimeoutOrNull(timeoutMs) {
                    runCatching { searchCatalog(q, 12) }.getOrDefault(emptyList())
                }.orEmpty()
                qIdx to items
            }
        }

        val radioItems = radioJob.await()
        val searchBatches = searchJobs.map { it.await() }

        val rawCandidates = buildList {
            radioItems.forEachIndexed { rank, item ->
                add(RecommendationCandidate(isRadio = true, rank = rank, track = item))
            }
            for ((qIdx, items) in searchBatches) {
                for (item in items) {
                    add(RecommendationCandidate(isRadio = false, rank = qIdx, track = item))
                }
            }
        }

        scoreAndRerank(
            seed = seed,
            history = history,
            likes = likes,
            existingQueue = existingQueue,
            candidates = rawCandidates,
            feedback = feedback,
        ).take(desiredCount)
    }

    /**
     * Generates personalized "FOR YOU" Home feed tracks driven by listening history,
     * likes, and the active mood chip — with a cold-start fallback so Home is never empty.
     */
    suspend fun generateHomeFeed(
        mood: String,
        history: List<Track>,
        likes: List<Track>,
        desiredCount: Int = 18,
    ): List<Track> {
        val activeMood = mood.trim().ifEmpty { "All" }
        val seed = (history.take(3) + likes.take(2)).firstOrNull()
        val cacheKey = "${activeMood.lowercase()}::${seed?.id ?: "cold"}::${history.size / 3}"
        val now = System.currentTimeMillis()
        homeCache[cacheKey]?.takeIf { now - it.tsMs < HOME_CACHE_TTL_MS }?.let { return it.tracks }

        val tracks = if (activeMood != "All") {
            val q = moodQuery(activeMood, seed)
            val hits = withTimeoutOrNull(timeoutMs) {
                runCatching { searchCatalog(q, desiredCount + 6) }.getOrDefault(emptyList())
            }.orEmpty()
            if (seed != null && hits.isNotEmpty()) {
                scoreAndRerank(
                    seed = seed,
                    history = history.drop(1),
                    likes = likes,
                    existingQueue = emptyList(),
                    candidates = hits.mapIndexed { idx, t -> RecommendationCandidate(isRadio = false, rank = idx / 4, track = t) },
                    feedback = feedback,
                ).take(desiredCount)
            } else {
                hits.take(desiredCount)
            }
        } else if (seed != null) {
            generateUpNext(
                seed = seed,
                history = history,
                likes = likes,
                existingQueue = history.take(3),
                desiredCount = desiredCount,
            )
        } else {
            withTimeoutOrNull(timeoutMs) {
                runCatching { searchCatalog("top trending hits", desiredCount) }.getOrDefault(emptyList())
            }.orEmpty()
        }

        if (tracks.isNotEmpty()) {
            homeCache[cacheKey] = CachedFeed(now, tracks)
        }
        return tracks
    }

    companion object {
        private const val HOME_CACHE_TTL_MS = 5 * 60_000L

        fun moodQuery(mood: String, seed: Track? = null): String {
            val base = when (mood.lowercase()) {
                "workout" -> "high energy workout gym music"
                "focus" -> "deep focus instrumental study music"
                "commute" -> "feel good drive roadtrip music"
                "party" -> "party dance club hits"
                "romance" -> "romantic love songs"
                "chill" -> "chill vibes relaxing music"
                "energize" -> "upbeat energizing pop hits"
                "sleep" -> "calm sleep ambient piano"
                else -> "$mood music"
            }
            val artist = seed?.artist?.split(',', '&', '/')?.firstOrNull()?.trim().orEmpty()
            return if (artist.isNotEmpty() && mood.lowercase() in setOf("romance", "chill", "commute")) {
                "$artist $mood mix"
            } else {
                base
            }
        }

        fun buildRetrievalQueries(seed: Track): List<String> {
            val queries = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            fun addIfNew(q: String) {
                val trimmed = q.trim()
                if (trimmed.isNotEmpty() && seen.add(CompositeSearchEngine.normalizeSearchText(trimmed))) {
                    queries.add(trimmed)
                }
            }

            val artists = seed.artist.split(',', '&', '/').map { it.trim() }.filter { it.isNotEmpty() }
            val primaryArtist = artists.firstOrNull().orEmpty()
            addIfNew(if (primaryArtist.isEmpty()) seed.title else "${seed.title} $primaryArtist")
            seed.album?.let(::addIfNew)
            addIfNew(primaryArtist)
            artists.getOrNull(1)?.let(::addIfNew)
            return queries
        }

        /**
         * Pure deterministic scorer & BaRT diversity re-ranker (unit-testable without network).
         */
        fun scoreAndRerank(
            seed: Track,
            history: List<Track> = emptyList(),
            likes: List<Track> = emptyList(),
            existingQueue: List<Track> = emptyList(),
            candidates: List<RecommendationCandidate>,
            feedback: SessionFeedbackTracker = SessionFeedbackTracker(),
        ): List<Track> {
            val blockedKeys = buildSet {
                add(CompositeSearchEngine.dedupKey(seed))
                existingQueue.forEach { add(CompositeSearchEngine.dedupKey(it)) }
            }
            val recentHistoryKeys = history.take(12).map { CompositeSearchEngine.dedupKey(it) }.toSet()
            val favArtists = likes.flatMap(::artistKeys).toSet()
            val sessionArtists = history.take(5).flatMap(::artistKeys).toSet()
            val seedArtists = artistKeys(seed).toSet()
            val seedHasVariant = CompositeSearchEngine.hasVariantToken(
                CompositeSearchEngine.normalizeSearchText(seed.title),
            )

            val deduped = HashMap<String, Pair<Int, Track>>()
            for (cand in candidates) {
                val t = cand.track
                val key = CompositeSearchEngine.dedupKey(t)
                if (key in blockedKeys) continue

                var score = if (cand.isRadio) {
                    (95 - cand.rank * 2).coerceAtLeast(45)
                } else {
                    when (cand.rank) {
                        0 -> 55
                        1 -> 42
                        2 -> 34
                        else -> 24
                    }
                }

                val candArtists = artistKeys(t)
                if (candArtists.any { it in seedArtists }) score += 20
                if (candArtists.any { it in sessionArtists }) score += 5
                if (candArtists.any { it in favArtists }) score += 6

                if (seed.durationMs > 0L && t.durationMs > 0L) {
                    val diffSec = abs(seed.durationMs - t.durationMs) / 1000L
                    if (diffSec <= 45L) score += 12
                    else if (diffSec > 180L) score -= 15
                }

                for (a in candArtists) {
                    val comp = feedback.artistCompletionCount(a)
                    if (comp > 0) score += 6 * comp.coerceAtMost(2)
                    val skip = feedback.artistSkipCount(a)
                    if (skip > 0) score -= 35 * skip.coerceAtMost(3)
                }

                if (feedback.isTrackSkipped(key)) score -= 120
                if (key in recentHistoryKeys) score -= 45

                val normTitle = CompositeSearchEngine.normalizeSearchText(t.title)
                if (!seedHasVariant && CompositeSearchEngine.hasVariantToken(normTitle)) {
                    score -= 45
                }

                when {
                    t.id.startsWith("mono_") -> score += 6
                    t.id.startsWith("saavn_") -> score += 5
                }

                val prev = deduped[key]
                if (prev == null || score > prev.first) {
                    deduped[key] = score to t
                }
            }

            val pool = deduped.values.sortedByDescending { it.first }.toMutableList()
            val result = ArrayList<Track>(pool.size)
            val artistCounts = HashMap<String, Int>()
            var lastArtist = artistKeys(seed).firstOrNull().orEmpty()

            while (pool.isNotEmpty()) {
                val bestScore = pool[0].first
                val pickIdx = pool.indexOfFirst { (s, t) ->
                    val a = artistKeys(t).firstOrNull().orEmpty()
                    val count = artistCounts[a] ?: 0
                    val qualityOk = s >= 45 || s >= bestScore - 30
                    qualityOk && a != lastArtist && count < 2
                }.takeIf { it >= 0 } ?: pool.indexOfFirst { (s, t) ->
                    val a = artistKeys(t).firstOrNull().orEmpty()
                    val qualityOk = s >= 45 || s >= bestScore - 30
                    (qualityOk && a != lastArtist) || pool.size == 1
                }.takeIf { it >= 0 } ?: 0

                val (_, chosen) = pool.removeAt(pickIdx)
                lastArtist = artistKeys(chosen).firstOrNull().orEmpty()
                artistCounts[lastArtist] = (artistCounts[lastArtist] ?: 0) + 1
                result.add(chosen)
            }

            return result
        }

        private fun artistKeys(track: Track): List<String> = track.artist
            .split(',', '&', '/')
            .map { CompositeSearchEngine.normalizeSearchText(it) }
            .filter { it.isNotEmpty() }
    }
}
