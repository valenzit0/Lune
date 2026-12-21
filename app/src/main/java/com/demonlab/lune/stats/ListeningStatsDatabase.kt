package com.demonlab.lune.stats

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ListeningEvent(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val startedAtMs: Long,
    val durationMs: Long
)

data class RankedStat(
    val label: String,
    val subtitle: String = "",
    val totalMs: Long,
    val plays: Int
)

data class WrappedSummary(
    val totalMs: Long,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val topSongs: List<RankedStat>,
    val topArtists: List<RankedStat>
)

class ListeningStatsDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "lune_listening_stats.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS listen_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                track_id TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                duration_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_listen_started ON listen_events(started_at_ms)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun insertEvent(event: ListeningEvent) {
        if (event.durationMs < 5_000L) return // ignora skips menores a 5 segundos
        val values = ContentValues().apply {
            put("track_id", event.trackId)
            put("title", event.title)
            put("artist", event.artist.ifBlank { "Desconocido" })
            put("album", event.album)
            put("started_at_ms", event.startedAtMs)
            put("duration_ms", event.durationMs)
        }
        writableDatabase.insert("listen_events", null, values)
    }

    fun getSummary(sinceMs: Long): WrappedSummary {
        val db = readableDatabase
        val args = arrayOf(sinceMs.toString())

        var totalMs = 0L
        var totalPlays = 0
        var uniqueTracks = 0

        db.rawQuery(
            """
            SELECT COALESCE(SUM(duration_ms), 0), COUNT(*), COUNT(DISTINCT track_id)
            FROM listen_events
            WHERE started_at_ms >= ?
            """.trimIndent(),
            args
        ).use { c ->
            if (c.moveToFirst()) {
                totalMs = c.getLong(0)
                totalPlays = c.getInt(1)
                uniqueTracks = c.getInt(2)
            }
        }

        val topSongs = mutableListOf<RankedStat>()
        db.rawQuery(
            """
            SELECT title, artist, SUM(duration_ms) AS total_ms, COUNT(*) AS plays
            FROM listen_events
            WHERE started_at_ms >= ?
            GROUP BY track_id, title, artist
            ORDER BY total_ms DESC
            LIMIT 5
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                topSongs.add(
                    RankedStat(
                        label = c.getString(0),
                        subtitle = c.getString(1),
                        totalMs = c.getLong(2),
                        plays = c.getInt(3)
                    )
                )
            }
        }

        val topArtists = mutableListOf<RankedStat>()
        db.rawQuery(
            """
            SELECT artist, SUM(duration_ms) AS total_ms, COUNT(*) AS plays
            FROM listen_events
            WHERE started_at_ms >= ?
            GROUP BY artist
            ORDER BY total_ms DESC
            LIMIT 5
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                topArtists.add(
                    RankedStat(
                        label = c.getString(0),
                        totalMs = c.getLong(2),
                        plays = c.getInt(3)
                    )
                )
            }
        }

        return WrappedSummary(totalMs, totalPlays, uniqueTracks, topSongs, topArtists)
    }

    fun clearAll() {
        writableDatabase.delete("listen_events", null, null)
    }
}
