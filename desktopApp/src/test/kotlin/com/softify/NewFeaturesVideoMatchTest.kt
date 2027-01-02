package com.softify

import com.softify.data.importer.KeylessSpotifyImporter
import com.softify.data.importer.SpotifyEntityType
import com.softify.data.lyrics.LyricsRomanizer
import com.softify.data.search.YtMusicMoodsProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewFeaturesVideoMatchTest {

    @Test
    fun parsesSpotifyPlaylistAlbumTrackLinksAndUris() {
        val pl = KeylessSpotifyImporter.parseSpotifyEntity("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc")
        assertEquals(SpotifyEntityType.PLAYLIST, pl?.type)
        assertEquals("37i9dQZF1DXcBWIGoYBM5M", pl?.id)

        val al = KeylessSpotifyImporter.parseSpotifyEntity("spotify:album:5Z9iiGl2FcIfa3BMiv6OIw")
        assertEquals(SpotifyEntityType.ALBUM, al?.type)

        val tr = KeylessSpotifyImporter.parseSpotifyEntity("https://open.spotify.com/intl-en/track/4cOdK2wGLETKBW3PvgPWqT")
        assertEquals(SpotifyEntityType.TRACK, tr?.type)
    }

    @Test
    fun parsesPathfinderPlaylistPageTracksAndTotalCount() {
        val json = """
            {
              "data": {
                "playlistV2": {
                  "content": {
                    "totalCount": 245,
                    "items": [
                      {
                        "itemV2": {
                          "data": {
                            "__typename": "Track",
                            "uri": "spotify:track:4cOdK2wGLETKBW3PvgPWqT",
                            "name": "Never Gonna Give You Up",
                            "artists": {"items": [{"profile": {"name": "Rick Astley"}}]},
                            "albumOfTrack": {
                              "name": "Whenever You Need Somebody",
                              "coverArt": {"sources": [{"url": "https://i.scdn.co/image/ab67616d00001e02baf89eb11ec7c657805d2da0", "width": 300}]}
                            },
                            "trackDuration": {"totalMilliseconds": 213560}
                          }
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val page = KeylessSpotifyImporter.parsePathfinderPlaylistPage(json)
        assertEquals(245, page.totalCount)
        assertEquals(1, page.tracks.size)
        assertEquals("spotify_4cOdK2wGLETKBW3PvgPWqT", page.tracks.first().id)
        assertTrue(page.tracks.first().coverUrl!!.contains("ab67616d0000b273"))
    }

    @Test
    fun romanizerTransliteratesHindiHangulAndPreservesLatin() {
        val hindi = "थोड़ी थोड़ी कथई सी उसकी आँखें"
        assertTrue(LyricsRomanizer.needsRomanization(hindi))
        val rom = LyricsRomanizer.romanize(hindi)
        assertFalse(LyricsRomanizer.needsRomanization(rom))
        assertTrue(rom.contains("thod") || rom.contains("thor"), "Unexpected Hindi romanization: $rom")

        val korean = "사랑해"
        assertTrue(LyricsRomanizer.needsRomanization(korean))
        assertEquals("saranghae", LyricsRomanizer.romanize(korean))

        assertFalse(LyricsRomanizer.needsRomanization("Hello world"))
        assertEquals("Hello world", LyricsRomanizer.romanize("Hello world"))
    }

    @Test
    fun parsesYtmMoodsAndGenresSections() {
        val json = """
            {
              "contents": {
                "gridRenderer": {
                  "header": {"gridHeaderRenderer": {"title": {"runs": [{"text": "Moods & moments"}]}}},
                  "items": [
                    {
                      "musicNavigationButtonRenderer": {
                        "buttonText": {"runs": [{"text": "Chill"}]},
                        "solid": {"leftStripeColor": 4288988671},
                        "clickCommand": {"browseEndpoint": {"browseId": "FEmusic_moods_and_genres_category", "params": "gg123"}}
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val sections = YtMusicMoodsProvider.parseMoodsAndGenres(json)
        assertEquals(1, sections.size)
        assertEquals("Moods & moments", sections.first().title)
        assertEquals("Chill", sections.first().items.first().title)
        assertEquals("gg123", sections.first().items.first().params)
    }
}
