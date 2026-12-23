package com.demonlab.lune.stats

import android.content.Context
import android.os.SystemClock
import com.demonlab.lune.tools.MusicProvider
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.Executors

object ListeningTracker {
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val gson = Gson()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var db: ListeningStatsDatabase? = null

    private var currentTrackId: String? = null
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var currentAlbum: String = ""
    private var sessionStartedWallMs: Long = 0L
    private var playSegmentStartElapsedMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var isPlaying: Boolean = false

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (db == null) {
            synchronized(this) {
                if (db == null) {
                    db = ListeningStatsDatabase(ctx)
                }
            }
        }
    }

    @Synchronized
    fun onTrackPlaying(
        context: Context,
        trackId: String,
        title: String,
        artist: String,
        album: String
    ) {
        init(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        if (currentTrackId != null && currentTrackId != trackId) {
            flushLocked(nowElapsed)
            resetTrackLocked()
        }

        if (currentTrackId == null) {
            currentTrackId = trackId
            currentTitle = title
            currentArtist = artist
            currentAlbum = album
            sessionStartedWallMs = nowWall
            accumulatedMs = 0L
        }

        if (!isPlaying) {
            isPlaying = true
            playSegmentStartElapsedMs = nowElapsed
        }
    }

    @Synchronized
    fun onPaused() {
        if (!isPlaying) return
        val nowElapsed = SystemClock.elapsedRealtime()
        accumulatedMs += (nowElapsed - playSegmentStartElapsedMs).coerceAtLeast(0L)
        isPlaying = false
    }

    @Synchronized
    fun onTrackEndedOrStopped(context: Context? = null) {
        val ctx = context ?: appContext
        if (ctx != null && db == null) {
            init(ctx)
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        flushLocked(nowElapsed)
        resetTrackLocked()
    }

    fun getSummary(
        context: Context,
        sinceMs: Long,
        untilMs: Long = Long.MAX_VALUE
    ): WrappedSummary {
        init(context)
        val cachedSongs = runCatching {
            MusicProvider(context.applicationContext).getCachedSongs()
        }.getOrDefault(emptyList())
        return db?.getSummary(sinceMs, untilMs, cachedSongs)
            ?: WrappedSummary(0L, 0, 0, emptyList(), emptyList())
    }

    fun clearAll(context: Context) {
        init(context)
        synchronized(this) {
            resetTrackLocked()
        }
        db?.clearAll()
    }

    fun exportToJson(context: Context): String {
        init(context)
        val events = db?.getAllEvents() ?: emptyList()
        return gson.toJson(events)
    }

    fun importFromJson(context: Context, json: String): Int {
        init(context)
        val type = object : TypeToken<List<ListeningEvent>>() {}.type
        val events: List<ListeningEvent> = gson.fromJson(json, type) ?: emptyList()
        return db?.importEvents(events) ?: 0
    }

    private fun flushLocked(nowElapsed: Long) {
        if (isPlaying) {
            accumulatedMs += (nowElapsed - playSegmentStartElapsedMs).coerceAtLeast(0L)
            isPlaying = false
        }
        val id = currentTrackId ?: return
        val duration = accumulatedMs
        if (duration < 5_000L) return

        val event = ListeningEvent(
            trackId = id,
            title = currentTitle,
            artist = currentArtist,
            album = currentAlbum,
            startedAtMs = sessionStartedWallMs,
            durationMs = duration
        )
        val targetDb = db ?: return
        ioExecutor.execute { targetDb.insertEvent(event) }
    }

    private fun resetTrackLocked() {
        currentTrackId = null
        currentTitle = ""
        currentArtist = ""
        currentAlbum = ""
        sessionStartedWallMs = 0L
        playSegmentStartElapsedMs = 0L
        accumulatedMs = 0L
        isPlaying = false
    }
}
