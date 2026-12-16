package com.krishna.ksflix.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.krishna.ksflix.data.model.DownloadEntry
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.model.WatchHistoryEntry
import com.krishna.ksflix.data.model.WatchlistEntry

class LocalDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "ksflix.db"
        private const val DB_VERSION = 1

        private const val TBL_HISTORY = "watch_history"
        private const val TBL_WATCHLIST = "watchlist"
        private const val TBL_DOWNLOADS = "downloads"
        private const val TBL_SEARCHES = "recent_searches"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_HISTORY (
                subject_id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                poster TEXT NOT NULL,
                subject_type INTEGER NOT NULL DEFAULT 1,
                season INTEGER NOT NULL DEFAULT 1,
                episode INTEGER NOT NULL DEFAULT 1,
                position_ms INTEGER NOT NULL DEFAULT 0,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_WATCHLIST (
                subject_id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                poster TEXT NOT NULL,
                score TEXT NOT NULL DEFAULT 'N/A',
                release_year TEXT NOT NULL DEFAULT 'N/A',
                subject_type INTEGER NOT NULL DEFAULT 1,
                added_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_DOWNLOADS (
                id TEXT PRIMARY KEY,
                subject_id TEXT NOT NULL,
                title TEXT NOT NULL,
                poster TEXT NOT NULL,
                season INTEGER NOT NULL DEFAULT 1,
                episode INTEGER NOT NULL DEFAULT 1,
                quality TEXT NOT NULL DEFAULT '720p',
                file_path TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'QUEUED',
                progress INTEGER NOT NULL DEFAULT 0,
                total_bytes INTEGER NOT NULL DEFAULT 0,
                downloaded_bytes INTEGER NOT NULL DEFAULT 0,
                stream_url TEXT NOT NULL,
                cookie TEXT NOT NULL DEFAULT '',
                referer TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_SEARCHES (
                query TEXT PRIMARY KEY,
                searched_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    // --- WATCH HISTORY ---

    @Synchronized
    fun upsertHistory(entry: WatchHistoryEntry) {
        val cv = ContentValues().apply {
            put("subject_id", entry.subjectId)
            put("title", entry.title)
            put("poster", entry.poster)
            put("subject_type", entry.subjectType)
            put("season", entry.season)
            put("episode", entry.episode)
            put("position_ms", entry.positionMs)
            put("duration_ms", entry.durationMs)
            put("updated_at", entry.updatedAt)
        }
        writableDatabase.insertWithOnConflict(TBL_HISTORY, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun getWatchHistory(limit: Int = 30): List<WatchHistoryEntry> {
        val result = mutableListOf<WatchHistoryEntry>()
        readableDatabase.query(
            TBL_HISTORY, null, null, null, null, null, "updated_at DESC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    WatchHistoryEntry(
                        subjectId = c.getString(c.getColumnIndexOrThrow("subject_id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        poster = c.getString(c.getColumnIndexOrThrow("poster")),
                        subjectType = c.getInt(c.getColumnIndexOrThrow("subject_type")),
                        season = c.getInt(c.getColumnIndexOrThrow("season")),
                        episode = c.getInt(c.getColumnIndexOrThrow("episode")),
                        positionMs = c.getLong(c.getColumnIndexOrThrow("position_ms")),
                        durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                    )
                )
            }
        }
        return result
    }

    @Synchronized
    fun getHistoryItem(subjectId: String): WatchHistoryEntry? {
        readableDatabase.query(
            TBL_HISTORY, null, "subject_id = ?", arrayOf(subjectId), null, null, null, "1"
        ).use { c ->
            if (c.moveToFirst()) {
                return WatchHistoryEntry(
                    subjectId = c.getString(c.getColumnIndexOrThrow("subject_id")),
                    title = c.getString(c.getColumnIndexOrThrow("title")),
                    poster = c.getString(c.getColumnIndexOrThrow("poster")),
                    subjectType = c.getInt(c.getColumnIndexOrThrow("subject_type")),
                    season = c.getInt(c.getColumnIndexOrThrow("season")),
                    episode = c.getInt(c.getColumnIndexOrThrow("episode")),
                    positionMs = c.getLong(c.getColumnIndexOrThrow("position_ms")),
                    durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms")),
                    updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                )
            }
        }
        return null
    }

    @Synchronized
    fun deleteHistoryItem(subjectId: String) {
        writableDatabase.delete(TBL_HISTORY, "subject_id = ?", arrayOf(subjectId))
    }

    @Synchronized
    fun clearHistory() {
        writableDatabase.delete(TBL_HISTORY, null, null)
    }

    // --- WATCHLIST ---

    @Synchronized
    fun isInWatchlist(subjectId: String): Boolean {
        readableDatabase.query(
            TBL_WATCHLIST, arrayOf("subject_id"), "subject_id = ?", arrayOf(subjectId), null, null, null, "1"
        ).use { c ->
            return c.moveToFirst()
        }
    }

    @Synchronized
    fun toggleWatchlist(item: MediaItem): Boolean {
        return if (isInWatchlist(item.subjectId)) {
            writableDatabase.delete(TBL_WATCHLIST, "subject_id = ?", arrayOf(item.subjectId))
            false
        } else {
            val cv = ContentValues().apply {
                put("subject_id", item.subjectId)
                put("title", item.title)
                put("poster", item.poster)
                put("score", item.score)
                put("release_year", item.releaseYear)
                put("subject_type", item.subjectType)
                put("added_at", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict(TBL_WATCHLIST, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            true
        }
    }

    @Synchronized
    fun getWatchlist(): List<WatchlistEntry> {
        val result = mutableListOf<WatchlistEntry>()
        readableDatabase.query(TBL_WATCHLIST, null, null, null, null, null, "added_at DESC").use { c ->
            while (c.moveToNext()) {
                result.add(
                    WatchlistEntry(
                        subjectId = c.getString(c.getColumnIndexOrThrow("subject_id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        poster = c.getString(c.getColumnIndexOrThrow("poster")),
                        score = c.getString(c.getColumnIndexOrThrow("score")),
                        releaseYear = c.getString(c.getColumnIndexOrThrow("release_year")),
                        subjectType = c.getInt(c.getColumnIndexOrThrow("subject_type")),
                        addedAt = c.getLong(c.getColumnIndexOrThrow("added_at"))
                    )
                )
            }
        }
        return result
    }

    // --- DOWNLOADS ---

    @Synchronized
    fun upsertDownload(entry: DownloadEntry) {
        val cv = ContentValues().apply {
            put("id", entry.id)
            put("subject_id", entry.subjectId)
            put("title", entry.title)
            put("poster", entry.poster)
            put("season", entry.season)
            put("episode", entry.episode)
            put("quality", entry.quality)
            put("file_path", entry.filePath)
            put("status", entry.status)
            put("progress", entry.progress)
            put("total_bytes", entry.totalBytes)
            put("downloaded_bytes", entry.downloadedBytes)
            put("stream_url", entry.streamUrl)
            put("cookie", entry.cookie)
            put("referer", entry.referer)
            put("created_at", entry.createdAt)
        }
        writableDatabase.insertWithOnConflict(TBL_DOWNLOADS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun updateDownloadProgress(id: String, status: String, progress: Int, downloadedBytes: Long, totalBytes: Long) {
        val cv = ContentValues().apply {
            put("status", status)
            put("progress", progress)
            put("downloaded_bytes", downloadedBytes)
            put("total_bytes", totalBytes)
        }
        writableDatabase.update(TBL_DOWNLOADS, cv, "id = ?", arrayOf(id))
    }

    @Synchronized
    fun getDownloads(): List<DownloadEntry> {
        val result = mutableListOf<DownloadEntry>()
        readableDatabase.query(TBL_DOWNLOADS, null, null, null, null, null, "created_at DESC").use { c ->
            while (c.moveToNext()) {
                result.add(
                    DownloadEntry(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        subjectId = c.getString(c.getColumnIndexOrThrow("subject_id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        poster = c.getString(c.getColumnIndexOrThrow("poster")),
                        season = c.getInt(c.getColumnIndexOrThrow("season")),
                        episode = c.getInt(c.getColumnIndexOrThrow("episode")),
                        quality = c.getString(c.getColumnIndexOrThrow("quality")),
                        filePath = c.getString(c.getColumnIndexOrThrow("file_path")),
                        status = c.getString(c.getColumnIndexOrThrow("status")),
                        progress = c.getInt(c.getColumnIndexOrThrow("progress")),
                        totalBytes = c.getLong(c.getColumnIndexOrThrow("total_bytes")),
                        downloadedBytes = c.getLong(c.getColumnIndexOrThrow("downloaded_bytes")),
                        streamUrl = c.getString(c.getColumnIndexOrThrow("stream_url")),
                        cookie = c.getString(c.getColumnIndexOrThrow("cookie")),
                        referer = c.getString(c.getColumnIndexOrThrow("referer")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return result
    }

    @Synchronized
    fun deleteDownload(id: String) {
        writableDatabase.delete(TBL_DOWNLOADS, "id = ?", arrayOf(id))
    }

    // --- RECENT SEARCHES ---

    @Synchronized
    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val cv = ContentValues().apply {
            put("query", clean)
            put("searched_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(TBL_SEARCHES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun getRecentSearches(limit: Int = 10): List<String> {
        val result = mutableListOf<String>()
        readableDatabase.query(
            TBL_SEARCHES, arrayOf("query"), null, null, null, null, "searched_at DESC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) result.add(c.getString(0))
        }
        return result
    }

    @Synchronized
    fun clearRecentSearches() {
        writableDatabase.delete(TBL_SEARCHES, null, null)
    }
}
