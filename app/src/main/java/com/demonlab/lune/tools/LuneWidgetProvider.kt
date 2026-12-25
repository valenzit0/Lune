package com.demonlab.lune.tools

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.LruCache
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.demonlab.lune.R
import com.demonlab.lune.ui.activities.Lune
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

class LuneWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = runCatching { goAsync() }.getOrNull()
        widgetScope.launch {
            try {
                updateWidgetsInternal(
                    context = context.applicationContext,
                    appWidgetIds = appWidgetIds,
                    overrideSong = null,
                    overrideIsPlaying = null,
                    positionMs = null,
                    durationMs = null
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error in onUpdate", e)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_UPDATE) {
            WidgetRenderEngine.clearCaches()
            renderedWidgetState.clear()
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, LuneWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (appWidgetIds != null && appWidgetIds.isNotEmpty()) {
                onUpdate(context, appWidgetManager, appWidgetIds)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        renderedWidgetState.remove(appWidgetId)
        val pendingResult = runCatching { goAsync() }.getOrNull()
        widgetScope.launch {
            try {
                updateWidgetsInternal(
                    context = context.applicationContext,
                    appWidgetIds = intArrayOf(appWidgetId),
                    overrideSong = null,
                    overrideIsPlaying = null,
                    positionMs = null,
                    durationMs = null
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error in onAppWidgetOptionsChanged", e)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { renderedWidgetState.remove(it) }
    }

    data class WidgetDimensions(
        val widthDp: Int,
        val heightDp: Int,
        val isSingleRow: Boolean,
        val isTwoColumns: Boolean,
        val isThreeColumns: Boolean,
        val isExpandedHeight: Boolean
    )

    private data class SyncedLyricLine(val timeMs: Long, val text: String)

    private data class WidgetRenderState(
        val layoutResId: Int,
        val mediaKey: String,
        val configHash: Int,
        val palette: WidgetPalette
    )

    companion object {
        private const val TAG = "LuneWidgetProvider"
        const val ACTION_WIDGET_UPDATE = "com.demonlab.lune.WIDGET_UPDATE"

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val updateMutex = Mutex()
        private val renderedWidgetState = ConcurrentHashMap<Int, WidgetRenderState>()

        private val rawArtworkCache = LruCache<Long, Bitmap>(6)
        private val qualityBadgeCache = LruCache<Long, String>(40)

        @Volatile
        private var activeLyricsSongId: Long = -1L

        @Volatile
        private var parsedLyrics: List<SyncedLyricLine> = emptyList()

        /**
         * Snapshot opcional de próximos temas que puede empujar PlaybackManager para la mini-cola 4x3 / 4x4.
         */
        @Volatile
        private var upcomingQueueSnapshot: List<Song> = emptyList()

        private var wavePhaseCounter = 0f

        fun updateQueueSnapshot(upcoming: List<Song>) {
            upcomingQueueSnapshot = upcoming.take(4)
        }

        fun setActiveSongLyrics(songId: Long, rawLyrics: String?) {
            activeLyricsSongId = songId
            parsedLyrics = parseLrcLyrics(rawLyrics)
        }

        fun clearActiveLyrics() {
            activeLyricsSongId = -1L
            parsedLyrics = emptyList()
        }

        /**
         * Actualización completa (cambio de canción, play/pause, ajustes, salida de audio, toggles).
         */
        fun requestFullUpdate(
            context: Context,
            song: Song? = null,
            isPlaying: Boolean? = null,
            positionMs: Long? = null,
            durationMs: Long? = null,
            invalidateCaches: Boolean = false
        ) {
            val appContext = context.applicationContext
            if (invalidateCaches) {
                WidgetRenderEngine.clearCaches()
                renderedWidgetState.clear()
            }
            widgetScope.launch {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, LuneWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch
                updateWidgetsInternal(
                    context = appContext,
                    appWidgetIds = ids,
                    overrideSong = song,
                    overrideIsPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            }
        }

        /**
         * Actualización liviana cada 1s para barra de progreso y línea sincronizada .lrc.
         * Usa partiallyUpdateAppWidget para no reiniciar ni parpadear el ViewFlipper AGSL.
         */
        fun requestProgressTickUpdate(
            context: Context,
            song: Song?,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            if (song == null) return
            val appContext = context.applicationContext
            val settings = SettingsManager.getInstance(appContext)
            if (settings.widgetProgressStyle == WidgetProgressStyle.NONE && !settings.widgetLiveLyricsEnabled) {
                return
            }

            widgetScope.launch {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, LuneWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch

                val isDark = isNightMode(appContext)
                val config = settings.buildWidgetRenderConfig(isDark)
                val mediaKey = buildMediaKey(song)
                val configHash = config.hashCode()

                val needFullIds = mutableListOf<Int>()
                val partialIds = mutableListOf<Int>()

                for (id in ids) {
                    val state = renderedWidgetState[id]
                    if (state == null || state.mediaKey != mediaKey || state.configHash != configHash) {
                        needFullIds.add(id)
                    } else {
                        partialIds.add(id)
                    }
                }

                if (needFullIds.isNotEmpty()) {
                    updateWidgetsInternal(
                        context = appContext,
                        appWidgetIds = needFullIds.toIntArray(),
                        overrideSong = song,
                        overrideIsPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs
                    )
                }

                if (partialIds.isNotEmpty()) {
                    wavePhaseCounter = (wavePhaseCounter + 0.55f) % (Math.PI.toFloat() * 2f)
                    val safeDuration = durationMs.coerceAtLeast(song.duration.coerceAtLeast(1L))
                    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    val lyricLine = if (config.liveLyricsEnabled) getCurrentLyricLine(song.id, positionMs) else null

                    for (id in partialIds) {
                        val state = renderedWidgetState[id] ?: continue
                        val options = manager.getAppWidgetOptions(id)
                        val dims = getWidgetDimensions(appContext, options)
                        val partialViews = RemoteViews(appContext.packageName, state.layoutResId)

                        if (config.progressStyle != WidgetProgressStyle.NONE && !dims.isSingleRow) {
                            val barW = ((dims.widthDp - 70).coerceIn(120, 320) * appContext.resources.displayMetrics.density).roundToInt()
                            val barH = (14f * appContext.resources.displayMetrics.density).roundToInt()
                            val trackColor = ColorUtils.setAlphaComponent(state.palette.primaryText, 64)
                            val barBmp = WidgetRenderEngine.renderProgressBar(
                                progress = progress,
                                style = config.progressStyle,
                                widthPx = barW,
                                heightPx = barH,
                                activeColor = state.palette.accent,
                                trackColor = trackColor,
                                wavePhase = wavePhaseCounter
                            )
                            if (barBmp != null) {
                                partialViews.setImageViewBitmap(R.id.widget_progress_bar, barBmp)
                            }
                            if (state.layoutResId != R.layout.lune_widget_layout_2x2) {
                                partialViews.setTextViewText(R.id.widget_time_current, formatTime(positionMs))
                                partialViews.setTextViewText(R.id.widget_time_total, formatTime(safeDuration))
                            }
                        }

                        if (state.layoutResId != R.layout.lune_widget_layout_2x2 && !dims.isSingleRow) {
                            if (!lyricLine.isNullOrBlank()) {
                                partialViews.setTextViewText(R.id.widget_lyric_line, lyricLine)
                                partialViews.setViewVisibility(R.id.widget_lyric_line, View.VISIBLE)
                                if (state.layoutResId == R.layout.lune_widget_layout) {
                                    partialViews.setViewVisibility(R.id.widget_up_next_text, View.GONE)
                                }
                            } else {
                                partialViews.setViewVisibility(R.id.widget_lyric_line, View.GONE)
                            }
                        }

                        runCatching {
                            manager.partiallyUpdateAppWidget(id, partialViews)
                        }
                    }
                }
            }
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            appWidgetIds: IntArray,
            overrideSong: Song?,
            overrideIsPlaying: Boolean?,
            positionMs: Long?,
            durationMs: Long?
        ) = updateMutex.withLock {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val playbackManager = PlaybackManager.getInstance(context)
            if (overrideSong == null && playbackManager.currentSong == null && !playbackManager.stateRestored) {
                runCatching { playbackManager.restorePlaybackState() }
            }

            val song = overrideSong ?: playbackManager.currentSong
            val isPlaying = overrideIsPlaying ?: playbackManager.isPlaying
            val settings = SettingsManager.getInstance(context)
            val isDark = isNightMode(context)
            val config = settings.buildWidgetRenderConfig(isDark)

            val rawArt = if (song != null) getCachedOrFetchArtwork(context, song) else null
            val mediaKey = buildMediaKey(song)
            val qualityBadge = if (song != null && (config.topChipMode == WidgetTopChipMode.AUDIO_QUALITY || config.topChipMode == WidgetTopChipMode.BOTH)) {
                resolveAudioQualityBadge(context, song)
            } else {
                null
            }

            val upcomingSongs = if (song != null) resolveUpcomingSongs(context, playbackManager, song) else emptyList()
            val posMs = positionMs ?: 0L
            val durMs = (durationMs ?: song?.duration ?: 0L).coerceAtLeast(1L)
            val lyricLine = if (song != null && config.liveLyricsEnabled) getCurrentLyricLine(song.id, posMs) else null

            for (appWidgetId in appWidgetIds) {
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val dims = getWidgetDimensions(context, options)
                val layoutResId = getWidgetLayoutResId(context, options)
                val views = RemoteViews(context.packageName, layoutResId)

                val density = context.resources.displayMetrics.density
                val targetW = (dims.widthDp * density).roundToInt().coerceIn(180, 440)
                val targetH = (dims.heightDp * density).roundToInt().coerceIn(90, 460)

                val renderedBg = WidgetRenderEngine.renderBackground(
                    context = context,
                    mediaKey = mediaKey,
                    artwork = rawArt,
                    config = config,
                    targetWidthPx = targetW,
                    targetHeightPx = targetH
                )

                val palette = when (renderedBg) {
                    is WidgetRenderedBackground.StaticBitmap -> renderedBg.palette
                    is WidgetRenderedBackground.AnimatedFrames -> renderedBg.palette
                }

                // 1. Fondo y esquinas dinámicas
                applyBackgroundAndCorners(context, views, renderedBg, config, targetW, targetH)

                // 2. Click en raíz abre la app
                val openAppIntent = Intent(context, Lune::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val openAppPendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

                // 3. Modo "Sin reproducción" inteligente vs Reproducción activa
                if (song == null && config.smartIdleMode) {
                    views.setViewVisibility(R.id.widget_active_container, View.GONE)
                    views.setViewVisibility(R.id.widget_idle_container, View.VISIBLE)
                    bindSmartIdleMode(context, views, layoutResId, palette)
                } else {
                    views.setViewVisibility(R.id.widget_idle_container, View.GONE)
                    views.setViewVisibility(R.id.widget_active_container, View.VISIBLE)
                    bindActiveWidget(
                        context = context,
                        views = views,
                        layoutResId = layoutResId,
                        dims = dims,
                        song = song,
                        isPlaying = isPlaying,
                        rawArt = rawArt,
                        mediaKey = mediaKey,
                        config = config,
                        settings = settings,
                        palette = palette,
                        qualityBadge = qualityBadge,
                        upcomingSongs = upcomingSongs,
                        positionMs = posMs,
                        durationMs = durMs,
                        lyricLine = lyricLine
                    )
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
                renderedWidgetState[appWidgetId] = WidgetRenderState(
                    layoutResId = layoutResId,
                    mediaKey = mediaKey,
                    configHash = config.hashCode(),
                    palette = palette
                )
            }
        }

        private fun applyBackgroundAndCorners(
            context: Context,
            views: RemoteViews,
            renderedBg: WidgetRenderedBackground,
            config: WidgetRenderConfig,
            targetW: Int,
            targetH: Int
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setViewOutlinePreferredRadius(
                    R.id.widget_root,
                    config.cornerRadiusDp,
                    TypedValue.COMPLEX_UNIT_DIP
                )
            }

            when (renderedBg) {
                is WidgetRenderedBackground.StaticBitmap -> {
                    views.setImageViewBitmap(R.id.widget_blur_bg, renderedBg.bitmap)
                    views.setViewVisibility(R.id.widget_blur_bg, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_bg_flipper, View.GONE)
                    views.setViewVisibility(R.id.widget_border_overlay, View.GONE)
                }

                is WidgetRenderedBackground.AnimatedFrames -> {
                    views.setViewVisibility(R.id.widget_blur_bg, View.GONE)
                    views.removeAllViews(R.id.widget_bg_flipper)
                    for (frame in renderedBg.frames) {
                        val frameRemote = RemoteViews(context.packageName, R.layout.lune_widget_agsl_frame)
                        frameRemote.setImageViewBitmap(R.id.widget_agsl_frame_image, frame)
                        views.addView(R.id.widget_bg_flipper, frameRemote)
                    }
                    views.setInt(R.id.widget_bg_flipper, "setFlipInterval", renderedBg.frameIntervalMs)
                    views.setViewVisibility(R.id.widget_bg_flipper, View.VISIBLE)

                    if (config.showBorder) {
                        val overlay = WidgetRenderEngine.renderBorderOverlay(
                            context = context,
                            widthPx = targetW,
                            heightPx = targetH,
                            cornerRadiusDp = config.cornerRadiusDp,
                            borderColor = renderedBg.palette.borderColor
                        )
                        views.setImageViewBitmap(R.id.widget_border_overlay, overlay)
                        views.setViewVisibility(R.id.widget_border_overlay, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_border_overlay, View.GONE)
                    }
                }
            }
        }

        private fun bindSmartIdleMode(
            context: Context,
            views: RemoteViews,
            layoutResId: Int,
            palette: WidgetPalette
        ) {
            views.setTextColor(R.id.widget_idle_title, palette.primaryText)
            views.setTextColor(R.id.widget_idle_shuffle, palette.primaryText)
            views.setTextColor(R.id.widget_idle_favorites, palette.primaryText)

            views.setOnClickPendingIntent(
                R.id.widget_idle_shuffle,
                getServicePendingIntent(context, MusicService.ACTION_IDLE_SHUFFLE_ALL)
            )
            views.setOnClickPendingIntent(
                R.id.widget_idle_favorites,
                getServicePendingIntent(context, MusicService.ACTION_IDLE_PLAY_FAVORITES)
            )

            if (layoutResId == R.layout.lune_widget_layout) {
                views.setTextColor(R.id.widget_idle_resume, palette.primaryText)
                views.setOnClickPendingIntent(
                    R.id.widget_idle_resume,
                    getServicePendingIntent(context, MusicService.ACTION_IDLE_RESUME)
                )
            }
        }

        private fun bindActiveWidget(
            context: Context,
            views: RemoteViews,
            layoutResId: Int,
            dims: WidgetDimensions,
            song: Song?,
            isPlaying: Boolean,
            rawArt: Bitmap?,
            mediaKey: String,
            config: WidgetRenderConfig,
            settings: SettingsManager,
            palette: WidgetPalette,
            qualityBadge: String?,
            upcomingSongs: List<Song>,
            positionMs: Long,
            durationMs: Long,
            lyricLine: String?
        ) {
            val density = context.resources.displayMetrics.density
            val isMainLayout = layoutResId == R.layout.lune_widget_layout
            val is2x2 = layoutResId == R.layout.lune_widget_layout_2x2

            // Textos principales y colores de contraste
            views.setTextColor(R.id.widget_title, palette.primaryText)
            views.setTextColor(R.id.widget_artist, palette.secondaryText)
            views.setTextViewText(R.id.widget_title, song?.title ?: context.getString(R.string.no_song_playing))
            views.setTextViewText(R.id.widget_artist, song?.artist ?: "")

            if (dims.isSingleRow) {
                views.setViewVisibility(R.id.widget_title, View.GONE)
                views.setViewVisibility(R.id.widget_artist, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_title, View.VISIBLE)
                views.setViewVisibility(R.id.widget_artist, View.VISIBLE)
            }

            // Carátula física (Cuadrada, Circular, Vinilo, Funda+Vinilo, Estuche CD)
            val coverHeightPx = when {
                dims.isSingleRow -> (54f * density).roundToInt()
                is2x2 -> (76f * density).roundToInt()
                dims.isThreeColumns -> (84f * density).roundToInt()
                else -> (102f * density).roundToInt()
            }
            val styledArt = WidgetRenderEngine.renderArtwork(
                context = context,
                mediaKey = mediaKey,
                artwork = rawArt,
                style = config.artworkStyle,
                accentColor = palette.accent,
                heightPx = coverHeightPx
            )
            if (styledArt != null) {
                views.setImageViewBitmap(R.id.widget_cover, styledArt)
            } else {
                views.setImageViewResource(R.id.widget_cover, R.drawable.ic_lune_placeholder)
            }

            // Chips superiores (solo layout ancho de 4+ columnas)
            if (isMainLayout) {
                val showChipsRow = !dims.isTwoColumns && !dims.isThreeColumns &&
                    !dims.isSingleRow && config.topChipMode != WidgetTopChipMode.NONE
                if (!showChipsRow) {
                    views.setViewVisibility(R.id.widget_top_chips_row, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_top_chips_row, View.VISIBLE)

                    val showOutput = config.topChipMode == WidgetTopChipMode.AUDIO_OUTPUT ||
                        config.topChipMode == WidgetTopChipMode.BOTH
                    val showQuality = (config.topChipMode == WidgetTopChipMode.AUDIO_QUALITY ||
                        config.topChipMode == WidgetTopChipMode.BOTH) && !qualityBadge.isNullOrBlank()

                    if (showOutput) {
                        views.setViewVisibility(R.id.widget_output_pill, View.VISIBLE)
                        views.setImageViewResource(R.id.widget_output_icon, getOutputIconRes(context))
                        views.setTextViewText(R.id.widget_output_text, getOutputName(context))
                        views.setTextColor(R.id.widget_output_text, palette.primaryText)
                        views.setInt(R.id.widget_output_icon, "setColorFilter", palette.primaryText)
                    } else {
                        views.setViewVisibility(R.id.widget_output_pill, View.GONE)
                    }

                    if (showQuality && qualityBadge != null) {
                        views.setViewVisibility(R.id.widget_quality_pill, View.VISIBLE)
                        views.setTextViewText(R.id.widget_quality_text, qualityBadge)
                        views.setTextColor(R.id.widget_quality_text, palette.accent)
                    } else {
                        views.setViewVisibility(R.id.widget_quality_pill, View.GONE)
                    }
                }
            }

            // Letra en vivo (.lrc) y línea "Siguiente:"
            if (!is2x2) {
                views.setTextColor(R.id.widget_lyric_line, palette.accent)
                val showLyric = !dims.isSingleRow && !lyricLine.isNullOrBlank()
                if (showLyric) {
                    views.setTextViewText(R.id.widget_lyric_line, lyricLine)
                    views.setViewVisibility(R.id.widget_lyric_line, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_lyric_line, View.GONE)
                }

                if (isMainLayout) {
                    views.setTextColor(R.id.widget_up_next_text, palette.secondaryText)
                    val firstNext = upcomingSongs.firstOrNull()
                    val showUpNextLine = !dims.isSingleRow && !dims.isExpandedHeight &&
                        !showLyric && config.showUpNextLine && firstNext != null
                    if (showUpNextLine && firstNext != null) {
                        views.setTextViewText(R.id.widget_up_next_text, "Siguiente: ${firstNext.title}")
                        views.setViewVisibility(R.id.widget_up_next_text, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_up_next_text, View.GONE)
                    }
                }
            }

            // Controles principales sincronizados con tema del reproductor o personalizados
            val playStyle = resolvePlayButtonStyle(config, settings)
            val playRes = when (playStyle) {
                2 -> if (isPlaying) R.drawable.ic_widget_pause_circle else R.drawable.ic_widget_play_circle
                3 -> if (isPlaying) R.drawable.ic_widget_pause_squircle else R.drawable.ic_widget_play_squircle
                else -> if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            }

            views.setImageViewResource(R.id.widget_prev, R.drawable.ic_widget_prev)
            views.setImageViewResource(R.id.widget_play_pause, playRes)
            views.setImageViewResource(R.id.widget_next, R.drawable.ic_widget_next)

            views.setInt(R.id.widget_prev, "setColorFilter", palette.primaryText)
            views.setInt(R.id.widget_play_pause, "setColorFilter", if (playStyle == 1) palette.primaryText else palette.accent)
            views.setInt(R.id.widget_next, "setColorFilter", palette.primaryText)

            if (dims.isSingleRow && dims.isTwoColumns) {
                views.setViewVisibility(R.id.widget_prev, View.GONE)
                views.setViewVisibility(R.id.widget_next, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_prev, View.VISIBLE)
                views.setViewVisibility(R.id.widget_next, View.VISIBLE)
            }

            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                getServicePendingIntent(context, if (isPlaying) MusicService.ACTION_PAUSE else MusicService.ACTION_PLAY)
            )
            views.setOnClickPendingIntent(R.id.widget_prev, getServicePendingIntent(context, MusicService.ACTION_PREVIOUS))
            views.setOnClickPendingIntent(R.id.widget_next, getServicePendingIntent(context, MusicService.ACTION_NEXT))

            // Slots rápidos configurables (en 2x3 y 4xN, cuando no es 1x2)
            if (!is2x2) {
                val allowQuickSlots = !dims.isTwoColumns && (!dims.isSingleRow || !dims.isThreeColumns)
                bindQuickSlot(
                    context = context,
                    views = views,
                    viewId = R.id.widget_slot_1,
                    action = if (allowQuickSlots) config.quickSlot1 else WidgetQuickSlotAction.NONE,
                    song = song,
                    settings = settings,
                    palette = palette
                )
                bindQuickSlot(
                    context = context,
                    views = views,
                    viewId = R.id.widget_slot_2,
                    action = if (allowQuickSlots) config.quickSlot2 else WidgetQuickSlotAction.NONE,
                    song = song,
                    settings = settings,
                    palette = palette
                )
            }

            // Barra de progreso (Línea fina / Onda)
            val showProgress = song != null && !dims.isSingleRow && config.progressStyle != WidgetProgressStyle.NONE
            if (showProgress && song != null) {
                views.setViewVisibility(R.id.widget_progress_container, View.VISIBLE)
                val safeDuration = durationMs.coerceAtLeast(song.duration.coerceAtLeast(1L))
                val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                val barW = ((dims.widthDp - 70).coerceIn(120, 320) * density).roundToInt()
                val barH = ((if (is2x2) 10f else 14f) * density).roundToInt()
                val trackColor = ColorUtils.setAlphaComponent(palette.primaryText, 64)
                val barBmp = WidgetRenderEngine.renderProgressBar(
                    progress = progress,
                    style = config.progressStyle,
                    widthPx = barW,
                    heightPx = barH,
                    activeColor = palette.accent,
                    trackColor = trackColor,
                    wavePhase = wavePhaseCounter
                )
                if (barBmp != null) {
                    views.setImageViewBitmap(R.id.widget_progress_bar, barBmp)
                }
                if (!is2x2) {
                    views.setTextViewText(R.id.widget_time_current, formatTime(positionMs))
                    views.setTextViewText(R.id.widget_time_total, formatTime(safeDuration))
                    views.setTextColor(R.id.widget_time_current, palette.secondaryText)
                    views.setTextColor(R.id.widget_time_total, palette.secondaryText)
                }
            } else {
                views.setViewVisibility(R.id.widget_progress_container, View.GONE)
            }

            // Mini-cola expandida (4x3 / 4x4)
            if (isMainLayout) {
                val showQueue = dims.isExpandedHeight && config.showExpandedQueue && upcomingSongs.isNotEmpty()
                if (showQueue) {
                    views.setViewVisibility(R.id.widget_queue_container, View.VISIBLE)
                    views.setTextColor(R.id.widget_queue_header, palette.secondaryText)

                    val rowIds = intArrayOf(R.id.widget_queue_row_1, R.id.widget_queue_row_2, R.id.widget_queue_row_3)
                    val titleIds = intArrayOf(R.id.widget_queue_title_1, R.id.widget_queue_title_2, R.id.widget_queue_title_3)
                    val artistIds = intArrayOf(R.id.widget_queue_artist_1, R.id.widget_queue_artist_2, R.id.widget_queue_artist_3)

                    for (i in 0 until 3) {
                        val item = upcomingSongs.getOrNull(i)
                        if (item != null) {
                            views.setViewVisibility(rowIds[i], View.VISIBLE)
                            views.setTextViewText(titleIds[i], item.title)
                            views.setTextViewText(artistIds[i], item.artist)
                            views.setTextColor(titleIds[i], palette.primaryText)
                            views.setTextColor(artistIds[i], palette.secondaryText)
                            views.setOnClickPendingIntent(rowIds[i], getPlayQueueSongPendingIntent(context, item.id, i))
                        } else {
                            views.setViewVisibility(rowIds[i], View.GONE)
                        }
                    }
                } else {
                    views.setViewVisibility(R.id.widget_queue_container, View.GONE)
                }
            }
        }

        private fun bindQuickSlot(
            context: Context,
            views: RemoteViews,
            viewId: Int,
            action: WidgetQuickSlotAction,
            song: Song?,
            settings: SettingsManager,
            palette: WidgetPalette
        ) {
            if (action == WidgetQuickSlotAction.NONE) {
                views.setViewVisibility(viewId, View.GONE)
                return
            }
            views.setViewVisibility(viewId, View.VISIBLE)

            val inactiveColor = ColorUtils.setAlphaComponent(palette.primaryText, 190)
            when (action) {
                WidgetQuickSlotAction.FAVORITE -> {
                    val isFav = song?.isFavorite == true
                    views.setImageViewResource(viewId, if (isFav) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
                    views.setInt(viewId, "setColorFilter", if (isFav) palette.accent else inactiveColor)
                    views.setOnClickPendingIntent(viewId, getServicePendingIntent(context, MusicService.ACTION_FAVORITE))
                }

                WidgetQuickSlotAction.SHUFFLE -> {
                    val isShuffle = PlaybackManager.getInstance(context).isShuffle
                    views.setImageViewResource(viewId, if (isShuffle) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle)
                    views.setInt(viewId, "setColorFilter", if (isShuffle) palette.accent else inactiveColor)
                    views.setOnClickPendingIntent(viewId, getServicePendingIntent(context, MusicService.ACTION_SHUFFLE))
                }

                WidgetQuickSlotAction.REPEAT -> {
                    val mode = settings.repeatMode
                    val iconRes = if (mode == 1) R.drawable.ic_widget_repeat_one else R.drawable.ic_widget_repeat
                    views.setImageViewResource(viewId, iconRes)
                    views.setInt(viewId, "setColorFilter", if (mode != 0) palette.accent else inactiveColor)
                    views.setOnClickPendingIntent(viewId, getServicePendingIntent(context, MusicService.ACTION_REPEAT))
                }

                WidgetQuickSlotAction.EQUALIZER -> {
                    val eqOn = settings.isEqEnabled
                    views.setImageViewResource(viewId, R.drawable.ic_widget_eq)
                    views.setInt(viewId, "setColorFilter", if (eqOn) palette.accent else inactiveColor)
                    views.setOnClickPendingIntent(viewId, getServicePendingIntent(context, MusicService.ACTION_TOGGLE_EQ))
                }

                WidgetQuickSlotAction.NONE -> Unit
            }
        }

        private fun resolvePlayButtonStyle(config: WidgetRenderConfig, settings: SettingsManager): Int {
            return if (config.controlsThemeMode == WidgetControlsThemeMode.SYNC_WITH_PLAYER) {
                when {
                    settings.isControlsFilled && settings.controlsIconStyle == 2 -> 3
                    settings.isControlsFilled -> 2
                    else -> 1
                }
            } else {
                config.customPlayButtonStyle.coerceIn(1, 3)
            }
        }

        private fun resolveUpcomingSongs(
            context: Context,
            playbackManager: PlaybackManager,
            currentSong: Song
        ): List<Song> {
            val result = ArrayList<Song>(3)
            val seenIds = HashSet<Long>().apply { add(currentSong.id) }

            val snapshot = upcomingQueueSnapshot
            for (s in snapshot) {
                if (seenIds.add(s.id)) {
                    result.add(s)
                    if (result.size >= 3) return result
                }
            }

            playbackManager.getNextSong()?.let { next ->
                if (seenIds.add(next.id)) {
                    result.add(next)
                }
            }

            if (result.size < 3) {
                runCatching {
                    val hidden = SettingsManager.getInstance(context).hiddenFolders
                    val all = MusicProvider(context).getCachedSongs()
                        .filter { !hidden.contains(it.folderName) }
                    val idx = all.indexOfFirst { it.id == currentSong.id }
                    if (idx >= 0) {
                        for (offset in 1..6) {
                            val candidate = all.getOrNull(idx + offset) ?: break
                            if (seenIds.add(candidate.id)) {
                                result.add(candidate)
                                if (result.size >= 3) break
                            }
                        }
                    }
                }
            }
            return result
        }

        private suspend fun getCachedOrFetchArtwork(context: Context, song: Song): Bitmap? {
            rawArtworkCache.get(song.id)?.let { if (!it.isRecycled) return it }
            val fetched = fetchAlbumArt(context, song)
            if (fetched != null) {
                rawArtworkCache.put(song.id, fetched)
            }
            return fetched
        }

        private fun resolveAudioQualityBadge(context: Context, song: Song): String? {
            qualityBadgeCache.get(song.id)?.let { return it }

            val ext = song.format.takeIf { it.isNotBlank() }?.uppercase(Locale.US)
                ?: File(song.path).extension.takeIf { it.isNotBlank() }?.uppercase(Locale.US)
                ?: "AUDIO"

            var bitrateKbps: Int? = null
            var sampleRateKhz: String? = null
            val retriever = MediaMetadataRetriever()
            try {
                if (song.uri.scheme == "file" && song.path.isNotBlank() && File(song.path).exists()) {
                    retriever.setDataSource(song.path)
                } else {
                    retriever.setDataSource(context, song.uri)
                }
                val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                if (br != null && br > 0) {
                    bitrateKbps = (br / 1000).coerceAtLeast(1)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val sr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                    if (sr != null && sr >= 44100) {
                        val khz = sr / 1000f
                        sampleRateKhz = if (khz % 1f == 0f) "${khz.toInt()}kHz" else String.format(Locale.US, "%.1fkHz", khz)
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }

            val badge = when {
                ext in setOf("FLAC", "WAV", "WV", "ALAC", "DSF", "DFF") && sampleRateKhz != null ->
                    "$ext · $sampleRateKhz"
                bitrateKbps != null ->
                    "$ext · ${bitrateKbps}k"
                else -> ext
            }
            qualityBadgeCache.put(song.id, badge)
            return badge
        }

        private fun parseLrcLyrics(raw: String?): List<SyncedLyricLine> {
            if (raw.isNullOrBlank()) return emptyList()
            val regex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
            val out = ArrayList<SyncedLyricLine>()
            raw.lineSequence().forEach { line ->
                val matches = regex.findAll(line).toList()
                if (matches.isEmpty()) return@forEach
                val text = line.replace(regex, "").trim()
                if (text.isEmpty()) return@forEach
                for (m in matches) {
                    val min = m.groupValues[1].toLongOrNull() ?: continue
                    val sec = m.groupValues[2].toLongOrNull() ?: continue
                    val fracRaw = m.groupValues.getOrNull(3).orEmpty()
                    val ms = when (fracRaw.length) {
                        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                        3 -> fracRaw.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    out.add(SyncedLyricLine(min * 60_000L + sec * 1_000L + ms, text))
                }
            }
            out.sortBy { it.timeMs }
            return out
        }

        private fun getCurrentLyricLine(songId: Long, positionMs: Long): String? {
            if (songId != activeLyricsSongId) return null
            val lines = parsedLyrics
            if (lines.isEmpty()) return null
            var lo = 0
            var hi = lines.lastIndex
            var best = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (lines[mid].timeMs <= positionMs + 150L) {
                    best = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            return if (best >= 0) lines[best].text else null
        }

        private fun buildMediaKey(song: Song?): String =
            if (song == null) "idle" else "${song.id}_${song.albumId}_${song.coverUrl.orEmpty()}"

        private fun isNightMode(context: Context): Boolean {
            val settings = SettingsManager.getInstance(context)
            return when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
        }

        private fun formatTime(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%d:%02d", minutes, seconds)
        }

        fun getWidgetDimensions(context: Context?, options: Bundle): WidgetDimensions {
            val colSpan = options.getInt("semAppWidgetColumnSpan", -1)
            val rowSpan = options.getInt("semAppWidgetRowSpan", -1)

            val isPortrait = context?.resources?.configuration?.orientation != Configuration.ORIENTATION_LANDSCAPE
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

            val widthDp = if (isPortrait) {
                if (minW > 0) minW else maxW
            } else {
                if (maxW > 0) maxW else minW
            }.let { if (it > 0) it else 280 }

            val heightDp = if (isPortrait) {
                if (maxH > 0) maxH else minH
            } else {
                if (minH > 0) minH else maxH
            }.let { if (it > 0) it else 120 }

            if (rowSpan > 0 && colSpan > 0) {
                return WidgetDimensions(
                    widthDp = widthDp,
                    heightDp = heightDp,
                    isSingleRow = rowSpan == 1,
                    isTwoColumns = colSpan <= 2,
                    isThreeColumns = colSpan == 3,
                    isExpandedHeight = rowSpan >= 3 || heightDp >= 190
                )
            }

            return WidgetDimensions(
                widthDp = widthDp,
                heightDp = heightDp,
                isSingleRow = heightDp < 95,
                isTwoColumns = widthDp < 170,
                isThreeColumns = widthDp in 170..245,
                isExpandedHeight = heightDp >= 190
            )
        }

        fun getWidgetLayoutResId(context: Context, options: Bundle): Int {
            val dims = getWidgetDimensions(context, options)
            return when {
                !dims.isSingleRow && dims.isTwoColumns -> R.layout.lune_widget_layout_2x2
                !dims.isSingleRow && dims.isThreeColumns -> R.layout.lune_widget_layout_2x3
                else -> R.layout.lune_widget_layout
            }
        }

        fun getServicePendingIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, MusicService::class.java).apply {
                this.action = action
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    action.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    context,
                    action.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        private fun getPlayQueueSongPendingIntent(context: Context, songId: Long, rowIndex: Int): PendingIntent {
            val intent = Intent(context, MusicService::class.java).apply {
                action = MusicService.ACTION_PLAY_QUEUE_SONG
                putExtra(MusicService.EXTRA_SONG_ID, songId)
            }
            val requestCode = 40_000 + rowIndex
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        suspend fun fetchAlbumArt(context: Context, song: Song): Bitmap? {
            val loader = coil.Coil.imageLoader(context)
            val artUri = when {
                song.coverUrl != null -> Uri.parse(song.coverUrl)
                song.albumArtUri != null -> song.albumArtUri
                song.albumId > 0 -> ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    song.albumId
                )
                else -> song.uri
            }
            val request = coil.request.ImageRequest.Builder(context)
                .data(artUri)
                .size(512, 512)
                .allowHardware(false)
                .build()

            val result = loader.execute(request)
            var bitmap = (result as? coil.request.SuccessResult)?.drawable?.let {
                val bmp = Bitmap.createBitmap(
                    it.intrinsicWidth.coerceAtLeast(1),
                    it.intrinsicHeight.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(bmp)
                it.setBounds(0, 0, canvas.width, canvas.height)
                it.draw(canvas)
                bmp
            }

            if (bitmap == null) {
                val retriever = MediaMetadataRetriever()
                try {
                    if (song.uri.scheme == "file" && song.path.isNotBlank() && File(song.path).exists()) {
                        retriever.setDataSource(song.path)
                    } else {
                        retriever.setDataSource(context, song.uri)
                    }
                    val pic = retriever.embeddedPicture
                    if (pic != null) {
                        bitmap = BitmapFactory.decodeByteArray(pic, 0, pic.size)
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { retriever.release() }
                }
            }
            return bitmap
        }

        private fun getOutputIconRes(context: Context): Int {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (device in devices) {
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> return R.drawable.ic_bluetooth
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> return R.drawable.ic_headphones
                    else -> Unit
                }
            }
            return R.drawable.ic_speaker
        }

        private fun getOutputName(context: Context): String {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (device in devices) {
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> return context.getString(R.string.output_bluetooth)
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> return context.getString(R.string.output_headphones)
                    else -> Unit
                }
            }
            return context.getString(R.string.output_speaker)
        }

        // =====================================================================
        // WRAPPERS DE COMPATIBILIDAD LEGACY (para mantener compilación antes de Tanda 3)
        // =====================================================================

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            requestFullUpdate(context)
        }

        fun isColorLight(@ColorInt color: Int): Boolean =
            ColorUtils.calculateLuminance(color) > 0.45

        fun getCircularBitmap(bitmap: Bitmap, maxDim: Int = 450): Bitmap {
            val size = maxDim.coerceIn(72, 280)
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.BitmapShader(scaled, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            if (scaled != bitmap) scaled.recycle()
            return out
        }

        fun getVinylRecordBitmap(bitmap: Bitmap, size: Int = 450): Bitmap =
            getCircularBitmap(bitmap, size.coerceAtMost(280))

        fun getBlurredBitmap(context: Context, bitmap: Bitmap, radius: Int, cornerRadius: Int, darkness: Float = 0.50f): Bitmap {
            val cfg = SettingsManager.getInstance(context).buildWidgetRenderConfig(isNightMode(context))
                .copy(backgroundMode = WidgetBackgroundMode.BLURRED_ARTWORK)
            val rendered = WidgetRenderEngine.renderBackground(context, "legacy_preview", bitmap, cfg, 360, 180)
            return (rendered as WidgetRenderedBackground.StaticBitmap).bitmap
        }
    }
}
