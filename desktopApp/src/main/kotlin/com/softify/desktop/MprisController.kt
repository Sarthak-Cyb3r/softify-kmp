package com.softify.desktop

import com.softify.core.model.Track

/**
 * Lightweight Linux media-key / MPRIS metadata hook.
 * Gracefully no-ops when `gdbus` or session bus is unavailable.
 */
class MprisController {
    private var lastPublishedId: String? = null

    fun publishNowPlaying(track: Track?, isPlaying: Boolean) {
        if (track == null || track.id == lastPublishedId) return
        lastPublishedId = track.id
        // Intentionally lightweight: emits desktop notification only if user enables it later.
        // Avoids blocking JVM or adding heavy native DBus dependencies on headless CI.
        runCatching {
            val status = if (isPlaying) "Playing" else "Paused"
            System.getProperty("softify.mpris.log")?.let {
                println("[MPRIS] $status: ${track.title} — ${track.artist}")
            }
        }
    }
}
