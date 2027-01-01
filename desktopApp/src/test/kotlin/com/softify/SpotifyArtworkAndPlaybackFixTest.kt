package com.softify

import com.softify.core.model.RepeatMode
import com.softify.core.model.Track
import com.softify.data.artwork.SpotifyArtworkResolver
import com.softify.playback.QueueManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpotifyArtworkAndPlaybackFixTest {

    @Test
    fun acceptsOnlySpotifyCdnCoverUrls() {
        assertTrue(SpotifyArtworkResolver.isSpotifyCoverUrl("https://i.scdn.co/image/ab67616d0000b273afd2bc3f876235be94c0d36d"))
        assertTrue(SpotifyArtworkResolver.isSpotifyCoverUrl("https://image-cdn-ak.spotifycdn.com/image/ab67616d00001e02baf89eb11ec7c657805d2da0"))
        assertFalse(SpotifyArtworkResolver.isSpotifyCoverUrl("https://yt3.googleusercontent.com/abc=w544-h544"))
        assertFalse(SpotifyArtworkResolver.isSpotifyCoverUrl("https://c.saavncdn.com/123/cover.jpg"))
        assertFalse(SpotifyArtworkResolver.isSpotifyCoverUrl(null))
        assertFalse(SpotifyArtworkResolver.isSpotifyCoverUrl(""))
    }

    @Test
    fun upgradesSpotifyImageUrlTo640() {
        val med = "https://image-cdn-ak.spotifycdn.com/image/ab67616d00001e02baf89eb11ec7c657805d2da0"
        val sml = "https://i.scdn.co/image/ab67616d00004851afd2bc3f876235be94c0d36d"
        assertTrue(SpotifyArtworkResolver.upgradeSpotifyImageUrl(med).contains("ab67616d0000b273"))
        assertTrue(SpotifyArtworkResolver.upgradeSpotifyImageUrl(sml).contains("ab67616d0000b273"))
    }

    @Test
    fun extractsBestMatchingSpotifyCoverFromSearchJson() {
        val payload = """
            {
              "tracks": {
                "items": [
                  {
                    "name": "Pehli Dafa (Remix)",
                    "artists": [{"name": "DJ Someone"}],
                    "album": {
                      "images": [
                        {"url": "https://i.scdn.co/image/ab67616d00001e02000000000000000000000001", "width": 300}
                      ]
                    }
                  },
                  {
                    "name": "Pehli Dafa",
                    "artists": [{"name": "Atif Aslam"}, {"name": "Shiraz Uppal"}],
                    "album": {
                      "images": [
                        {"url": "https://i.scdn.co/image/ab67616d00001e02afd2bc3f876235be94c0d36d", "width": 300},
                        {"url": "https://i.scdn.co/image/ab67616d0000b273afd2bc3f876235be94c0d36d", "width": 640}
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val url = SpotifyArtworkResolver.extractBestCoverUrl(payload, "Pehli Dafa", "Atif Aslam")
        assertEquals("https://i.scdn.co/image/ab67616d0000b273afd2bc3f876235be94c0d36d", url)
    }

    @Test
    fun extractsBestMatchingSpotifyCoverFromPathfinderJson() {
        val payload = """
            {
              "data": {
                "searchV2": {
                  "tracksV2": {
                    "items": [
                      {
                        "item": {
                          "data": {
                            "name": "Zaalima (Lofi Remix)",
                            "artists": {"items": [{"profile": {"name": "DJ Test"}}]},
                            "albumOfTrack": {
                              "coverArt": {
                                "sources": [
                                  {"url": "https://i.scdn.co/image/ab67616d00001e02000000000000000000000001", "width": 300}
                                ]
                              }
                            }
                          }
                        }
                      },
                      {
                        "item": {
                          "data": {
                            "name": "Zaalima",
                            "artists": {"items": [{"profile": {"name": "Arijit Singh"}}, {"profile": {"name": "Harshdeep Kaur"}}]},
                            "albumOfTrack": {
                              "coverArt": {
                                "sources": [
                                  {"url": "https://i.scdn.co/image/ab67616d00001e02fced3ea9af59ad98c142279e", "width": 300},
                                  {"url": "https://i.scdn.co/image/ab67616d00004851fced3ea9af59ad98c142279e", "width": 64}
                                ]
                              }
                            }
                          }
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val url = SpotifyArtworkResolver.extractBestPathfinderCoverUrl(payload, "Zaalima", "Arijit Singh")
        assertEquals("https://i.scdn.co/image/ab67616d0000b273fced3ea9af59ad98c142279e", url)
    }

    @Test
    fun strictSpotifyOnlyStripsNonSpotifyCoversWithoutApiKeys() {
        val t = Track(
            id = "ytm_1",
            sourceId = "ytm_1",
            title = "Badtameez Dil",
            artist = "Pritam",
            coverUrl = "https://yt3.googleusercontent.com/nonspotify=w544-h544",
        )
        val resolver = SpotifyArtworkResolver(
            http = com.softify.core.network.HttpClientFactory.create(),
            spotifyOnlyProvider = { true },
        )
        assertTrue(resolver.isReady())
        assertNull(resolver.applyCached(t).coverUrl)
    }

    @Test
    fun queueManagerPeekNextRespectsRepeatOne() {
        val qm = QueueManager()
        val a = Track("a", "a", "A", "Artist")
        val b = Track("b", "b", "B", "Artist")
        qm.setQueue(listOf(a, b), startIndex = 0)
        qm.repeatMode = RepeatMode.ONE
        assertEquals("a", qm.peekNext()?.id)
    }

    @Test
    fun queueManagerPlayNextInsertsImmediatelyAfterCurrent() {
        val qm = QueueManager()
        val a = Track("a", "a", "A", "Artist")
        val b = Track("b", "b", "B", "Artist")
        val c = Track("c", "c", "C", "Artist")
        qm.setQueue(listOf(a, b), startIndex = 0)
        qm.playNext(c)
        assertEquals(listOf("a", "c", "b"), qm.queue.map { it.id })
    }
}
