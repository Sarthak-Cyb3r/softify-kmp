package com.softify.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SessionSnapshot(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
) {
    val currentTrack: Track?
        get() = queue.getOrNull(currentIndex)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(snapshot: SessionSnapshot): String = json.encodeToString(snapshot.copy(
            positionMs = snapshot.positionMs.coerceAtLeast(0L),
            currentIndex = if (snapshot.queue.isEmpty()) -1 else snapshot.currentIndex.coerceIn(0, snapshot.queue.lastIndex),
        ))

        fun decode(raw: String?): SessionSnapshot? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val parsed = json.decodeFromString<SessionSnapshot>(raw)
                if (parsed.queue.isEmpty()) return@runCatching null
                parsed.copy(
                    currentIndex = parsed.currentIndex.coerceIn(0, parsed.queue.lastIndex),
                    positionMs = parsed.positionMs.coerceAtLeast(0L),
                )
            }.getOrNull()
        }
    }
}
