package com.softify

import com.softify.core.model.Track
import com.softify.playback.QueueManager
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QueueManagerExtrasTest {
    private fun track(i: Int) = Track("id-$i", "src-$i", "Song $i", "Artist $i", durationMs = 180_000L)

    @Test
    fun jumpClearAndShuffleUpcomingPreserveCurrentAndHistory() {
        val qm = QueueManager(Random(42))
        val items = (0..5).map(::track)
        qm.setQueue(items, startIndex = 0)

        assertNull(qm.jumpTo(99))
        assertEquals("id-2", qm.jumpTo(2)?.id)

        qm.shuffleUpcoming()
        assertEquals(listOf("id-0", "id-1", "id-2"), qm.queue.take(3).map { it.id })
        assertEquals(setOf("id-3", "id-4", "id-5"), qm.queue.drop(3).map { it.id }.toSet())

        qm.clearUpcoming()
        assertEquals(listOf("id-0", "id-1", "id-2"), qm.queue.map { it.id })
        assertEquals("id-2", qm.currentTrack?.id)
    }
}
