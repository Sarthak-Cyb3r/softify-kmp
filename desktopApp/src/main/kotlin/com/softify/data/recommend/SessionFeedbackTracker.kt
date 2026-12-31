package com.softify.data.recommend

import com.softify.core.model.Track
import com.softify.data.search.CompositeSearchEngine
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks in-session positive/negative listening signals (skips & completions)
 * so the recommendation engine immediately adapts to what the user enjoys.
 */
class SessionFeedbackTracker {
    private val skippedTrackKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val skippedArtists = ConcurrentHashMap<String, Int>()
    private val completedArtists = ConcurrentHashMap<String, Int>()

    fun recordSkip(track: Track) {
        skippedTrackKeys.add(CompositeSearchEngine.dedupKey(track))
        val artist = primaryArtistKey(track)
        if (artist.isNotEmpty()) {
            skippedArtists.merge(artist, 1) { old, inc -> old + inc }
        }
    }

    fun recordCompletion(track: Track) {
        val artist = primaryArtistKey(track)
        if (artist.isNotEmpty()) {
            completedArtists.merge(artist, 1) { old, inc -> old + inc }
        }
    }

    fun isTrackSkipped(dedupKey: String): Boolean = dedupKey in skippedTrackKeys

    fun artistSkipCount(normArtist: String): Int = skippedArtists[normArtist] ?: 0

    fun artistCompletionCount(normArtist: String): Int = completedArtists[normArtist] ?: 0

    fun clear() {
        skippedTrackKeys.clear()
        skippedArtists.clear()
        completedArtists.clear()
    }

    companion object {
        fun primaryArtistKey(track: Track): String {
            val first = track.artist.split(',', '&', '/').firstOrNull().orEmpty()
            return CompositeSearchEngine.normalizeSearchText(first)
        }
    }
}
