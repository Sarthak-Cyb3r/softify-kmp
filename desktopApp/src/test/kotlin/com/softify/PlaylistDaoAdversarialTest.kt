package com.softify

import com.softify.core.database.PlaylistDao
import com.softify.core.model.Track
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistDaoAdversarialTest {
    private fun withTempDao(block: (PlaylistDao) -> Unit) {
        val file = createTempFile("softify-playlist-test-", ".db").toFile()
        file.delete()
        val dao = PlaylistDao(file)
        try {
            block(dao)
        } finally {
            dao.close()
            file.delete()
            file.parentFile?.listFiles { f -> f.name.startsWith(file.name) }?.forEach { it.delete() }
        }
    }

    @Test
    fun crudRenameDuplicateIgnoreAndDeleteCascade() = withTempDao { dao ->
        val pl = dao.createPlaylist("   ")
        assertEquals("New Playlist", pl.name)

        dao.renamePlaylist(pl.id, "  Late Night Drives  ")
        assertEquals("Late Night Drives", dao.listPlaylists().single().name)

        val t1 = Track("t1", "yt_1", "Song One", "Artist A", "Album 1", 210_000L, "https://img/1.jpg")
        val t2 = Track("t2", "yt_2", "Song Two", "Artist B", "Album 2", 195_000L, "https://img/2.jpg")
        dao.addTrack(pl.id, t1)
        dao.addTrack(pl.id, t1) // duplicate ignored
        dao.addTrack(pl.id, t2)

        val tracks = dao.listTracks(pl.id)
        assertEquals(2, tracks.size)
        assertEquals(listOf("t1", "t2"), tracks.map { it.id })

        dao.removeTrack(pl.id, "t1")
        assertEquals(listOf("t2"), dao.listTracks(pl.id).map { it.id })

        dao.deletePlaylist(pl.id)
        assertTrue(dao.listPlaylists().isEmpty())
        assertTrue(dao.listTracks(pl.id).isEmpty())
    }
}
