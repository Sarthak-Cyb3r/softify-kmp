package com.softify

import com.softify.core.model.Track
import com.softify.data.search.CompositeSearchEngine
import com.softify.data.search.MonochromeSearchProvider
import com.softify.data.search.SaavnSearchProvider
import com.softify.data.search.SearchHistoryStore
import com.softify.data.search.SearchSourceFilter
import com.softify.data.search.YtMusicSearchProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompositeSearchEngineTest {
    @Test
    fun fansOutInParallelDeduplicatesAndPrefersHigherFidelity() = runTest {
        val engine = CompositeSearchEngine(
            ytSearch = { _, _ ->
                listOf(
                    Track("ytm_1", "ytm_1", "Kesariya", "Arijit Singh", durationMs = 268_000),
                    Track("ytm_2", "ytm_2", "Kesariya (Slowed + Reverb)", "Arijit Singh", durationMs = 310_000),
                    Track("ytm_3", "ytm_3", "Apna Bana Le", "Arijit Singh", durationMs = 261_000),
                )
            },
            saavnSearch = { _, _ ->
                listOf(
                    Track("saavn_1", "saavn_1", "Kesariya", "Arijit Singh", coverUrl = "https://img/500.jpg", durationMs = 268_000),
                )
            },
            monochromeSearch = { _, _ ->
                listOf(
                    Track("mono_1", "mono_1", "Kesariya", "Arijit Singh", durationMs = 268_000),
                )
            },
        )

        val resp = engine.search("Kesariya")
        assertEquals(listOf("monochrome", "jiosaavn", "ytmusic"), resp.providersHit)
        // Only 2 unique tracks: Kesariya (YTM rank authority beats Saavn cover/dup) and Apna Bana Le
        assertEquals(2, resp.results.size)
        assertEquals("ytm_1", resp.results.first().id)
    }

    @Test
    fun survivesFailingAndSlowProviders() = runTest {
        val engine = CompositeSearchEngine(
            ytSearch = { _, _ -> error("503 upstream") },
            saavnSearch = { _, _ ->
                listOf(Track("saavn_9", "saavn_9", "Pasoori", "Ali Sethi", durationMs = 224_000))
            },
            monochromeSearch = { _, _ ->
                delay(5_000L)
                emptyList()
            },
            providerTimeoutMs = 150L,
        )

        val resp = engine.search("Pasoori")
        assertEquals(listOf("jiosaavn"), resp.providersHit)
        assertEquals(listOf("saavn_9"), resp.results.map { it.id })
    }

    @Test
    fun sourceFilterIsolatesEachProvider() {
        val mixed = listOf(
            Track("ytm_1", "ytm_1", "A", "X"),
            Track("saavn_2", "saavn_2", "B", "Y"),
            Track("mono_3", "mono_3", "C", "Z"),
        )
        assertEquals(3, CompositeSearchEngine.filterBySource(mixed, SearchSourceFilter.ALL).size)
        assertEquals(listOf("ytm_1"), CompositeSearchEngine.filterBySource(mixed, SearchSourceFilter.YOUTUBE).map { it.id })
        assertEquals(listOf("saavn_2"), CompositeSearchEngine.filterBySource(mixed, SearchSourceFilter.SAAVN).map { it.id })
        assertEquals(listOf("mono_3"), CompositeSearchEngine.filterBySource(mixed, SearchSourceFilter.FLAC).map { it.id })
    }

    @Test
    fun parsesYtSuggestionsAndSaavnAndMonochromePayloads() {
        val ytSuggestJson = """
            {
              "contents": [
                {
                  "searchSuggestionsSectionRenderer": {
                    "contents": [
                      {"searchSuggestionRenderer": {"navigationEndpoint": {"searchEndpoint": {"query": "kesariya arijit"}}}},
                      {"searchSuggestionRenderer": {"suggestion": {"runs": [{"text": "kesariya"}, {"text": " lofi"}]}}}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals(listOf("kesariya arijit", "kesariya lofi"), YtMusicSearchProvider.parseSuggestions(ytSuggestJson))

        val saavnJson = """
            {
              "results": [
                {
                  "id": "abc123",
                  "title": "Tum Hi Ho &amp; More",
                  "image": "http://c.saavncdn.com/foo_150x150.jpg",
                  "more_info": {
                    "album": "Aashiqui 2",
                    "duration": "262",
                    "artistMap": {"primary_artists": [{"name": "Arijit Singh"}]}
                  }
                }
              ]
            }
        """.trimIndent()
        val saavnTracks = SaavnSearchProvider.parseSearchResults(saavnJson)
        assertEquals(1, saavnTracks.size)
        assertEquals("saavn_abc123", saavnTracks[0].id)
        assertEquals("Tum Hi Ho & More", saavnTracks[0].title)
        assertEquals("https://c.saavncdn.com/foo_500x500.jpg", saavnTracks[0].coverUrl)
        assertEquals(262_000L, saavnTracks[0].durationMs)

        val monoJson = """
            {
              "data": {
                "items": [
                  {
                    "id": "777",
                    "title": "Blinding Lights",
                    "duration": 200,
                    "artist": {"name": "The Weeknd"},
                    "album": {"title": "After Hours", "cover": "ab-cd-ef"}
                  }
                ]
              }
            }
        """.trimIndent()
        val monoTracks = MonochromeSearchProvider.parseSearchResults(monoJson)
        assertEquals(1, monoTracks.size)
        assertEquals("mono_777", monoTracks[0].id)
        assertEquals("The Weeknd", monoTracks[0].artist)
        assertTrue(monoTracks[0].coverUrl!!.contains("ab/cd/ef"))
    }

    @Test
    fun searchHistoryDeduplicatesCaseInsensitivelyAndCapsSize() {
        val h1 = SearchHistoryStore.record(emptyList(), "Arijit")
        val h2 = SearchHistoryStore.record(h1, "Pasoori")
        val h3 = SearchHistoryStore.record(h2, "arijit")
        assertEquals(listOf("arijit", "Pasoori"), h3)

        var rolling = emptyList<String>()
        for (i in 1..20) rolling = SearchHistoryStore.record(rolling, "q$i")
        assertEquals(15, rolling.size)
        assertEquals("q20", rolling.first())
        assertFalse(rolling.contains("q1"))

        val roundTrip = SearchHistoryStore.decode(SearchHistoryStore.encode(h3))
        assertEquals(h3, roundTrip)
    }
}
