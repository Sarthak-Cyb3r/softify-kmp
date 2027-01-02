package com.softify

import com.softify.core.database.PlaylistDao
import com.softify.core.database.SoftifyDatabase
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.native.RustAudioEngine
import com.softify.data.artwork.SpotifyArtworkUrls
import com.softify.data.importer.KeylessSpotifyImporter
import com.softify.data.lyrics.CompositeLyricsProvider
import com.softify.data.lyrics.GeniusProvider
import com.softify.data.resolvers.YtDlpDesktopResolver
import com.softify.data.search.CompositeSearchEngine
import com.softify.desktop.MprisController
import com.softify.playback.SleepTimerController
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuditRegressionTest {

    @Test
    fun spotifyShortLinkRejectsSsrfHosts() {
        assertTrue(KeylessSpotifyImporter.isSpotifyShortLink("https://spotify.link/abc123"))
        assertFalse(KeylessSpotifyImporter.isSpotifyShortLink("http://spotify.link/abc123"))
        assertFalse(KeylessSpotifyImporter.isSpotifyShortLink("http://127.0.0.1:8080/admin?spotify.link"))
        assertFalse(KeylessSpotifyImporter.isSpotifyShortLink("https://evil.com/spotify.link"))
        assertFalse(KeylessSpotifyImporter.isSpotifyShortLink("https://user@spotify.link/abc"))
    }

    @Test
    fun spotifyArtworkUrlsEnforceHttpsAndExactHosts() {
        assertTrue(SpotifyArtworkUrls.isSpotifyCoverUrl("https://i.scdn.co/image/ab67616d0000b2731234"))
        assertTrue(SpotifyArtworkUrls.isSpotifyCoverUrl("https://mosaic.scdn.co/640/abcd"))
        assertTrue(SpotifyArtworkUrls.isSpotifyCoverUrl("https://image-cdn-fa.spotifycdn.com/image/ab67616d"))
        assertFalse(SpotifyArtworkUrls.isSpotifyCoverUrl("http://i.scdn.co/image/ab67616d0000b2731234"))
        assertFalse(SpotifyArtworkUrls.isSpotifyCoverUrl("https://evil.com/?x=.spotifycdn.com/image/foo"))
        assertFalse(SpotifyArtworkUrls.isSpotifyCoverUrl("http://evil.spotifycdn.com/image/foo"))
        assertFalse(SpotifyArtworkUrls.isSpotifyCoverUrl("https://user@i.scdn.co/image/ab67616d"))
    }

    @Test
    fun geniusPathRejectsOpenRedirectAndHostBypass() {
        assertTrue(GeniusProvider.isSafeGeniusPath("/Arijit-singh-kesariya-lyrics"))
        assertFalse(GeniusProvider.isSafeGeniusPath("//evil.com/lyrics"))
        assertFalse(GeniusProvider.isSafeGeniusPath(".evil.com/lyrics"))
        assertFalse(GeniusProvider.isSafeGeniusPath("@evil.com/lyrics"))
        assertFalse(GeniusProvider.isSafeGeniusPath("/foo\\bar"))
        assertFalse(GeniusProvider.isSafeGeniusPath("https://evil.com/lyrics"))
    }

    @Test
    fun ytdlpValidationRejectsInjectionAndCleartext() {
        assertTrue(YtDlpDesktopResolver.isValidVideoId("dQw4w9WgXcQ"))
        assertFalse(YtDlpDesktopResolver.isValidVideoId("--exec=id"))
        assertFalse(YtDlpDesktopResolver.isValidVideoId("short"))
        assertFalse(YtDlpDesktopResolver.isValidVideoId("dQw4w9WgXcQ&evil=1"))
        assertTrue(YtDlpDesktopResolver.isSafeStreamUrl("https://rr1---sn.googlevideo.com/videoplayback"))
        assertFalse(YtDlpDesktopResolver.isSafeStreamUrl("http://127.0.0.1/audio.m4a"))
        assertFalse(YtDlpDesktopResolver.isSafeStreamUrl("file:///etc/passwd"))
    }

    @Test
    fun playlistDaoPreservesOrderAfterRemoveAndRejectsBlankRename() {
        val dbFile = File.createTempFile("softify_audit_", ".db").also { it.deleteOnExit() }
        val dao = PlaylistDao(dbFile)
        try {
            val pl = dao.createPlaylist("Audit")
            val t0 = Track("t0", "t0", "Song 0", "Artist", durationMs = 100_000L)
            val t1 = Track("t1", "t1", "Song 1", "Artist", durationMs = 100_000L)
            val t2 = Track("t2", "t2", "Song 2", "Artist", durationMs = 100_000L)
            val t3 = Track("t3", "t3", "Song 3", "Artist", durationMs = 100_000L)
            dao.addTrack(pl.id, t0)
            dao.addTrack(pl.id, t1)
            dao.addTrack(pl.id, t2)
            dao.removeTrack(pl.id, "t0")
            dao.addTrack(pl.id, t3)
            assertEquals(listOf("t1", "t2", "t3"), dao.listTracks(pl.id).map { it.id })

            dao.renamePlaylist(pl.id, "   ")
            assertEquals("Audit", dao.listPlaylists().first { it.id == pl.id }.name)
        } finally {
            dao.close()
            dbFile.delete()
        }
    }

    @Test
    fun databaseIgnoresBlankSpotifyArtworkCacheWrite() {
        val dbFile = File.createTempFile("softify_art_", ".db").also { it.deleteOnExit() }
        val db = SoftifyDatabase(dbFile)
        try {
            db.saveSpotifyArtwork("song|artist", "   ")
            assertNull(db.getSpotifyArtwork("song|artist"))
            db.saveSpotifyArtwork("song|artist", "https://i.scdn.co/image/123")
            assertEquals("https://i.scdn.co/image/123", db.getSpotifyArtwork("song|artist"))
        } finally {
            db.close()
            dbFile.delete()
        }
    }

    @Test
    fun compositeLyricsDoesNotMarkKineticFallbackAsSyncedOrMisrouteUnknownProvider() = runBlocking {
        val track = Track("yt_1", "1", "Test", "Artist", durationMs = 180_000L)
        val plain = SyncedLyrics(
            trackId = track.id,
            lines = emptyList(),
            plainLyrics = "Line one\nLine two\nLine three",
            isSynced = false,
            providerName = "Genius",
        )
        val provider = CompositeLyricsProvider(
            syncedProviders = listOf { plain },
            namedProviders = mapOf("Genius" to { plain }),
        )
        val result = provider.getLyrics(track)
        assertEquals(3, result?.lines?.size)
        assertFalse(result?.isSynced ?: true)
        assertNull(provider.getLyricsFromProvider(track, "DoesNotExist"))
    }

    @Test
    fun compositeSearchMergesBothCoverAndDuration() {
        val engine = CompositeSearchEngine(
            ytSearch = { _, _ -> emptyList() },
            saavnSearch = { _, _ -> emptyList() },
        )
        val saavnTrack = Track(
            id = "saavn_1",
            sourceId = "1",
            title = "Kesariya",
            artist = "Arijit Singh",
            durationMs = 268_000L,
            coverUrl = "https://i.scdn.co/image/abc",
        )
        val ytTrack = Track(
            id = "yt_1",
            sourceId = "1",
            title = "Kesariya",
            artist = "Arijit Singh",
            durationMs = 0L,
            coverUrl = null,
        )
        val ranked = engine.rankAndDeduplicate(
            query = "Kesariya",
            batches = listOf(
                "jiosaavn" to listOf(saavnTrack),
                "ytmusic" to listOf(ytTrack),
            ),
        )
        assertEquals(1, ranked.size)
        assertEquals("https://i.scdn.co/image/abc", ranked[0].coverUrl)
        assertEquals(268_000L, ranked[0].durationMs)
    }

    @Test
    fun sleepTimerCancelAndFormatLabelAreSafe() {
        val timer = SleepTimerController(onExpire = {})
        try {
            assertEquals("Off", timer.formatLabel())
            timer.setMinutes(5)
            timer.cancel()
            assertEquals("Off", timer.formatLabel())
            timer.setEndOfTrack(true)
            assertEquals("End of track", timer.formatLabel())
        } finally {
            timer.close()
        }
    }

    @Test
    fun eqMappingSanitizesNanAndInf() {
        val mapped = RustAudioEngine.mapEq10To14(listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY))
        assertEquals(14, mapped.size)
        assertTrue(mapped.all { it.isFinite() && it in -12f..12f })
    }

    @Test
    fun mprisControllerNoOpsSafelyWithoutNativeLib() {
        val mpris = MprisController(lib = null)
        assertFalse(mpris.isAvailable)
        val t = Track("yt_abc", "abc", "Kesariya", "Arijit Singh", durationMs = 268_000L)
        mpris.publishNowPlaying(t, isPlaying = true, positionMs = 1_000L, durationMs = 268_000L)
        mpris.publishNowPlaying(t, isPlaying = false, positionMs = 1_200L, durationMs = 268_000L)
        mpris.close()
    }
}
