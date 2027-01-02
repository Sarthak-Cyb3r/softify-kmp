package com.softify.playback

import com.softify.core.model.RepeatMode
import com.softify.core.model.Track
import kotlin.random.Random

/**
 * Pure, deterministic queue state manager — fixes every duplicate-ID, shuffle, and reset bug cleanly.
 */
class QueueManager(private val random: Random = Random.Default) {
    private val _queue = mutableListOf<Track>()
    private val _unshuffled = mutableListOf<Track>()
    var currentIndex: Int = -1
        private set
    var repeatMode: RepeatMode = RepeatMode.OFF
    var shuffleEnabled: Boolean = false
        private set

    val queue: List<Track> get() = _queue.toList()
    val currentTrack: Track? get() = _queue.getOrNull(currentIndex)

    @Synchronized
    fun playSingle(track: Track) {
        _queue.clear()
        _queue.add(track)
        _unshuffled.clear()
        _unshuffled.add(track)
        currentIndex = 0
    }

    @Synchronized
    fun setQueue(tracks: List<Track>, startIndex: Int = 0) {
        _queue.clear()
        _queue.addAll(tracks)
        _unshuffled.clear()
        _unshuffled.addAll(tracks)
        currentIndex = if (tracks.isEmpty()) -1 else startIndex.coerceIn(0, tracks.lastIndex)
    }

    @Synchronized
    fun addToQueue(track: Track): Boolean {
        _queue.add(track)
        _unshuffled.add(track)
        if (currentIndex == -1) currentIndex = 0
        return _queue.lastIndex == currentIndex + 1
    }

    @Synchronized
    fun playNext(track: Track) {
        if (_queue.isEmpty() || currentIndex < 0) {
            playSingle(track)
            return
        }
        val insertIdx = (currentIndex + 1).coerceAtMost(_queue.size)
        _queue.add(insertIdx, track)
        _unshuffled.add((_unshuffled.indexOfFirst { it.id == currentTrack?.id }.takeIf { it >= 0 }?.plus(1) ?: _unshuffled.size).coerceAtMost(_unshuffled.size), track)
    }

    @Synchronized
    fun appendRecommendations(tracks: List<Track>): List<Track> {
        val existing = mutableSetOf<String>()
        for (t in _queue) {
            existing.add(t.id)
            existing.add(t.sourceId)
        }
        val fresh = tracks.filter { track ->
            val duplicate = track.id in existing || track.sourceId in existing
            if (duplicate) {
                false
            } else {
                existing.add(track.id)
                existing.add(track.sourceId)
                true
            }
        }
        if (fresh.isNotEmpty()) {
            _queue.addAll(fresh)
            _unshuffled.addAll(fresh)
        }
        return fresh
    }

    @Synchronized
    fun updateCover(trackId: String, coverUrl: String): Boolean {
        var changed = false
        for (i in _queue.indices) {
            if (_queue[i].id == trackId && _queue[i].coverUrl != coverUrl) {
                _queue[i] = _queue[i].copy(coverUrl = coverUrl)
                changed = true
            }
        }
        for (i in _unshuffled.indices) {
            if (_unshuffled[i].id == trackId && _unshuffled[i].coverUrl != coverUrl) {
                _unshuffled[i] = _unshuffled[i].copy(coverUrl = coverUrl)
            }
        }
        return changed
    }

    @Synchronized
    fun reorder(from: Int, to: Int) {
        if (from !in _queue.indices || to !in _queue.indices || from == to) return
        val item = _queue.removeAt(from)
        _queue.add(to, item)
        currentIndex = when {
            currentIndex == from -> to
            from < currentIndex && to >= currentIndex -> currentIndex - 1
            from > currentIndex && to <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
    }

    @Synchronized
    fun removeAt(index: Int): Track? {
        if (index !in _queue.indices) return null
        val removed = _queue.removeAt(index)
        if (index < currentIndex) {
            currentIndex--
        } else if (currentIndex >= _queue.size) {
            currentIndex = _queue.lastIndex
        }
        return removed
    }

    @Synchronized
    fun jumpTo(index: Int): Track? {
        if (index !in _queue.indices) return null
        currentIndex = index
        return currentTrack
    }

    @Synchronized
    fun clearUpcoming() {
        if (currentIndex < 0 || currentIndex >= _queue.lastIndex) return
        _queue.subList(currentIndex + 1, _queue.size).clear()
    }

    @Synchronized
    fun shuffleUpcoming() {
        if (currentIndex < 0 || currentIndex >= _queue.lastIndex - 1) return
        val upcoming = _queue.subList(currentIndex + 1, _queue.size).toMutableList()
        upcoming.shuffle(random)
        for (i in upcoming.indices) {
            _queue[currentIndex + 1 + i] = upcoming[i]
        }
    }

    @Synchronized
    fun toggleShuffle(): Boolean {
        shuffleEnabled = !shuffleEnabled
        val cur = currentTrack ?: return shuffleEnabled
        if (shuffleEnabled) {
            val remaining = _queue.filterIndexed { idx, _ -> idx != currentIndex }.shuffled(random)
            _queue.clear()
            _queue.add(cur)
            _queue.addAll(remaining)
            currentIndex = 0
        } else {
            val counts = _queue.groupingBy { it.id }.eachCount().toMutableMap()
            val restored = _unshuffled.filter {
                val c = counts[it.id] ?: 0
                if (c > 0) {
                    counts[it.id] = c - 1
                    true
                } else {
                    false
                }
            }
            if (restored.isNotEmpty()) {
                _queue.clear()
                _queue.addAll(restored)
                currentIndex = _queue.indexOfFirst { it.id == cur.id }.coerceAtLeast(0)
            }
        }
        return shuffleEnabled
    }

    @Synchronized
    fun peekNext(): Track? {
        if (_queue.isEmpty() || currentIndex < 0) return null
        return when {
            repeatMode == RepeatMode.ONE -> currentTrack
            currentIndex < _queue.lastIndex -> _queue[currentIndex + 1]
            repeatMode == RepeatMode.ALL -> _queue.first()
            else -> null
        }
    }

    @Synchronized
    fun advanceNext(): Track? {
        if (_queue.isEmpty()) return null
        return when {
            repeatMode == RepeatMode.ONE -> currentTrack
            currentIndex < _queue.lastIndex -> {
                currentIndex++
                currentTrack
            }
            repeatMode == RepeatMode.ALL -> {
                currentIndex = 0
                currentTrack
            }
            else -> null
        }
    }

    @Synchronized
    fun advancePrevious(): Track? {
        if (_queue.isEmpty()) return null
        return when {
            currentIndex > 0 -> {
                currentIndex--
                currentTrack
            }
            repeatMode == RepeatMode.ALL -> {
                currentIndex = _queue.lastIndex
                currentTrack
            }
            else -> currentTrack
        }
    }
}
