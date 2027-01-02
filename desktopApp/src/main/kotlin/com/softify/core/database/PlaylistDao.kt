package com.softify.core.database

import com.softify.core.model.Playlist
import com.softify.core.model.Track
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.UUID

/**
 * Isolated Playlists DAO sharing the fresh KMP SQLite file.
 */
class PlaylistDao(
    dbFile: File = File(System.getProperty("user.home"), ".softify-kmp/softify.db"),
) {
    private val conn: Connection

    init {
        dbFile.parentFile?.mkdirs()
        conn = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        try {
            conn.createStatement().use { st ->
                st.execute("PRAGMA busy_timeout=5000;")
                st.execute("PRAGMA journal_mode=WAL;")
                st.execute("PRAGMA foreign_keys=ON;")
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS playlists (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        cover_url TEXT,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute(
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
        } catch (t: Throwable) {
            runCatching { conn.close() }
            throw t
        }
    }

    @Synchronized
    fun createPlaylist(name: String): Playlist {
        val clean = name.trim().ifEmpty { "New Playlist" }
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        conn.prepareStatement("INSERT INTO playlists(id, name, created_at) VALUES(?, ?, ?)").use { ps ->
            ps.setString(1, id)
            ps.setString(2, clean)
            ps.setLong(3, System.currentTimeMillis())
            ps.executeUpdate()
        }
        return Playlist(id = id, name = clean)
    }

    /** Fast transactional batch import for 100-10,000+ track Spotify playlists. */
    @Synchronized
    fun importPlaylist(name: String, coverUrl: String?, tracks: List<Track>): Playlist {
        val clean = name.trim().ifEmpty { "Imported Playlist" }
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val resolvedCover = coverUrl ?: tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
        val prevAuto = conn.autoCommit
        conn.autoCommit = false
        try {
            conn.prepareStatement("INSERT INTO playlists(id, name, cover_url, created_at) VALUES(?, ?, ?, ?)").use { ps ->
                ps.setString(1, id)
                ps.setString(2, clean)
                ps.setString(3, resolvedCover)
                ps.setLong(4, System.currentTimeMillis())
                ps.executeUpdate()
            }
            conn.prepareStatement(
                """
                INSERT OR IGNORE INTO playlist_tracks
                (playlist_id, track_id, source_id, title, artist, album, duration_ms, cover_url, position)
                VALUES(?,?,?,?,?,?,?,?,?)
                """.trimIndent(),
            ).use { ps ->
                tracks.forEachIndexed { idx, track ->
                    ps.setString(1, id)
                    ps.setString(2, track.id)
                    ps.setString(3, track.sourceId)
                    ps.setString(4, track.title)
                    ps.setString(5, track.artist)
                    ps.setString(6, track.album)
                    ps.setLong(7, track.durationMs)
                    ps.setString(8, track.coverUrl)
                    ps.setInt(9, idx)
                    ps.addBatch()
                }
                ps.executeBatch()
            }
            conn.commit()
        } catch (t: Throwable) {
            runCatching { conn.rollback() }
            throw t
        } finally {
            conn.autoCommit = prevAuto
        }
        return Playlist(id = id, name = clean, coverUrl = resolvedCover, trackIds = tracks.map { it.id })
    }

    @Synchronized
    fun renamePlaylist(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        conn.prepareStatement("UPDATE playlists SET name = ? WHERE id = ?").use { ps ->
            ps.setString(1, clean)
            ps.setString(2, id)
            ps.executeUpdate()
        }
    }

    @Synchronized
    fun deletePlaylist(id: String) {
        conn.prepareStatement("DELETE FROM playlists WHERE id = ?").use { ps ->
            ps.setString(1, id)
            ps.executeUpdate()
        }
    }

    @Synchronized
    fun listPlaylists(): List<Playlist> {
        val out = mutableListOf<Playlist>()
        conn.createStatement().use { st ->
            st.executeQuery("SELECT id, name, cover_url FROM playlists ORDER BY created_at DESC").use { rs ->
                while (rs.next()) {
                    val id = rs.getString(1)
                    out.add(
                        Playlist(
                            id = id,
                            name = rs.getString(2),
                            coverUrl = rs.getString(3),
                            trackIds = listTracks(id).map { it.id },
                        ),
                    )
                }
            }
        }
        return out
    }

    @Synchronized
    fun addTrack(playlistId: String, track: Track) {
        val nextPos = conn.prepareStatement(
            "SELECT COALESCE(MAX(position) + 1, 0) FROM playlist_tracks WHERE playlist_id = ?",
        ).use { ps ->
            ps.setString(1, playlistId)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
        }
        conn.prepareStatement(
            """
            INSERT OR IGNORE INTO playlist_tracks
            (playlist_id, track_id, source_id, title, artist, album, duration_ms, cover_url, position)
            VALUES(?,?,?,?,?,?,?,?,?)
            """.trimIndent(),
        ).use { ps ->
            ps.setString(1, playlistId)
            ps.setString(2, track.id)
            ps.setString(3, track.sourceId)
            ps.setString(4, track.title)
            ps.setString(5, track.artist)
            ps.setString(6, track.album)
            ps.setLong(7, track.durationMs)
            ps.setString(8, track.coverUrl)
            ps.setInt(9, nextPos)
            ps.executeUpdate()
        }
        if (!track.coverUrl.isNullOrBlank()) {
            conn.prepareStatement("UPDATE playlists SET cover_url = COALESCE(cover_url, ?) WHERE id = ?").use { ps ->
                ps.setString(1, track.coverUrl)
                ps.setString(2, playlistId)
                ps.executeUpdate()
            }
        }
    }

    @Synchronized
    fun removeTrack(playlistId: String, trackId: String) {
        conn.prepareStatement("DELETE FROM playlist_tracks WHERE playlist_id = ? AND track_id = ?").use { ps ->
            ps.setString(1, playlistId)
            ps.setString(2, trackId)
            ps.executeUpdate()
        }
    }

    @Synchronized
    fun listTracks(playlistId: String): List<Track> {
        val out = mutableListOf<Track>()
        conn.prepareStatement(
            "SELECT track_id, source_id, title, artist, album, duration_ms, cover_url FROM playlist_tracks WHERE playlist_id = ? ORDER BY position ASC",
        ).use { ps ->
            ps.setString(1, playlistId)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    out.add(
                        Track(
                            id = rs.getString(1),
                            sourceId = rs.getString(2),
                            title = rs.getString(3),
                            artist = rs.getString(4),
                            album = rs.getString(5),
                            durationMs = rs.getLong(6),
                            coverUrl = rs.getString(7),
                        ),
                    )
                }
            }
        }
        return out
    }

    @Synchronized
    fun close() {
        runCatching { conn.close() }
    }
}
