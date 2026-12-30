package com.softify

import com.softify.core.model.LyricLine
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.data.lyrics.CompositeLyricsProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParallelLyricsPriorityTest {
    private val track = Track("tr1", "yt_tr1", "Main Rang Sharbaton Ka", "Atif Aslam", "Phata Poster", 263_000L)

    @Test
    fun slowerSyncedBeatsFasterPlainInParallelTier1() = runTest {
        val provider = CompositeLyricsProvider(
            syncedProviders = listOf(
                {
                    // Fast plain response
                    delay(10)
                    SyncedLyrics("tr1", emptyList(), "plain fast text", isSynced = false, providerName = "FastPlain")
                },
                {
                    // Fast wrong-duration synced response
                    delay(15)
                    SyncedLyrics(
                        "tr1",
                        listOf(LyricLine(5_000, "Start"), LyricLine(380_000, "WrongEnd")),
                        isSynced = true,
                        providerName = "WrongDuration",
                    )
                },
                {
                    // Slower valid synced response
                    delay(60)
                    SyncedLyrics(
                        "tr1",
                        listOf(LyricLine(10_000, "Main rang"), LyricLine(245_000, "End")),
                        isSynced = true,
                        providerName = "SlowValidSynced",
                    )
                },
            ),
            fallbackProviders = listOf(
                { SyncedLyrics("tr1", emptyList(), "Should not run", isSynced = false, providerName = "Tier2") },
            ),
        )

        val res = provider.getLyrics(track)
        assertNotNull(res)
        assertEquals("SlowValidSynced", res.providerName)
        assertTrue(res.isSynced)
    }

    @Test
    fun fallsBackToTier2OnlyWhenTier1ReturnsNothingValid() = runTest {
        val provider = CompositeLyricsProvider(
            syncedProviders = listOf(
                { error("provider timeout") },
                {
                    SyncedLyrics(
                        "tr1",
                        listOf(LyricLine(5_000, "Too short")),
                        isSynced = true,
                        providerName = "TooShort",
                    )
                },
            ),
            fallbackProviders = listOf(
                {
                    SyncedLyrics(
                        "tr1",
                        emptyList(),
                        "Line 1\nLine 2\nLine 3",
                        isSynced = false,
                        providerName = "Genius",
                    )
                },
            ),
        )
        val res = provider.getLyrics(track)
        assertNotNull(res)
        assertTrue(res.providerName.startsWith("Genius"))
        assertEquals(3, res.lines.size)
    }
}
