package com.softify.core.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.softify.core.model.LyricLine
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Android-native SQLite database matching desktop `SoftifyDatabase` API byte-for-byte.
 */
class SoftifyDatabase(
    dbFile: File = File("/data/data/com.softify.kmp/files/softify.db"),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val db: SQLiteDatabase

    init {
        dbFile.parentFile?.mkdirs()
        db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        db.enableWriteAheadLogging()
        migrate()
    }

    private fun migrate() {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS likes (
                id TEXT PRIMARY KEY,
                source_id TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT,
                duration_ms INTEGER NOT NULL,
                cover_url TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                track_id TEXT NOT NULL,
                source_id TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT,
                duration_ms INTEGER NOT NULL,
                cover_url TEXT,
                played_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS lyrics_cache (
                track_id TEXT PRIMARY KEY,
                lines_json TEXT,
                plain_text TEXT,
                raw_lrc TEXT,
                is_synced INTEGER NOT NULL,
                provider TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS monochrome_servers (
                url TEXT PRIMARY KEY,
                label TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS spotify_artwork_cache (
                cache_key TEXT PRIMARY KEY,
                cover_url TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    fun getSetting(key: String): String? {
        db.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun setSetting(key: String, value: String) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun toggleLike(track: Track): Boolean {
        if (isLiked(track.id)) {
            db.delete("likes", "id = ?", arrayOf(track.id))
            return false
        }
        val cv = ContentValues().apply {
            put("id", track.id)
            put("source_id", track.sourceId)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("duration_ms", track.durationMs)
            put("cover_url", track.coverUrl)
            put("created_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("likes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return true
    }

    fun isLiked(trackId: String): Boolean {
        db.rawQuery("SELECT 1 FROM likes WHERE id = ?", arrayOf(trackId)).use { c ->
            return c.moveToFirst()
        }
    }

    fun listLikes(): List<Track> {
        val out = mutableListOf<Track>()
        db.rawQuery(
            "SELECT id, source_id, title, artist, album, duration_ms, cover_url FROM likes ORDER BY created_at DESC",
            null,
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
                        isLiked = true,
                    ),
                )
            }
        }
        return out
    }

    @Synchronized
    fun recordHistory(track: Track) {
        db.rawQuery("SELECT track_id FROM history ORDER BY id DESC LIMIT 1", null).use { c ->
            if (c.moveToFirst() && c.getString(0) == track.id) return
        }
        val cv = ContentValues().apply {
            put("track_id", track.id)
            put("source_id", track.sourceId)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("duration_ms", track.durationMs)
            put("cover_url", track.coverUrl)
            put("played_at", System.currentTimeMillis())
        }
        db.insert("history", null, cv)
    }

    fun listHistory(limit: Int = 40): List<Track> {
        val out = mutableListOf<Track>()
        db.rawQuery(
            "SELECT track_id, source_id, title, artist, album, duration_ms, cover_url FROM history ORDER BY played_at DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                out.add(
                    Track(
                        id = id,
                        sourceId = c.getString(1),
                        title = c.getString(2),
                        artist = c.getString(3),
                        album = if (c.isNull(4)) null else c.getString(4),
                        durationMs = c.getLong(5),
                        coverUrl = if (c.isNull(6)) null else c.getString(6),
                        isLiked = isLiked(id),
                    ),
                )
            }
        }
        return out
    }

    fun getCachedLyrics(trackId: String): SyncedLyrics? {
        db.rawQuery(
            "SELECT lines_json, plain_text, raw_lrc, is_synced, provider FROM lyrics_cache WHERE track_id = ?",
            arrayOf(trackId),
        ).use { c ->
            if (!c.moveToFirst()) return null
            val linesRaw = if (c.isNull(0)) null else c.getString(0)
            val lines = if (!linesRaw.isNullOrBlank()) {
                runCatching { json.decodeFromString<List<LyricLine>>(linesRaw) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            return SyncedLyrics(
                trackId = trackId,
                lines = lines,
                plainLyrics = if (c.isNull(1)) null else c.getString(1),
                rawLrc = if (c.isNull(2)) null else c.getString(2),
                isSynced = c.getInt(3) == 1 && lines.isNotEmpty(),
                providerName = c.getString(4) ?: "cache",
            )
        }
    }

    fun saveLyrics(lyrics: SyncedLyrics) {
        val cv = ContentValues().apply {
            put("track_id", lyrics.trackId)
            put("lines_json", json.encodeToString(lyrics.lines))
            put("plain_text", lyrics.plainLyrics)
            put("raw_lrc", lyrics.rawLrc)
            put("is_synced", if (lyrics.isSynced) 1 else 0)
            put("provider", lyrics.providerName)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("lyrics_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun listMonochromeServers(): List<String> {
        val out = mutableListOf<String>()
        db.rawQuery("SELECT url FROM monochrome_servers ORDER BY url", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    @Synchronized
    fun addMonochromeServer(url: String, label: String = url) {
        val cv = ContentValues().apply {
            put("url", url.trim().trimEnd('/'))
            put("label", label.trim())
        }
        db.insertWithOnConflict("monochrome_servers", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun removeMonochromeServer(url: String) {
        db.delete("monochrome_servers", "url = ?", arrayOf(url.trim().trimEnd('/')))
    }

    @Synchronized
    fun getSpotifyArtwork(cacheKey: String): String? {
        db.rawQuery("SELECT cover_url FROM spotify_artwork_cache WHERE cache_key = ?", arrayOf(cacheKey)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    @Synchronized
    fun saveSpotifyArtwork(cacheKey: String, coverUrl: String) {
        val clean = coverUrl.trim()
        if (clean.isEmpty()) return
        val cv = ContentValues().apply {
            put("cache_key", cacheKey)
            put("cover_url", clean)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("spotify_artwork_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun close() {
        runCatching { db.close() }
    }
}
