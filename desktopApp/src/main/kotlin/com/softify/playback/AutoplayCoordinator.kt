package com.softify.playback

import com.softify.core.model.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Single-flight autoplay coordinator: deduplicates concurrent requests per seed
 * with a Mutex-guarded CompletableDeferred and no cancellation bleed.
 */
class AutoplayCoordinator(
    private val fetchRelated: suspend (Track) -> List<Track>,
    private val fetchArtistFallback: suspend (Track) -> List<Track>,
) {
    private val mutex = Mutex()
    private var inFlightSeedId: String? = null
    private var inFlight: CompletableDeferred<List<Track>>? = null

    suspend fun fetchNextTracks(seed: Track, existingQueue: List<Track>): List<Track> {
        if (seed.isPodcast) return emptyList()
        val existingIds = buildSet {
            for (t in existingQueue) {
                add(t.id)
                add(t.sourceId)
            }
            add(seed.id)
            add(seed.sourceId)
        }
        val (deferred, isOwner) = mutex.withLock {
            val active = inFlight
            if (active != null && inFlightSeedId == seed.id && !active.isCompleted) {
                active to false
            } else {
                val created = CompletableDeferred<List<Track>>()
                inFlightSeedId = seed.id
                inFlight = created
                created to true
            }
        }
        val raw = if (!isOwner) {
            runCatching { deferred.await() }.getOrDefault(emptyList())
        } else {
            var result: List<Track> = emptyList()
            try {
                val related = runCatching { fetchRelated(seed) }.getOrDefault(emptyList())
                    .filter { it.id !in existingIds && it.sourceId !in existingIds }
                result = if (related.isNotEmpty()) {
                    related
                } else {
                    runCatching { fetchArtistFallback(seed) }.getOrDefault(emptyList())
                        .filter { it.id !in existingIds && it.sourceId !in existingIds }
                }
                result
            } finally {
                deferred.complete(result)
                withContext(NonCancellable) {
                    mutex.withLock {
                        if (inFlight === deferred) {
                            inFlight = null
                            inFlightSeedId = null
                        }
                    }
                }
            }
        }
        return raw.filter { it.id !in existingIds && it.sourceId !in existingIds }
    }
}
