package com.demonlab.lune.stats

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.demonlab.lune.tools.Song
import java.util.Calendar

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
    val plays: Int,
    val coverModel: Any? = null
)

data class WrappedSummary(
    val totalMs: Long,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val topSongs: List<RankedStat>,
    val topArtists: List<RankedStat>,
    val topAlbums: List<RankedStat> = emptyList(),
    val topGenres: List<RankedStat> = emptyList(),
    val hourlyMs: List<Long> = List(24) { 0L },
    val generatedAtMs: Long = System.currentTimeMillis()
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

    fun getAllEvents(): List<ListeningEvent> {
        val list = mutableListOf<ListeningEvent>()
        readableDatabase.rawQuery(
            """
            SELECT track_id, title, artist, album, started_at_ms, duration_ms
            FROM listen_events
            ORDER BY started_at_ms ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ListeningEvent(
                        trackId = c.getString(0) ?: "",
                        title = c.getString(1) ?: "",
                        artist = c.getString(2) ?: "Desconocido",
                        album = c.getString(3) ?: "",
                        startedAtMs = c.getLong(4),
                        durationMs = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun importEvents(events: List<ListeningEvent>): Int {
        if (events.isEmpty()) return 0
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            for (event in events) {
                if (event.durationMs < 5_000L) continue
                val exists = db.rawQuery(
                    """
                    SELECT 1 FROM listen_events
                    WHERE track_id = ? AND started_at_ms = ? AND duration_ms = ?
                    LIMIT 1
                    """.trimIndent(),
                    arrayOf(event.trackId, event.startedAtMs.toString(), event.durationMs.toString())
                ).use { it.moveToFirst() }

                if (!exists) {
                    val values = ContentValues().apply {
                        put("track_id", event.trackId)
                        put("title", event.title)
                        put("artist", event.artist.ifBlank { "Desconocido" })
                        put("album", event.album)
                        put("started_at_ms", event.startedAtMs)
                        put("duration_ms", event.durationMs)
                    }
                    if (db.insert("listen_events", null, values) != -1L) {
                        inserted++
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    fun getSummary(
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE,
        cachedSongs: List<Song> = emptyList()
    ): WrappedSummary {
        val db = readableDatabase
        val args = arrayOf(sinceMs.toString(), untilMs.toString())

        val songsById = cachedSongs.associateBy { it.id.toString() }
        val songsByTitleArtist = cachedSongs.associateBy {
            "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }
        val artistCoverMap = mutableMapOf<String, Any>()
        val albumCoverMap = mutableMapOf<String, Any>()

        for (s in cachedSongs) {
            val cover: Any? = s.coverUrl?.takeIf { it.isNotBlank() } ?: s.albumArtUri
            if (cover != null) {
                val artKey = s.artist.trim().lowercase()
                if (artKey.isNotBlank() && !artistCoverMap.containsKey(artKey)) {
                    artistCoverMap[artKey] = cover
                }
                val albKey = s.album.trim().lowercase()
                if (albKey.isNotBlank() && !albumCoverMap.containsKey(albKey)) {
                    albumCoverMap[albKey] = cover
                }
            }
        }

        fun findSong(trackId: String, title: String, artist: String): Song? {
            val cleanId = trackId.removePrefix("SONG_")
            return songsById[trackId]
                ?: songsById[cleanId]
                ?: songsByTitleArtist["${title.trim().lowercase()}|${artist.trim().lowercase()}"]
        }

        var totalMs = 0L
        var totalPlays = 0
        var uniqueTracks = 0

        db.rawQuery(
            """
            SELECT COALESCE(SUM(duration_ms), 0), COUNT(*), COUNT(DISTINCT track_id)
            FROM listen_events
            WHERE started_at_ms >= ? AND started_at_ms <= ?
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
            SELECT track_id, title, artist, SUM(duration_ms) AS total_ms, COUNT(*) AS plays
            FROM listen_events
            WHERE started_at_ms >= ? AND started_at_ms <= ?
            GROUP BY track_id, title, artist
            ORDER BY plays DESC, total_ms DESC
            LIMIT 5
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                val trackId = c.getString(0) ?: ""
                val title = c.getString(1) ?: "Sin título"
                val artist = c.getString(2) ?: "Desconocido"
                val matched = findSong(trackId, title, artist)
                val cover: Any? = matched?.coverUrl?.takeIf { it.isNotBlank() }
                    ?: matched?.albumArtUri
                    ?: artistCoverMap[artist.trim().lowercase()]
                topSongs.add(
                    RankedStat(
                        label = title,
                        subtitle = artist,
                        totalMs = c.getLong(3),
                        plays = c.getInt(4),
                        coverModel = cover
                    )
                )
            }
        }

        val topArtists = mutableListOf<RankedStat>()
        db.rawQuery(
            """
            SELECT artist, SUM(duration_ms) AS total_ms, COUNT(*) AS plays
            FROM listen_events
            WHERE started_at_ms >= ? AND started_at_ms <= ?
            GROUP BY artist
            ORDER BY plays DESC, total_ms DESC
            LIMIT 5
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                val artist = c.getString(0) ?: "Desconocido"
                topArtists.add(
                    RankedStat(
                        label = artist,
                        totalMs = c.getLong(1),
                        plays = c.getInt(2),
                        coverModel = artistCoverMap[artist.trim().lowercase()]
                    )
                )
            }
        }

        val topAlbums = mutableListOf<RankedStat>()
        db.rawQuery(
            """
            SELECT album, artist, SUM(duration_ms) AS total_ms, COUNT(*) AS plays
            FROM listen_events
            WHERE started_at_ms >= ? AND started_at_ms <= ?
              AND TRIM(album) != ''
              AND LOWER(TRIM(album)) != '<unknown>'
              AND LOWER(TRIM(album)) != 'unknown'
            GROUP BY album, artist
            ORDER BY plays DESC, total_ms DESC
            LIMIT 5
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                val album = c.getString(0) ?: ""
                val artist = c.getString(1) ?: ""
                topAlbums.add(
                    RankedStat(
                        label = album,
                        subtitle = artist,
                        totalMs = c.getLong(2),
                        plays = c.getInt(3),
                        coverModel = albumCoverMap[album.trim().lowercase()]
                            ?: artistCoverMap[artist.trim().lowercase()]
                    )
                )
            }
        }

        val hourlyBuckets = LongArray(24)
        val genreMsMap = mutableMapOf<String, Long>()
        val genrePlaysMap = mutableMapOf<String, Int>()
        val calendar = Calendar.getInstance()

        db.rawQuery(
            """
            SELECT track_id, title, artist, started_at_ms, duration_ms
            FROM listen_events
            WHERE started_at_ms >= ? AND started_at_ms <= ?
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                val trackId = c.getString(0) ?: ""
                val title = c.getString(1) ?: ""
                val artist = c.getString(2) ?: ""
                val startedAt = c.getLong(3)
                val dur = c.getLong(4)

                calendar.timeInMillis = startedAt
                val hour = calendar.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                hourlyBuckets[hour] += dur

                val matched = findSong(trackId, title, artist)
                val rawGenre = matched?.genre?.trim()
                if (!rawGenre.isNullOrBlank() &&
                    !rawGenre.equals("<unknown>", ignoreCase = true) &&
                    !rawGenre.equals("unknown", ignoreCase = true)
                ) {
                    genreMsMap[rawGenre] = (genreMsMap[rawGenre] ?: 0L) + dur
                    genrePlaysMap[rawGenre] = (genrePlaysMap[rawGenre] ?: 0) + 1
                }
            }
        }

        val topGenres = genrePlaysMap.entries
            .sortedWith(
                Comparator { a, b ->
                    val byPlays = b.value.compareTo(a.value)
                    if (byPlays != 0) byPlays
                    else (genreMsMap[b.key] ?: 0L).compareTo(genreMsMap[a.key] ?: 0L)
                }
            )
            .take(5)
            .map { (genre, plays) ->
                RankedStat(
                    label = genre,
                    totalMs = genreMsMap[genre] ?: 0L,
                    plays = plays
                )
            }

        return WrappedSummary(
            totalMs = totalMs,
            totalPlays = totalPlays,
            uniqueTracks = uniqueTracks,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topGenres = topGenres,
            hourlyMs = hourlyBuckets.toList(),
            generatedAtMs = System.currentTimeMillis()
        )
    }

    fun clearAll() {
        writableDatabase.delete("listen_events", null, null)
    }
}
