package com.softify

import com.softify.core.model.Track
import com.softify.data.recommend.RecommendationCandidate
import com.softify.data.recommend.RecommendationEngine
import com.softify.data.recommend.SessionFeedbackTracker
import com.softify.data.recommend.YtMusicRadioProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecommendationEngineTest {
    private fun track(id: String, title: String, artist: String, durMs: Long = 210_000L) =
        Track(id = id, sourceId = id, title = title, artist = artist, durationMs = durMs)

    @Test
    fun rerankerEnforcesArtistDiversityFiltersVariantsAndAppliesFeedback() {
        val seed = track("1", "Kesariya", "Arijit Singh")
        val feedback = SessionFeedbackTracker()
        val skipped = track("9", "Bad Song", "Skip Artist")
        feedback.recordSkip(skipped)

        val candidates = listOf(
            RecommendationCandidate(isRadio = true, rank = 0, track = track("1", "Kesariya", "Arijit Singh")),
            RecommendationCandidate(isRadio = true, rank = 1, track = track("2", "Apna Bana Le", "Arijit Singh")),
            RecommendationCandidate(isRadio = true, rank = 2, track = track("3", "Tum Hi Ho", "Arijit Singh")),
            RecommendationCandidate(isRadio = true, rank = 3, track = track("4", "Kesariya (Slowed + Reverb)", "Arijit Singh")),
            RecommendationCandidate(isRadio = false, rank = 0, track = track("6", "Channa Mereya (Slowed + Reverb)", "Arijit Singh")),
            RecommendationCandidate(isRadio = true, rank = 1, track = track("5", "Pasoori", "Ali Sethi")),
            RecommendationCandidate(isRadio = true, rank = 0, track = skipped),
        )

        val ranked = RecommendationEngine.scoreAndRerank(
            seed = seed,
            candidates = candidates,
            feedback = feedback,
        )
        assertFalse(ranked.any { it.title == "Kesariya" })
        assertFalse(ranked.any { it.title == "Kesariya (Slowed + Reverb)" })
        // Diversity after Arijit seed picks Ali Sethi first
        assertEquals("Ali Sethi", ranked.first().artist)
        // Skipped track and variant pushed behind clean candidates
        val pasooriIdx = ranked.indexOfFirst { it.id == "5" }
        val variantIdx = ranked.indexOfFirst { it.id == "6" }
        val skippedIdx = ranked.indexOfFirst { it.id == "9" }
        assertTrue(pasooriIdx < variantIdx)
        assertTrue(pasooriIdx < skippedIdx)
    }

    @Test
    fun radioEndpointPrioritizedOverSearchAndSurvivesFailure() = runTest {
        val seed = track("ytm_seed1", "Blinding Lights", "The Weeknd")
        val engine = RecommendationEngine(
            fetchYtRadio = { vid, _ ->
                assertEquals("seed1", vid)
                listOf(
                    track("ytm_r1", "Save Your Tears", "The Weeknd"),
                    track("ytm_r2", "Midnight City", "M83"),
                )
            },
            searchCatalog = { _, _ -> error("search offline") },
        )

        val recs = engine.generateUpNext(seed = seed, desiredCount = 10)
        assertEquals(listOf("ytm_r2", "ytm_r1"), recs.map { it.id })
    }

    @Test
    fun parsesYtMusicPlaylistPanelRadioPayload() {
        val json = """
            {
              "contents": {
                "singleColumnMusicWatchNextResultsRenderer": {
                  "tabbedRenderer": {
                    "watchNextTabbedResultsRenderer": {
                      "tabs": [{
                        "tabRenderer": {
                          "content": {
                            "musicQueueRenderer": {
                              "content": {
                                "playlistPanelRenderer": {
                                  "contents": [
                                    {
                                      "playlistPanelVideoRenderer": {
                                        "videoId": "SEED",
                                        "title": {"runs": [{"text": "Seed Song"}]},
                                        "longBylineText": {"runs": [{"text": "Artist A • Album A"}]},
                                        "lengthText": {"runs": [{"text": "3:30"}]},
                                        "thumbnail": {"thumbnails": [{"url": "https://img/seed.jpg"}]}
                                      }
                                    },
                                    {
                                      "playlistPanelVideoRenderer": {
                                        "videoId": "NEXT1",
                                        "title": {"runs": [{"text": "Radio Neighbor"}]},
                                        "longBylineText": {"runs": [{"text": "Artist B • Album B"}]},
                                        "lengthText": {"runs": [{"text": "4:05"}]},
                                        "thumbnail": {"thumbnails": [{"url": "https://img/next1.jpg"}]}
                                      }
                                    }
                                  ]
                                }
                              }
                            }
                          }
                        }
                      }]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = YtMusicRadioProvider.parsePlaylistPanel(json, excludeVideoId = "SEED")
        assertEquals(1, parsed.size)
        assertEquals("ytm_NEXT1", parsed[0].id)
        assertEquals("Radio Neighbor", parsed[0].title)
        assertEquals("Artist B", parsed[0].artist)
        assertEquals("Album B", parsed[0].album)
        assertEquals(245_000L, parsed[0].durationMs)
    }

    @Test
    fun homeFeedHandlesColdStartAndMoods() = runTest {
        val queriesSeen = mutableListOf<String>()
        val engine = RecommendationEngine(
            fetchYtRadio = { _, _ -> emptyList() },
            searchCatalog = { q, _ ->
                queriesSeen.add(q)
                listOf(track("t1", "Mood Track", "Artist M"))
            },
        )

        val cold = engine.generateHomeFeed(mood = "All", history = emptyList(), likes = emptyList())
        assertEquals(1, cold.size)
        assertTrue(queriesSeen.last().contains("trending", ignoreCase = true))

        val workout = engine.generateHomeFeed(mood = "Workout", history = emptyList(), likes = emptyList())
        assertEquals(1, workout.size)
        assertTrue(queriesSeen.last().contains("workout", ignoreCase = true))
    }
}
