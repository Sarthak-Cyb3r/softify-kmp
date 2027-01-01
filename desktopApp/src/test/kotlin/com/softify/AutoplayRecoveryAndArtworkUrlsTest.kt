package com.softify

import com.softify.core.model.Track
import com.softify.data.artwork.SpotifyArtworkUrls
import com.softify.playback.AutoplayRecovery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AutoplayRecoveryAndArtworkUrlsTest {

    @Test
    fun thumbnailUrlDownshiftsToFast300pxAndFullResUpgradesTo640px() {
        val full = "https://i.scdn.co/image/ab67616d0000b273fced3ea9af59ad98c142279e"
        val thumb = SpotifyArtworkUrls.toThumbnailUrl(full)
        assertTrue(thumb.contains("ab67616d00001e02"))
        assertEquals(full, SpotifyArtworkUrls.toFullResUrl(thumb))
    }

    @Test
    fun extractIndividualArtistsSplitsMultiArtistCreditsCleanly() {
        val list = AutoplayRecovery.extractIndividualArtists("Pritam, Arijit Singh & Palak Muchhal feat. Reble")
        assertEquals(listOf("Pritam", "Arijit Singh", "Palak Muchhal"), list)
    }

    @Test
    fun recoveryFallsBackToArtistAndTrendingWhenPrimaryIsEmpty() = runTest {
        val seed = Track("ytm_1", "ytm_1", "Dhokha Dhadi", "Pritam, Arijit Singh")
        val calls = mutableListOf<String>()
        val recovery = AutoplayRecovery(
            fetchPrimary = { _, _ -> emptyList() },
            searchByQuery = { q, _ ->
                calls.add(q)
                if (q.contains("trending")) {
                    listOf(
                        Track("ytm_2", "ytm_2", "Kesariya", "Arijit Singh"),
                        Track("ytm_3", "ytm_3", "Zaalima", "Arijit Singh"),
                        Track("ytm_4", "ytm_4", "Tum Hi Ho", "Arijit Singh"),
                        Track("ytm_5", "ytm_5", "Chaleya", "Arijit Singh"),
                        Track("ytm_6", "ytm_6", "Apna Bana Le", "Arijit Singh"),
                    )
                } else {
                    emptyList()
                }
            },
        )
        val batch = recovery.fetchFreshBatch(seed, existingQueue = listOf(seed))
        assertEquals(5, batch.size)
        assertTrue(calls.any { it.startsWith("Pritam") })
        assertTrue(calls.any { it.contains("trending") })
    }

    @Test
    fun recoveryDeduplicatesExistingQueueAndSeed() = runTest {
        val seed = Track("ytm_1", "ytm_1", "Zaalima", "Arijit Singh")
        val dup = Track("saavn_1", "saavn_1", "Zaalima", "Arijit Singh")
        val fresh = Track("ytm_2", "ytm_2", "Channa Mereya", "Arijit Singh")
        val recovery = AutoplayRecovery(
            fetchPrimary = { _, _ -> listOf(seed, dup, fresh) },
            searchByQuery = { _, _ -> emptyList() },
        )
        val batch = recovery.fetchFreshBatch(seed, existingQueue = listOf(seed), desiredMin = 1)
        assertEquals(listOf("ytm_2"), batch.map { it.id })
    }
}
