package com.softify

import com.softify.core.model.SessionSnapshot
import com.softify.core.model.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SessionPersistenceTest {
    @Test
    fun roundtripPreservesExactTrackIndexAndPosition() {
        val t1 = Track("id1", "yt_1", "Song 1", "Artist 1", durationMs = 240_000L)
        val t2 = Track("id2", "yt_2", "Song 2", "Artist 2", durationMs = 210_000L)
        val raw = SessionSnapshot.encode(SessionSnapshot(listOf(t1, t2), currentIndex = 1, positionMs = 93_450L))
        val decoded = SessionSnapshot.decode(raw)
        assertNotNull(decoded)
        assertEquals(1, decoded.currentIndex)
        assertEquals(93_450L, decoded.positionMs)
        assertEquals("id2", decoded.currentTrack?.id)
    }

    @Test
    fun clampsOutOfBoundsIndexAndNegativePosition() {
        val t1 = Track("id1", "yt_1", "Song 1", "Artist 1", durationMs = 200_000L)
        val raw = """{"queue":[{"id":"id1","sourceId":"yt_1","title":"Song 1","artist":"Artist 1","durationMs":200000}],"currentIndex":99,"positionMs":-5000}"""
        val decoded = SessionSnapshot.decode(raw)
        assertNotNull(decoded)
        assertEquals(0, decoded.currentIndex)
        assertEquals(0L, decoded.positionMs)
    }

    @Test
    fun rejectsCorruptAndEmptySessionJson() {
        assertNull(SessionSnapshot.decode(null))
        assertNull(SessionSnapshot.decode(""))
        assertNull(SessionSnapshot.decode("{not-json"))
        assertNull(SessionSnapshot.decode("""{"queue":[],"currentIndex":0,"positionMs":5000}"""))
    }
}
