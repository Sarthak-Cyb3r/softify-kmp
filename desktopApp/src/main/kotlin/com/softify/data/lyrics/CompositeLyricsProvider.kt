package com.softify.data.lyrics

import com.softify.core.model.LyricLine
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Queries Tier 1 synced providers in parallel, preferring genuine time-synced results,
 * rejecting duration collisions, and running plain fallback / kinetic pacing only as last resort.
 */
class CompositeLyricsProvider(
    private val syncedProviders: List<suspend (Track) -> SyncedLyrics?>,
    private val fallbackProviders: List<suspend (Track) -> SyncedLyrics?> = emptyList(),
    private val namedProviders: Map<String, suspend (Track) -> SyncedLyrics?> = emptyMap(),
) {
    constructor(providers: List<suspend (Track) -> SyncedLyrics?>) : this(providers, emptyList(), emptyMap())

    suspend fun getLyricsFromProvider(track: Track, providerName: String): SyncedLyrics? {
        val entry = namedProviders.entries.firstOrNull { it.key.equals(providerName, ignoreCase = true) }
            ?: return getLyrics(track)
        val res = runCatching { withTimeoutOrNull(6_000L) { entry.value(track) } }.getOrNull() ?: return null
        return if (res.lines.isEmpty() && !res.plainLyrics.isNullOrBlank()) {
            synthesizePacedFallback(res, track.durationMs)
        } else {
            res
        }
    }

    suspend fun getLyrics(track: Track): SyncedLyrics? = coroutineScope {
        val targetSec = track.durationMs / 1000L
        val tier1 = syncedProviders.map { fn ->
            async { runCatching { withTimeoutOrNull(4_500L) { fn(track) } }.getOrNull() }
        }.awaitAll()

        var plainFallback: SyncedLyrics? = null
        for (res in tier1) {
            if (res == null) continue
            if (isValidSynced(res, targetSec)) return@coroutineScope res
            if (plainFallback == null && !res.plainLyrics.isNullOrBlank()) {
                plainFallback = res
            }
        }
        if (plainFallback != null) {
            return@coroutineScope synthesizePacedFallback(plainFallback, track.durationMs)
        }
        for (fn in fallbackProviders) {
            val res = runCatching { withTimeoutOrNull(4_000L) { fn(track) } }.getOrNull() ?: continue
            if (isValidSynced(res, targetSec)) return@coroutineScope res
            if (!res.plainLyrics.isNullOrBlank()) {
                return@coroutineScope synthesizePacedFallback(res, track.durationMs)
            }
        }
        null
    }

    private fun isValidSynced(res: SyncedLyrics, targetSec: Long): Boolean {
        if (!res.isSynced || res.lines.isEmpty()) return false
        if (targetSec > 60L) {
            val lastSec = res.lines.last().timestampMs / 1000L
            if (lastSec > targetSec + 45L || lastSec < 20L) return false
        }
        return true
    }

    private fun synthesizePacedFallback(lyrics: SyncedLyrics, durationMs: Long): SyncedLyrics {
        val rawLines = lyrics.plainLyrics.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty() || durationMs <= 10_000L) return lyrics
        val step = (durationMs - 4_000L).coerceAtLeast(1_000L) / rawLines.size
        val paced = rawLines.mapIndexed { idx, txt ->
            LyricLine(timestampMs = idx * step, text = txt)
        }
        return lyrics.copy(
            lines = paced,
            isSynced = true,
            providerName = "${lyrics.providerName} (Kinetic Paced)",
        )
    }
}
