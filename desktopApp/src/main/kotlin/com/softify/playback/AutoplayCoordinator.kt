package com.softify.playback

import com.softify.core.model.Track
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-flight-safe autoplay coordinator: serializes fetches per seed without cancellation bleed.
 */
class AutoplayCoordinator(
    private val fetchRelated: suspend (Track) -> List<Track>,
    private val fetchArtistFallback: suspend (Track) -> List<Track>,
) {
    private val mutex = Mutex()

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
        return mutex.withLock {
            val related = runCatching { fetchRelated(seed) }.getOrDefault(emptyList())
                .filter { it.id !in existingIds && it.sourceId !in existingIds }
            if (related.isNotEmpty()) {
                related
            } else {
                runCatching { fetchArtistFallback(seed) }.getOrDefault(emptyList())
                    .filter { it.id !in existingIds && it.sourceId !in existingIds }
            }
        }
    }
}
