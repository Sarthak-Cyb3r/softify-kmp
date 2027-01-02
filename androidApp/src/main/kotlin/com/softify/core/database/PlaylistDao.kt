package com.softify.core.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.softify.core.model.Playlist
import com.softify.core.model.Track
import java.io.File
import java.util.UUID

/**
 * Android-native Playlists DAO matching desktop `PlaylistDao` API byte-for-byte.
 */
class PlaylistDao(
    dbFile: File = File("/data/data/com.softify.kmp/files/softify.db"),
) {
    private val db: SQLiteDatabase

    init {
        dbFile.parentFile?.mkdirs()
        db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        db.enableWriteAheadLogging()
        db.setForeignKeyConstraintsEnabled(true)
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlists (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                cover_url TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlist_tracks (
                playlist_id TEXT NOT NULL,
                track_id TEXT NOT NULL,
                source_id TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT,
                duration_ms INTEGER NOT NULL,
                cover_url TEXT,
                position INTEGER NOT NULL,
                PRIMARY KEY (playlist_id, track_id),
                FOREIGN KEY (playlist_id) REFERENCES playlists(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
    }

    @Synchronized
    fun createPlaylist(name: String): Playlist {
        val clean = name.trim().ifEmpty { "New Playlist" }
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val cv = ContentValues().apply {
            put("id", id)
            put("name", clean)
            put("created_at", System.currentTimeMillis())
        }
        db.insert("playlists", null, cv)
        return Playlist(id = id, name = clean)
    }

    @Synchronized
    fun importPlaylist(name: String, coverUrl: String?, tracks: List<Track>): Playlist {
        val clean = name.trim().ifEmpty { "Imported Playlist" }
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val resolvedCover = coverUrl ?: tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
        db.beginTransaction()
        try {
            val plCv = ContentValues().apply {
                put("id", id)
                put("name", clean)
                put("cover_url", resolvedCover)
                put("created_at", System.currentTimeMillis())
            }
            db.insert("playlists", null, plCv)
            tracks.forEachIndexed { idx, track ->
                val cv = ContentValues().apply {
                    put("playlist_id", id)
                    put("track_id", track.id)
                    put("source_id", track.sourceId)
                    put("title", track.title)
                    put("artist", track.artist)
                    put("album", track.album)
                    put("duration_ms", track.durationMs)
                    put("cover_url", track.coverUrl)
                    put("position", idx)
                }
                db.insertWithOnConflict("playlist_tracks", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return Playlist(id = id, name = clean, coverUrl = resolvedCover, trackIds = tracks.map { it.id })
    }

    @Synchronized
    fun renamePlaylist(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val cv = ContentValues().apply { put("name", clean) }
        db.update("playlists", cv, "id = ?", arrayOf(id))
    }

    @Synchronized
    fun deletePlaylist(id: String) {
        db.delete("playlists", "id = ?", arrayOf(id))
    }

    @Synchronized
    fun listPlaylists(): List<Playlist> {
        val out = mutableListOf<Playlist>()
        db.rawQuery("SELECT id, name, cover_url FROM playlists ORDER BY created_at DESC", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                out.add(
                    Playlist(
                        id = id,
                        name = c.getString(1),
                        coverUrl = if (c.isNull(2)) null else c.getString(2),
                        trackIds = listTracks(id).map { it.id },
                    ),
                )
            }
        }
        return out
    }

    @Synchronized
    fun addTrack(playlistId: String, track: Track) {
        val nextPos = db.rawQuery(
            "SELECT COALESCE(MAX(position) + 1, 0) FROM playlist_tracks WHERE playlist_id = ?",
            arrayOf(playlistId),
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        val cv = ContentValues().apply {
            put("playlist_id", playlistId)
            put("track_id", track.id)
            put("source_id", track.sourceId)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("duration_ms", track.durationMs)
            put("cover_url", track.coverUrl)
            put("position", nextPos)
        }
        db.insertWithOnConflict("playlist_tracks", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        if (!track.coverUrl.isNullOrBlank()) {
            db.execSQL(
                "UPDATE playlists SET cover_url = COALESCE(cover_url, ?) WHERE id = ?",
                arrayOf(track.coverUrl, playlistId),
            )
        }
    }

    @Synchronized
    fun removeTrack(playlistId: String, trackId: String) {
        db.delete("playlist_tracks", "playlist_id = ? AND track_id = ?", arrayOf(playlistId, trackId))
    }

    @Synchronized
    fun listTracks(playlistId: String): List<Track> {
        val out = mutableListOf<Track>()
        db.rawQuery(
            "SELECT track_id, source_id, title, artist, album, duration_ms, cover_url FROM playlist_tracks WHERE playlist_id = ? ORDER BY position ASC",
            arrayOf(playlistId),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Track(
                        id = c.getString(0),
                        sourceId = c.getString(1),
                        title = c.getString(2),
                        artist = c.getString(3),
                        album = if (c.isNull(4)) null else c.getString(4),
                        durationMs = c.getLong(5),
                        coverUrl = if (c.isNull(6)) null else c.getString(6),
                    ),
                )
            }
        }
        return out
    }

    @Synchronized
    fun close() {
        runCatching { db.close() }
    }
}
