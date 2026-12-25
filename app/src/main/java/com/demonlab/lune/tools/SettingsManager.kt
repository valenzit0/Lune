package com.demonlab.lune.tools

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import com.demonlab.lune.ui.player.PlayerBlockType
import com.demonlab.lune.ui.player.PlayerLayoutConfig
import com.demonlab.lune.ui.player.QuickActionSlot
import com.demonlab.lune.ui.screens.HomeLayoutConfig
import com.demonlab.lune.ui.screens.HomeSectionLayoutMode
import com.demonlab.lune.ui.screens.HomeSectionType
import com.demonlab.lune.ui.screens.PinnedShortcut
import com.demonlab.lune.ui.theme.quicksand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class SettingsManager(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("lune_settings", Context.MODE_PRIVATE)

    private val _customTitleFlow = MutableStateFlow(prefs.getString("custom_title", "") ?: "")
    val customTitleFlow: StateFlow<String> = _customTitleFlow.asStateFlow()

    // --- Live Slot Editor (Plan 1C) ---
    private val _playerLayoutConfig = MutableStateFlow(loadPlayerLayoutConfig())
    val playerLayoutConfig: StateFlow<PlayerLayoutConfig> = _playerLayoutConfig.asStateFlow()

    private val _playerLayoutConfigState = mutableStateOf(_playerLayoutConfig.value)
    val playerLayoutConfigState: PlayerLayoutConfig
        get() = _playerLayoutConfigState.value

    private fun loadPlayerLayoutConfig(): PlayerLayoutConfig {
        val raw = prefs.getString(KEY_PLAYER_LAYOUT_CONFIG, null)
        if (!raw.isNullOrBlank()) {
            return PlayerLayoutConfig.fromJson(raw)
        }
        val showBadges = prefs.getBoolean("is_bitrate_on_player", true)
        return PlayerLayoutConfig(
            blocks = PlayerLayoutConfig.defaultBlocks().map { item ->
                if (item.type == PlayerBlockType.AUDIO_BADGES) {
                    item.copy(isVisible = showBadges)
                } else {
                    item
                }
            }
        )
    }

    fun savePlayerLayoutConfig(config: PlayerLayoutConfig) {
        prefs.edit().putString(KEY_PLAYER_LAYOUT_CONFIG, config.toJson()).apply()
        _playerLayoutConfig.value = config
        _playerLayoutConfigState.value = config
    }

    fun updatePlayerLayoutConfig(config: PlayerLayoutConfig) {
        savePlayerLayoutConfig(config)
    }

    fun movePlayerBlock(fromIndex: Int, toIndex: Int) {
        savePlayerLayoutConfig(_playerLayoutConfig.value.moveBlock(fromIndex, toIndex))
    }

    fun togglePlayerBlockVisibility(type: PlayerBlockType) {
        savePlayerLayoutConfig(_playerLayoutConfig.value.toggleBlockVisibility(type))
    }

    fun updateQuickActionSlot(slotIndex: Int, newAction: QuickActionSlot) {
        savePlayerLayoutConfig(_playerLayoutConfig.value.updateQuickActionSlot(slotIndex, newAction))
    }

    fun resetPlayerLayoutConfig() {
        savePlayerLayoutConfig(PlayerLayoutConfig())
    }

    fun reloadPlayerLayoutConfig() {
        val loaded = loadPlayerLayoutConfig()
        _playerLayoutConfig.value = loaded
        _playerLayoutConfigState.value = loaded
    }

    var isFirstRun: Boolean
        get() = prefs.getBoolean("is_first_run", true)
        set(value) = prefs.edit().putBoolean("is_first_run", value).apply()

    var lastKnownVersionCode: Int
        get() = prefs.getInt("last_known_version_code", 0)
        set(value) = prefs.edit().putInt("last_known_version_code", value).apply()

    var lastKnownVersionName: String
        get() = prefs.getString("last_known_version_name", "") ?: ""
        set(value) = prefs.edit().putString("last_known_version_name", value).apply()

    var optionsOrder: String
        get() = prefs.getString("options_order", "like,shuffle,repeat,crossfade,automix,timer,eq")
            ?: "like,shuffle,repeat,crossfade,automix,timer,eq"
        set(value) = prefs.edit().putString("options_order", value).apply()

    private val _hiddenFolders = mutableStateOf(prefs.getStringSet("hidden_folders", emptySet()) ?: emptySet())
    var hiddenFolders: Set<String>
        get() = _hiddenFolders.value
        set(value) {
            _hiddenFolders.value = value
            prefs.edit().putStringSet("hidden_folders", value).apply()
        }

    private val _hiddenSongIds = mutableStateOf(prefs.getStringSet("hidden_song_ids", emptySet()) ?: emptySet())
    var hiddenSongIds: Set<String>
        get() = _hiddenSongIds.value
        set(value) {
            _hiddenSongIds.value = value
            prefs.edit().putStringSet("hidden_song_ids", value).apply()
        }

    private val _hiddenSongPaths = mutableStateOf(prefs.getStringSet("hidden_song_paths", emptySet()) ?: emptySet())
    var hiddenSongPaths: Set<String>
        get() = _hiddenSongPaths.value
        set(value) {
            _hiddenSongPaths.value = value
            prefs.edit().putStringSet("hidden_song_paths", value).apply()
        }

    fun hideSong(song: Song) {
        val ids = hiddenSongIds.toMutableSet()
        ids.add(song.id.toString())
        hiddenSongIds = ids

        if (song.path.isNotBlank()) {
            val paths = hiddenSongPaths.toMutableSet()
            paths.add(song.path)
            hiddenSongPaths = paths
        }
    }

    fun unhideSong(song: Song) {
        val ids = hiddenSongIds.toMutableSet()
        ids.remove(song.id.toString())
        hiddenSongIds = ids

        if (song.path.isNotBlank()) {
            val paths = hiddenSongPaths.toMutableSet()
            paths.remove(song.path)
            hiddenSongPaths = paths
        }
    }

    fun restoreAllHiddenSongs() {
        hiddenSongIds = emptySet()
        hiddenSongPaths = emptySet()
    }

    fun isSongHidden(song: Song): Boolean {
        if (hiddenSongIds.contains(song.id.toString())) return true
        if (song.path.isNotBlank() && hiddenSongPaths.contains(song.path)) return true
        return false
    }

    fun isSongHidden(songId: Long, songPath: String = ""): Boolean {
        if (hiddenSongIds.contains(songId.toString())) return true
        if (songPath.isNotBlank() && hiddenSongPaths.contains(songPath)) return true
        return false
    }

    private val _isFilterDurationEnabled = mutableStateOf(prefs.getBoolean("is_filter_duration_enabled", false))
    var isFilterDurationEnabled: Boolean
        get() = _isFilterDurationEnabled.value
        set(value) {
            _isFilterDurationEnabled.value = value
            prefs.edit().putBoolean("is_filter_duration_enabled", value).apply()
        }

    private val _filterMinDurationSeconds = mutableIntStateOf(prefs.getInt("filter_min_duration_seconds", 30))
    var filterMinDurationSeconds: Int
        get() = _filterMinDurationSeconds.intValue
        set(value) {
            _filterMinDurationSeconds.intValue = value
            prefs.edit().putInt("filter_min_duration_seconds", value).apply()
        }

    fun isSongFiltered(song: Song): Boolean {
        if (isSongHidden(song)) return true
        if (isFilterDurationEnabled && song.duration < filterMinDurationSeconds * 1000L) return true
        return false
    }

    fun isSongFiltered(songId: Long, songPath: String = "", duration: Long = 0L): Boolean {
        if (isSongHidden(songId, songPath)) return true
        if (isFilterDurationEnabled && duration > 0L && duration < filterMinDurationSeconds * 1000L) return true
        return false
    }

    // --- Modular Home Screen (Plan 2A) ---
    private val _homeLayoutConfig = MutableStateFlow(loadHomeLayoutConfig())
    val homeLayoutConfig: StateFlow<HomeLayoutConfig> = _homeLayoutConfig.asStateFlow()

    private val _homeLayoutConfigState = mutableStateOf(_homeLayoutConfig.value)
    val homeLayoutConfigState: HomeLayoutConfig
        get() = _homeLayoutConfigState.value

    private fun loadHomeLayoutConfig(): HomeLayoutConfig {
        val raw = prefs.getString(KEY_HOME_LAYOUT_CONFIG, null)
        return HomeLayoutConfig.fromJson(raw)
    }

    fun saveHomeLayoutConfig(config: HomeLayoutConfig) {
        prefs.edit().putString(KEY_HOME_LAYOUT_CONFIG, config.toJson()).apply()
        _homeLayoutConfig.value = config
        _homeLayoutConfigState.value = config
    }

    fun moveHomeSection(fromIndex: Int, toIndex: Int) {
        saveHomeLayoutConfig(_homeLayoutConfig.value.moveSection(fromIndex, toIndex))
    }

    fun toggleHomeSectionVisibility(type: HomeSectionType) {
        saveHomeLayoutConfig(_homeLayoutConfig.value.toggleSectionVisibility(type))
    }

    fun setHomeSectionLayoutMode(type: HomeSectionType, mode: HomeSectionLayoutMode) {
        saveHomeLayoutConfig(_homeLayoutConfig.value.setSectionLayoutMode(type, mode))
    }

    fun togglePinnedShortcut(shortcut: PinnedShortcut) {
        saveHomeLayoutConfig(_homeLayoutConfig.value.togglePinnedShortcut(shortcut))
    }

    fun removePinnedShortcut(shortcutId: String) {
        saveHomeLayoutConfig(_homeLayoutConfig.value.removePinnedShortcut(shortcutId))
    }

    fun resetHomeLayoutConfig() {
        saveHomeLayoutConfig(HomeLayoutConfig())
    }

    fun reloadHomeLayoutConfig() {
        val loaded = loadHomeLayoutConfig()
        _homeLayoutConfig.value = loaded
        _homeLayoutConfigState.value = loaded
    }

    // Deprecated: used for backward compatibility if needed, but we use hiddenFolders now
    var showWhatsappAudio: Boolean
        get() = !hiddenFolders.contains("WhatsApp Audio")
        set(value) {
            val folders = hiddenFolders.toMutableSet()
            if (value) folders.remove("WhatsApp Audio") else folders.add("WhatsApp Audio")
            hiddenFolders = folders
        }

    var enableHiFi: Boolean
        get() = prefs.getBoolean("enable_hifi", true)
        set(value) = prefs.edit().putBoolean("enable_hifi", value).apply()

    var is32BitFloatEnabled: Boolean
        get() = prefs.getBoolean("is_32bit_float_enabled", true)
        set(value) = prefs.edit().putBoolean("is_32bit_float_enabled", value).apply()

    var isExclusiveModeEnabled: Boolean
        get() = prefs.getBoolean("is_exclusive_mode_enabled", false)
        set(value) = prefs.edit().putBoolean("is_exclusive_mode_enabled", value).apply()

    var stopOnTaskRemoved: Boolean
        get() = prefs.getBoolean("stop_on_task_removed", false)
        set(value) = prefs.edit().putBoolean("stop_on_task_removed", value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keep_screen_on", false)
        set(value) = prefs.edit().putBoolean("keep_screen_on", value).apply()

    // --- Modo Ambient / StandBy (Plan 2D) ---
    private val _ambientUse24HourClock = mutableStateOf(prefs.getBoolean("ambient_use_24h_clock", true))
    var ambientUse24HourClock: Boolean
        get() = _ambientUse24HourClock.value
        set(value) {
            _ambientUse24HourClock.value = value
            prefs.edit().putBoolean("ambient_use_24h_clock", value).apply()
        }

    private val _ambientPixelShiftEnabled = mutableStateOf(prefs.getBoolean("ambient_pixel_shift_enabled", true))
    var ambientPixelShiftEnabled: Boolean
        get() = _ambientPixelShiftEnabled.value
        set(value) {
            _ambientPixelShiftEnabled.value = value
            prefs.edit().putBoolean("ambient_pixel_shift_enabled", value).apply()
        }

    private val _ambientAutoDimEnabled = mutableStateOf(prefs.getBoolean("ambient_auto_dim_enabled", true))
    var ambientAutoDimEnabled: Boolean
        get() = _ambientAutoDimEnabled.value
        set(value) {
            _ambientAutoDimEnabled.value = value
            prefs.edit().putBoolean("ambient_auto_dim_enabled", value).apply()
        }

    private val _ambientDimLevel = mutableFloatStateOf(prefs.getFloat("ambient_dim_level", 0.55f))
    var ambientDimLevel: Float
        get() = _ambientDimLevel.floatValue
        set(value) {
            val clamped = value.coerceIn(0.15f, 0.85f)
            _ambientDimLevel.floatValue = clamped
            prefs.edit().putFloat("ambient_dim_level", clamped).apply()
        }

    private val _ambientAutoDimTimeoutSeconds = mutableIntStateOf(prefs.getInt("ambient_auto_dim_timeout_seconds", 30))
    var ambientAutoDimTimeoutSeconds: Int
        get() = _ambientAutoDimTimeoutSeconds.intValue
        set(value) {
            val clamped = value.coerceIn(10, 120)
            _ambientAutoDimTimeoutSeconds.intValue = clamped
            prefs.edit().putInt("ambient_auto_dim_timeout_seconds", clamped).apply()
        }

    private val _ambientShowLyrics = mutableStateOf(prefs.getBoolean("ambient_show_lyrics", true))
    var ambientShowLyrics: Boolean
        get() = _ambientShowLyrics.value
        set(value) {
            _ambientShowLyrics.value = value
            prefs.edit().putBoolean("ambient_show_lyrics", value).apply()
        }

    private val _ambientKeepScreenOn = mutableStateOf(prefs.getBoolean("ambient_keep_screen_on", true))
    var ambientKeepScreenOn: Boolean
        get() = _ambientKeepScreenOn.value
        set(value) {
            _ambientKeepScreenOn.value = value
            prefs.edit().putBoolean("ambient_keep_screen_on", value).apply()
        }

    private val _ambientUseFluidBackground = mutableStateOf(prefs.getBoolean("ambient_use_fluid_background", true))
    var ambientUseFluidBackground: Boolean
        get() = _ambientUseFluidBackground.value
        set(value) {
            _ambientUseFluidBackground.value = value
            prefs.edit().putBoolean("ambient_use_fluid_background", value).apply()
        }

    var showSectionHeaders: Boolean
        get() = prefs.getBoolean("show_section_headers", true)
        set(value) = prefs.edit().putBoolean("show_section_headers", value).apply()

    private val _themeMode = mutableStateOf(prefs.getInt("theme_mode", 0))
    var themeMode: Int
        get() = _themeMode.value
        set(value) {
            _themeMode.value = value
            prefs.edit().putInt("theme_mode", value).apply()
        }

    var forceDarkMode: Boolean
        get() = prefs.getBoolean("force_dark_mode", false)
        set(value) = prefs.edit().putBoolean("force_dark_mode", value).apply()

    var sortOption: String
        get() = prefs.getString("sort_option", "ALPHABETICAL") ?: "ALPHABETICAL"
        set(value) = prefs.edit().putString("sort_option", value).apply()

    var defaultAlbumSortOption: String
        get() = prefs.getString("default_album_sort_option", "TRACK_NUMBER") ?: "TRACK_NUMBER"
        set(value) = prefs.edit().putString("default_album_sort_option", value).apply()

    var defaultArtistSortOption: String
        get() = prefs.getString("default_artist_sort_option", "ALPHABETICAL") ?: "ALPHABETICAL"
        set(value) = prefs.edit().putString("default_artist_sort_option", value).apply()

    var defaultPlaylistSortOption: String
        get() = prefs.getString("default_playlist_sort_option", "CUSTOM") ?: "CUSTOM"
        set(value) = prefs.edit().putString("default_playlist_sort_option", value).apply()

    fun getDefaultSortOption(key: String): String {
        return when {
            key.startsWith("album_") -> defaultAlbumSortOption
            key.startsWith("artist_") -> defaultArtistSortOption
            key.startsWith("playlist_") -> defaultPlaylistSortOption
            else -> "ALPHABETICAL"
        }
    }

    fun getSortOption(key: String): String {
        val defaultOpt = when {
            key.startsWith("album_") -> defaultAlbumSortOption
            key.startsWith("artist_") -> defaultArtistSortOption
            key.startsWith("playlist_") -> defaultPlaylistSortOption
            else -> sortOption
        }
        return prefs.getString("sort_option_$key", defaultOpt) ?: defaultOpt
    }

    fun setSortOption(key: String, option: String) {
        prefs.edit().putString("sort_option_$key", option).apply()
    }

    var tracksViewStyle: Int
        get() = prefs.getInt("tracks_view_style", 0) // 0 = List, 1 = Grid
        set(value) = prefs.edit().putInt("tracks_view_style", value).apply()

    var albumViewStyle: Int
        get() = prefs.getInt("album_view_style", 0) // 0 = Grid, 1 = Carousel
        set(value) = prefs.edit().putInt("album_view_style", value).apply()

    var albumBrowseMode: Boolean
        get() = prefs.getBoolean("album_browse_mode", false) // false = Artists, true = Albums
        set(value) = prefs.edit().putBoolean("album_browse_mode", value).apply()

    var isSectionCustomizationEnabled: Boolean
        get() = prefs.getBoolean("section_customization_enabled", false)
        set(value) = prefs.edit().putBoolean("section_customization_enabled", value).apply()

    var isScrollToTopEnabled: Boolean
        get() = prefs.getBoolean("scroll_to_top_enabled", true)
        set(value) = prefs.edit().putBoolean("scroll_to_top_enabled", value).apply()

    // =========================================================================
    // WIDGET PERSONALIZACIÓN (Legacy compatible + Motor V2)
    // =========================================================================

    private val _widgetUseSolidBackground = mutableStateOf(prefs.getBoolean("widget_use_solid_background", false))
    var widgetUseSolidBackground: Boolean
        get() = _widgetUseSolidBackground.value
        set(value) {
            _widgetUseSolidBackground.value = value
            prefs.edit().putBoolean("widget_use_solid_background", value).apply()
            val mappedMode = if (value) WidgetBackgroundMode.SOLID else WidgetBackgroundMode.BLURRED_ARTWORK
            if (widgetBackgroundMode != mappedMode && (value || widgetBackgroundMode == WidgetBackgroundMode.SOLID)) {
                widgetBackgroundMode = mappedMode
                prefs.edit().putString(KEY_WIDGET_BG_MODE, mappedMode.key).apply()
            }
        }

    private val _widgetLightBackgroundColor = mutableIntStateOf(
        prefs.getInt("widget_light_background_color", 0xFFFFFFFF.toInt())
    )
    var widgetLightBackgroundColor: Int
        get() = _widgetLightBackgroundColor.intValue
        set(value) {
            _widgetLightBackgroundColor.intValue = value
            prefs.edit().putInt("widget_light_background_color", value).apply()
        }

    private val _widgetDarkBackgroundColor = mutableIntStateOf(
        prefs.getInt("widget_dark_background_color", 0xFF1E1E24.toInt())
    )
    var widgetDarkBackgroundColor: Int
        get() = _widgetDarkBackgroundColor.intValue
        set(value) {
            _widgetDarkBackgroundColor.intValue = value
            prefs.edit().putInt("widget_dark_background_color", value).apply()
        }

    private val _widgetBackgroundDarkness = mutableFloatStateOf(
        prefs.getFloat("widget_background_darkness", 0.50f)
    )
    var widgetBackgroundDarkness: Float
        get() = _widgetBackgroundDarkness.floatValue
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            _widgetBackgroundDarkness.floatValue = clamped
            prefs.edit().putFloat("widget_background_darkness", clamped).apply()
        }

    private val _widgetBackgroundBlur = mutableIntStateOf(
        prefs.getInt("widget_background_blur", 50)
    )
    var widgetBackgroundBlur: Int
        get() = _widgetBackgroundBlur.intValue
        set(value) {
            val clamped = value.coerceIn(0, 100)
            _widgetBackgroundBlur.intValue = clamped
            prefs.edit().putInt("widget_background_blur", clamped).apply()
        }

    private val _widgetCircularCover = mutableStateOf(prefs.getBoolean("widget_circular_cover", false))
    var widgetCircularCover: Boolean
        get() = _widgetCircularCover.value
        set(value) {
            _widgetCircularCover.value = value
            prefs.edit().putBoolean("widget_circular_cover", value).apply()
            val mappedStyle = when {
                value && _widgetVinylCover.value -> WidgetArtworkStyle.VINYL
                value -> WidgetArtworkStyle.CIRCLE
                else -> WidgetArtworkStyle.SQUARE
            }
            widgetArtworkStyleV2 = mappedStyle
            prefs.edit().putString(KEY_WIDGET_ARTWORK_STYLE_V2, mappedStyle.key).apply()
        }

    private val _widgetVinylCover = mutableStateOf(prefs.getBoolean("widget_vinyl_cover", false))
    var widgetVinylCover: Boolean
        get() = _widgetVinylCover.value
        set(value) {
            _widgetVinylCover.value = value
            prefs.edit().putBoolean("widget_vinyl_cover", value).apply()
            if (value) {
                widgetArtworkStyleV2 = WidgetArtworkStyle.VINYL
                prefs.edit().putString(KEY_WIDGET_ARTWORK_STYLE_V2, WidgetArtworkStyle.VINYL.key).apply()
            } else if (widgetArtworkStyleV2 == WidgetArtworkStyle.VINYL) {
                val fallback = if (_widgetCircularCover.value) WidgetArtworkStyle.CIRCLE else WidgetArtworkStyle.SQUARE
                widgetArtworkStyleV2 = fallback
                prefs.edit().putString(KEY_WIDGET_ARTWORK_STYLE_V2, fallback.key).apply()
            }
        }

    // --- Estados V2 del motor de widgets ---
    var widgetBackgroundMode by mutableStateOf(
        prefs.getString(KEY_WIDGET_BG_MODE, null)?.let { WidgetBackgroundMode.fromKey(it) }
            ?: if (_widgetUseSolidBackground.value) WidgetBackgroundMode.SOLID else WidgetBackgroundMode.BLURRED_ARTWORK
    )
        private set

    var widgetAgslStyle by mutableStateOf(
        WidgetAgslStyle.fromKey(prefs.getString(KEY_WIDGET_AGSL_STYLE, WidgetAgslStyle.MESH_FLUID.key))
    )
        private set

    var widgetAgslPlaybackMode by mutableStateOf(
        WidgetAgslPlaybackMode.fromKey(
            prefs.getString(KEY_WIDGET_AGSL_PLAYBACK, WidgetAgslPlaybackMode.STATIC_PER_SONG.key)
        )
    )
        private set

    var widgetArtworkStyleV2 by mutableStateOf(
        prefs.getString(KEY_WIDGET_ARTWORK_STYLE_V2, null)?.let { WidgetArtworkStyle.fromKey(it) }
            ?: when {
                _widgetCircularCover.value && _widgetVinylCover.value -> WidgetArtworkStyle.VINYL
                _widgetCircularCover.value -> WidgetArtworkStyle.CIRCLE
                else -> WidgetArtworkStyle.SQUARE
            }
    )
        private set

    var widgetCornerRadiusDp by mutableFloatStateOf(
        prefs.getFloat(KEY_WIDGET_CORNER_RADIUS_DP, 24f).coerceIn(8f, 32f)
    )
        private set

    var widgetShowBorder by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_SHOW_BORDER, true)
    )
        private set

    var widgetGlassOpacity by mutableFloatStateOf(
        prefs.getFloat(KEY_WIDGET_GLASS_OPACITY, 0.36f).coerceIn(0.10f, 0.85f)
    )
        private set

    var widgetTopChipMode by mutableStateOf(
        WidgetTopChipMode.fromKey(prefs.getString(KEY_WIDGET_TOP_CHIP_MODE, WidgetTopChipMode.AUDIO_OUTPUT.key))
    )
        private set

    var widgetControlsThemeMode by mutableStateOf(
        WidgetControlsThemeMode.fromKey(
            prefs.getString(KEY_WIDGET_CONTROLS_THEME_MODE, WidgetControlsThemeMode.SYNC_WITH_PLAYER.key)
        )
    )
        private set

    var widgetCustomPlayButtonStyle by mutableIntStateOf(
        prefs.getInt(KEY_WIDGET_CUSTOM_PLAY_STYLE, 1).coerceIn(1, 3)
    )
        private set

    var widgetCustomIconsFilled by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_CUSTOM_ICONS_FILLED, true)
    )
        private set

    var widgetQuickSlot1 by mutableStateOf(
        WidgetQuickSlotAction.fromKey(prefs.getString(KEY_WIDGET_QUICK_SLOT_1, WidgetQuickSlotAction.FAVORITE.key))
    )
        private set

    var widgetQuickSlot2 by mutableStateOf(
        WidgetQuickSlotAction.fromKey(prefs.getString(KEY_WIDGET_QUICK_SLOT_2, WidgetQuickSlotAction.SHUFFLE.key))
    )
        private set

    var widgetProgressStyle by mutableStateOf(
        WidgetProgressStyle.fromKey(prefs.getString(KEY_WIDGET_PROGRESS_STYLE, WidgetProgressStyle.LINE.key))
    )
        private set

    var widgetShowUpNext by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_SHOW_UP_NEXT, true)
    )
        private set

    var widgetShowExpandedQueue by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_SHOW_EXPANDED_QUEUE, true)
    )
        private set

    var widgetSmartIdleMode by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_SMART_IDLE, true)
    )
        private set

    var widgetLiveLyricsEnabled by mutableStateOf(
        prefs.getBoolean(KEY_WIDGET_LIVE_LYRICS, false)
    )
        private set

    fun updateWidgetBackgroundMode(mode: WidgetBackgroundMode) {
        widgetBackgroundMode = mode
        val isSolid = mode == WidgetBackgroundMode.SOLID
        _widgetUseSolidBackground.value = isSolid
        prefs.edit()
            .putString(KEY_WIDGET_BG_MODE, mode.key)
            .putBoolean("widget_use_solid_background", isSolid)
            .apply()
    }

    fun updateWidgetAgslStyle(style: WidgetAgslStyle) {
        widgetAgslStyle = style
        prefs.edit().putString(KEY_WIDGET_AGSL_STYLE, style.key).apply()
    }

    fun updateWidgetAgslPlaybackMode(mode: WidgetAgslPlaybackMode) {
        widgetAgslPlaybackMode = mode
        prefs.edit().putString(KEY_WIDGET_AGSL_PLAYBACK, mode.key).apply()
    }

    fun updateWidgetArtworkStyleV2(style: WidgetArtworkStyle) {
        widgetArtworkStyleV2 = style
        val isCircular = style == WidgetArtworkStyle.CIRCLE || style == WidgetArtworkStyle.VINYL
        val isVinyl = style == WidgetArtworkStyle.VINYL
        _widgetCircularCover.value = isCircular
        _widgetVinylCover.value = isVinyl
        prefs.edit()
            .putString(KEY_WIDGET_ARTWORK_STYLE_V2, style.key)
            .putBoolean("widget_circular_cover", isCircular)
            .putBoolean("widget_vinyl_cover", isVinyl)
            .apply()
    }

    fun updateWidgetCornerRadiusDp(radiusDp: Float) {
        val clamped = radiusDp.coerceIn(8f, 32f)
        widgetCornerRadiusDp = clamped
        prefs.edit().putFloat(KEY_WIDGET_CORNER_RADIUS_DP, clamped).apply()
    }

    fun updateWidgetShowBorder(show: Boolean) {
        widgetShowBorder = show
        prefs.edit().putBoolean(KEY_WIDGET_SHOW_BORDER, show).apply()
    }

    fun updateWidgetGlassOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.10f, 0.85f)
        widgetGlassOpacity = clamped
        prefs.edit().putFloat(KEY_WIDGET_GLASS_OPACITY, clamped).apply()
    }

    fun updateWidgetTopChipMode(mode: WidgetTopChipMode) {
        widgetTopChipMode = mode
        prefs.edit().putString(KEY_WIDGET_TOP_CHIP_MODE, mode.key).apply()
    }

    fun updateWidgetControlsThemeMode(mode: WidgetControlsThemeMode) {
        widgetControlsThemeMode = mode
        prefs.edit().putString(KEY_WIDGET_CONTROLS_THEME_MODE, mode.key).apply()
    }

    fun updateWidgetCustomPlayButtonStyle(style: Int) {
        val clamped = style.coerceIn(1, 3)
        widgetCustomPlayButtonStyle = clamped
        prefs.edit().putInt(KEY_WIDGET_CUSTOM_PLAY_STYLE, clamped).apply()
    }

    fun updateWidgetCustomIconsFilled(filled: Boolean) {
        widgetCustomIconsFilled = filled
        prefs.edit().putBoolean(KEY_WIDGET_CUSTOM_ICONS_FILLED, filled).apply()
    }

    fun updateWidgetQuickSlot1(action: WidgetQuickSlotAction) {
        widgetQuickSlot1 = action
        prefs.edit().putString(KEY_WIDGET_QUICK_SLOT_1, action.key).apply()
    }

    fun updateWidgetQuickSlot2(action: WidgetQuickSlotAction) {
        widgetQuickSlot2 = action
        prefs.edit().putString(KEY_WIDGET_QUICK_SLOT_2, action.key).apply()
    }

    fun updateWidgetProgressStyle(style: WidgetProgressStyle) {
        widgetProgressStyle = style
        prefs.edit().putString(KEY_WIDGET_PROGRESS_STYLE, style.key).apply()
    }

    fun updateWidgetShowUpNext(show: Boolean) {
        widgetShowUpNext = show
        prefs.edit().putBoolean(KEY_WIDGET_SHOW_UP_NEXT, show).apply()
    }

    fun updateWidgetShowExpandedQueue(show: Boolean) {
        widgetShowExpandedQueue = show
        prefs.edit().putBoolean(KEY_WIDGET_SHOW_EXPANDED_QUEUE, show).apply()
    }

    fun updateWidgetSmartIdleMode(enabled: Boolean) {
        widgetSmartIdleMode = enabled
        prefs.edit().putBoolean(KEY_WIDGET_SMART_IDLE, enabled).apply()
    }

    fun updateWidgetLiveLyricsEnabled(enabled: Boolean) {
        widgetLiveLyricsEnabled = enabled
        prefs.edit().putBoolean(KEY_WIDGET_LIVE_LYRICS, enabled).apply()
    }

    /**
     * Snapshot inmutable para WidgetRenderEngine, LuneWidgetProvider y vista previa 1:1 en Compose.
     */
    fun buildWidgetRenderConfig(isDarkTheme: Boolean): WidgetRenderConfig {
        val resolvedSolidColor = if (isDarkTheme) widgetDarkBackgroundColor else widgetLightBackgroundColor
        return WidgetRenderConfig(
            backgroundMode = widgetBackgroundMode,
            agslStyle = widgetAgslStyle,
            agslPlaybackMode = widgetAgslPlaybackMode,
            artworkStyle = widgetArtworkStyleV2,
            cornerRadiusDp = widgetCornerRadiusDp,
            showBorder = widgetShowBorder,
            glassOpacity = widgetGlassOpacity,
            solidBackgroundColor = resolvedSolidColor,
            isDarkTheme = isDarkTheme,
            topChipMode = widgetTopChipMode,
            controlsThemeMode = widgetControlsThemeMode,
            customPlayButtonStyle = widgetCustomPlayButtonStyle,
            customIconsFilled = widgetCustomIconsFilled,
            quickSlot1 = widgetQuickSlot1,
            quickSlot2 = widgetQuickSlot2,
            progressStyle = widgetProgressStyle,
            showUpNextLine = widgetShowUpNext,
            showExpandedQueue = widgetShowExpandedQueue,
            smartIdleMode = widgetSmartIdleMode,
            liveLyricsEnabled = widgetLiveLyricsEnabled
        )
    }

    // =========================================================================

    var hiddenSectionTabs: Set<String>
        get() = prefs.getStringSet("hidden_section_tabs", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("hidden_section_tabs", value).apply()

    var defaultSectionTab: String
        get() = prefs.getString("default_section_tab", "") ?: ""
        set(value) = prefs.edit().putString("default_section_tab", value).apply()

    var isSortAscending: Boolean
        get() = prefs.getBoolean("is_sort_ascending", true)
        set(value) = prefs.edit().putBoolean("is_sort_ascending", value).apply()

    fun getDefaultIsSortAscending(key: String): Boolean {
        return when {
            key.startsWith("album_") || key.startsWith("artist_") || key.startsWith("playlist_") -> true
            else -> isSortAscending
        }
    }

    fun getIsSortAscending(key: String): Boolean {
        return prefs.getBoolean("is_sort_ascending_$key", getDefaultIsSortAscending(key))
    }

    fun setIsSortAscending(key: String, ascending: Boolean) {
        prefs.edit().putBoolean("is_sort_ascending_$key", ascending).apply()
    }

    var isCaseSensitiveSort: Boolean
        get() = prefs.getBoolean("is_case_sensitive_sort", false)
        set(value) = prefs.edit().putBoolean("is_case_sensitive_sort", value).apply()

    fun getIsCaseSensitiveSort(key: String): Boolean {
        return prefs.getBoolean("is_case_sensitive_sort_$key", isCaseSensitiveSort)
    }

    fun setIsCaseSensitiveSort(key: String, caseSensitive: Boolean) {
        prefs.edit().putBoolean("is_case_sensitive_sort_$key", caseSensitive).apply()
    }

    var isShuffle: Boolean
        get() = prefs.getBoolean("is_shuffle", false)
        set(value) = prefs.edit().putBoolean("is_shuffle", value).apply()

    var isCrossfade: Boolean
        get() = prefs.getBoolean("is_crossfade", false)
        set(value) = prefs.edit().putBoolean("is_crossfade", value).apply()

    var isCrossfadeCustomDuration: Boolean
        get() = prefs.getBoolean("is_crossfade_custom_duration", false)
        set(value) = prefs.edit().putBoolean("is_crossfade_custom_duration", value).apply()

    var crossfadeDurationSeconds: Int
        get() = prefs.getInt("crossfade_duration_seconds", 12)
        set(value) = prefs.edit().putInt("crossfade_duration_seconds", value).apply()

    var isAutomix: Boolean
        get() = prefs.getBoolean("is_automix", false)
        set(value) = prefs.edit().putBoolean("is_automix", value).apply()

    var repeatMode: Int
        get() = prefs.getInt("repeat_mode", 0) // 0: Off, 1: One, 2: All
        set(value) = prefs.edit().putInt("repeat_mode", value).apply()

    var seamlessLooping: Boolean
        get() = prefs.getBoolean("seamless_looping", true)
        set(value) = prefs.edit().putBoolean("seamless_looping", value).apply()

    var isEqEnabled: Boolean
        get() = prefs.getBoolean("is_eq_enabled", false)
        set(value) = prefs.edit().putBoolean("is_eq_enabled", value).apply()

    var eqBandLevels: String
        get() = prefs.getString("eq_band_levels", "") ?: ""
        set(value) = prefs.edit().putString("eq_band_levels", value).apply()

    var activeEqPresetName: String
        get() = prefs.getString("active_eq_preset_name", "") ?: ""
        set(value) = prefs.edit().putString("active_eq_preset_name", value).apply()

    var lastEqPresetName: String
        get() = prefs.getString("last_eq_preset_name", "") ?: ""
        set(value) = prefs.edit().putString("last_eq_preset_name", value).apply()

    var lastEqBandLevels: String
        get() = prefs.getString("last_eq_band_levels", "") ?: ""
        set(value) = prefs.edit().putString("last_eq_band_levels", value).apply()

    var customEqPresetsJson: String
        get() = prefs.getString("custom_eq_presets", "[]") ?: "[]"
        set(value) = prefs.edit().putString("custom_eq_presets", value).apply()

    var isBassBoostEnabled: Boolean
        get() = prefs.getBoolean("is_bass_enabled", false)
        set(value) = prefs.edit().putBoolean("is_bass_enabled", value).apply()

    var bassBoostLevel: Int
        get() = prefs.getInt("bass_boost_level", 900)
        set(value) = prefs.edit().putInt("bass_boost_level", value).apply()

    var isSpatialAudioEnabled: Boolean
        get() = prefs.getBoolean("is_spatial_audio_enabled", false)
        set(value) {
            prefs.edit().putBoolean("is_spatial_audio_enabled", value).apply()
        }

    var language: String
        get() = prefs.getString("language", "system") ?: "system"
        set(value) = prefs.edit().putString("language", value).apply()

    var appIcon: String
        get() = prefs.getString("app_icon", "default") ?: "default"
        set(value) = prefs.edit().putString("app_icon", value).apply()

    var customTitle: String
        get() = prefs.getString("custom_title", "") ?: ""
        set(value) {
            prefs.edit().putString("custom_title", value).apply()
            _customTitleFlow.value = value
        }

    var lastPlayedSongId: Long
        get() = prefs.getLong("last_played_song_id", -1L)
        set(value) = prefs.edit().putLong("last_played_song_id", value).apply()

    var lastCategory: String
        get() = prefs.getString("last_category", "") ?: ""
        set(value) = prefs.edit().putString("last_category", value).apply()

    var activeCategory: String
        get() = prefs.getString("active_category", "") ?: ""
        set(value) = prefs.edit().putString("active_category", value).apply()

    var isFullPlayerVisualizerEnabled: Boolean
        get() = prefs.getBoolean("is_full_player_visualizer_enabled", false)
        set(value) = prefs.edit().putBoolean("is_full_player_visualizer_enabled", value).apply()

    var isMiniPlayerVisualizerEnabled: Boolean
        get() = prefs.getBoolean("is_mini_player_visualizer_enabled", false)
        set(value) = prefs.edit().putBoolean("is_mini_player_visualizer_enabled", value).apply()

    var isCinematicPlayerEnabled: Boolean
        get() = prefs.getBoolean("is_cinematic_player_enabled", false)
        set(value) = prefs.edit().putBoolean("is_cinematic_player_enabled", value).apply()

    var isHapticVibrationEnabled: Boolean
        get() = prefs.getBoolean("is_haptic_vibration_enabled", true)
        set(value) = prefs.edit().putBoolean("is_haptic_vibration_enabled", value).apply()

    var isSongInfoEnabled: Boolean
        get() = prefs.getBoolean("is_song_info_enabled", false)
        set(value) = prefs.edit().putBoolean("is_song_info_enabled", value).apply()

    private val _isBitrateOnList = mutableStateOf(prefs.getBoolean("is_bitrate_on_list", true))
    var isBitrateOnList: Boolean
        get() = _isBitrateOnList.value
        set(value) {
            _isBitrateOnList.value = value
            prefs.edit().putBoolean("is_bitrate_on_list", value).apply()
        }

    private val _isBitrateOnPlayer = mutableStateOf(prefs.getBoolean("is_bitrate_on_player", true))
    var isBitrateOnPlayer: Boolean
        get() = _isBitrateOnPlayer.value
        set(value) {
            _isBitrateOnPlayer.value = value
            prefs.edit().putBoolean("is_bitrate_on_player", value).apply()
        }

    private val _isOptionsBarVisible = mutableStateOf(prefs.getBoolean("is_options_bar_visible", false))
    var isOptionsBarVisible: Boolean
        get() = _isOptionsBarVisible.value
        set(value) {
            _isOptionsBarVisible.value = value
            prefs.edit().putBoolean("is_options_bar_visible", value).apply()
        }

    private val _isMiniPlayerMinimized = mutableStateOf(prefs.getBoolean("is_mini_player_minimized", false))
    var isMiniPlayerMinimized: Boolean
        get() = _isMiniPlayerMinimized.value
        set(value) {
            _isMiniPlayerMinimized.value = value
            prefs.edit().putBoolean("is_mini_player_minimized", value).apply()
        }

    private val _isLyricsOnCoverEnabled = mutableStateOf(prefs.getBoolean("is_lyrics_on_cover_enabled", false))
    var isLyricsOnCoverEnabled: Boolean
        get() = _isLyricsOnCoverEnabled.value
        set(value) {
            _isLyricsOnCoverEnabled.value = value
            prefs.edit().putBoolean("is_lyrics_on_cover_enabled", value).apply()
        }

    private val _showCoverLyrics = mutableStateOf(prefs.getBoolean("show_cover_lyrics", false))
    var showCoverLyrics: Boolean
        get() = _showCoverLyrics.value
        set(value) {
            _showCoverLyrics.value = value
            prefs.edit().putBoolean("show_cover_lyrics", value).apply()
        }

    private val _isBlurEnabled = mutableStateOf(prefs.getBoolean("is_blur_enabled", true))
    var isBlurEnabled: Boolean
        get() = _isBlurEnabled.value
        set(value) {
            _isBlurEnabled.value = value
            prefs.edit().putBoolean("is_blur_enabled", value).apply()
            if (value) {
                isBlurCinematicMode = true
                isBlurControlsEnabled = true
            }
        }

    private val _isBlurDarkMode = mutableStateOf(prefs.getBoolean("is_blur_dark_mode", true))
    var isBlurDarkMode: Boolean
        get() = _isBlurDarkMode.value
        set(value) {
            _isBlurDarkMode.value = value
            prefs.edit().putBoolean("is_blur_dark_mode", value).apply()
        }

    private val _isBlurLightMode = mutableStateOf(prefs.getBoolean("is_blur_light_mode", false))
    var isBlurLightMode: Boolean
        get() = _isBlurLightMode.value
        set(value) {
            _isBlurLightMode.value = value
            prefs.edit().putBoolean("is_blur_light_mode", value).apply()
        }

    private val _isBlurCinematicMode = mutableStateOf(prefs.getBoolean("is_blur_cinematic_mode", true))
    var isBlurCinematicMode: Boolean
        get() = _isBlurCinematicMode.value
        set(value) {
            _isBlurCinematicMode.value = value
            prefs.edit().putBoolean("is_blur_cinematic_mode", value).apply()
        }

    private val _isBlurControlsEnabled = mutableStateOf(prefs.getBoolean("is_blur_controls_enabled", true))
    var isBlurControlsEnabled: Boolean
        get() = _isBlurControlsEnabled.value
        set(value) {
            _isBlurControlsEnabled.value = value
            prefs.edit().putBoolean("is_blur_controls_enabled", value).apply()
        }

    private val _lyricsTextAlignment = mutableStateOf(prefs.getInt("lyrics_text_alignment", 0))
    var lyricsTextAlignment: Int
        get() = _lyricsTextAlignment.value
        set(value) {
            _lyricsTextAlignment.value = value
            prefs.edit().putInt("lyrics_text_alignment", value).apply()
        }

    var lyricsSpeedIndex: Int
        get() = prefs.getInt("lyrics_speed_index", 0)
        set(value) = prefs.edit().putInt("lyrics_speed_index", value).apply()

    private val _isGesturesEnabled = mutableStateOf(prefs.getBoolean("is_gestures_enabled", false))
    var isGesturesEnabled: Boolean
        get() = _isGesturesEnabled.value
        set(value) {
            _isGesturesEnabled.value = value
            prefs.edit().putBoolean("is_gestures_enabled", value).apply()
        }

    var swipeUpAction: Int
        get() = prefs.getInt("swipe_up_action", 0)
        set(value) = prefs.edit().putInt("swipe_up_action", value).apply()

    var dailyListeningTime: Long
        get() = prefs.getLong("daily_listening_time", 0L)
        set(value) = prefs.edit().putLong("daily_listening_time", value).apply()

    var lastStatsResetTimestamp: Long
        get() = prefs.getLong("last_stats_reset_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_stats_reset_timestamp", value).apply()

    var musicFolderUri: String?
        get() = prefs.getString("music_folder_uri", null)
        set(value) = prefs.edit().putString("music_folder_uri", value).apply()

    var isInitialFolderScanPending: Boolean
        get() = prefs.getBoolean("is_initial_folder_scan_pending", false)
        set(value) = prefs.edit().putBoolean("is_initial_folder_scan_pending", value).apply()

    var showAllFoldersOnStart: Boolean
        get() = prefs.getBoolean("show_all_folders_on_start", false)
        set(value) = prefs.edit().putBoolean("show_all_folders_on_start", value).apply()

    var folderHierarchyMode: Boolean
        get() = prefs.getBoolean("folder_hierarchy_mode", false)
        set(value) = prefs.edit().putBoolean("folder_hierarchy_mode", value).apply()

    var useCustomColors: Boolean
        get() = prefs.getBoolean("use_custom_colors", false)
        set(value) = prefs.edit().putBoolean("use_custom_colors", value).apply()

    var customColorPalette: Int
        get() = prefs.getInt("custom_color_palette", 0)
        set(value) = prefs.edit().putInt("custom_color_palette", value).apply()

    var showBackupWarning: Boolean
        get() = prefs.getBoolean("show_backup_warning", true)
        set(value) = prefs.edit().putBoolean("show_backup_warning", value).apply()

    var isAutoSyncBackupEnabled: Boolean
        get() = prefs.getBoolean("auto_sync_backup_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_sync_backup_enabled", value).apply()

    var autoSyncBackupUri: String?
        get() = prefs.getString("auto_sync_backup_uri", null)
        set(value) = prefs.edit().putString("auto_sync_backup_uri", value).apply()

    var useAmoledPitchBlack: Boolean
        get() = prefs.getBoolean("use_amoled_pitch_black", false)
        set(value) = prefs.edit().putBoolean("use_amoled_pitch_black", value).apply()

    var showAiSection: Boolean
        get() = prefs.getBoolean("show_ai_section", true)
        set(value) = prefs.edit().putBoolean("show_ai_section", value).apply()

    private val _coverShape = mutableStateOf(prefs.getInt("cover_shape", 0))
    var coverShape: Int
        get() = _coverShape.value
        set(value) {
            _coverShape.value = value
            prefs.edit().putInt("cover_shape", value).apply()
        }

    private val _coverScale = mutableStateOf(prefs.getFloat("cover_scale", 1.0f))
    var coverScale: Float
        get() = _coverScale.value
        set(value) {
            _coverScale.value = value
            prefs.edit().putFloat("cover_scale", value).apply()
        }

    private val _coverSpin = mutableStateOf(prefs.getBoolean("cover_spin", true))
    var coverSpin: Boolean
        get() = _coverSpin.value
        set(value) {
            _coverSpin.value = value
            prefs.edit().putBoolean("cover_spin", value).apply()
        }

    private val _coverVinylEffect = mutableStateOf(prefs.getBoolean("cover_vinyl_effect", false))
    var coverVinylEffect: Boolean
        get() = _coverVinylEffect.value
        set(value) {
            _coverVinylEffect.value = value
            prefs.edit().putBoolean("cover_vinyl_effect", value).apply()
        }

    private val _physicalCoverStyle = mutableIntStateOf(
        if (prefs.contains("physical_cover_style")) {
            prefs.getInt("physical_cover_style", PHYSICAL_COVER_NONE)
        } else if (prefs.getBoolean("cover_vinyl_effect", false) && prefs.getInt("cover_shape", 0) == 2) {
            PHYSICAL_COVER_VINYL
        } else {
            PHYSICAL_COVER_NONE
        }
    )
    var physicalCoverStyle: Int
        get() = _physicalCoverStyle.intValue
        set(value) {
            val clamped = value.coerceIn(PHYSICAL_COVER_NONE, PHYSICAL_COVER_CASSETTE)
            _physicalCoverStyle.intValue = clamped
            prefs.edit().putInt("physical_cover_style", clamped).apply()
        }

    private val _jewelCaseGyroEnabled = mutableStateOf(prefs.getBoolean("jewel_case_gyro_enabled", true))
    var jewelCaseGyroEnabled: Boolean
        get() = _jewelCaseGyroEnabled.value
        set(value) {
            _jewelCaseGyroEnabled.value = value
            prefs.edit().putBoolean("jewel_case_gyro_enabled", value).apply()
        }

    private val _vinylScrubEnabled = mutableStateOf(prefs.getBoolean("vinyl_scrub_enabled", true))
    var vinylScrubEnabled: Boolean
        get() = _vinylScrubEnabled.value
        set(value) {
            _vinylScrubEnabled.value = value
            prefs.edit().putBoolean("vinyl_scrub_enabled", value).apply()
        }

    private val _controlsIconStyle = mutableStateOf(prefs.getInt("controls_icon_style", 0))
    var controlsIconStyle: Int
        get() = _controlsIconStyle.value
        set(value) {
            _controlsIconStyle.value = value
            prefs.edit().putInt("controls_icon_style", value).apply()
        }

    private val _isControlsFilled = mutableStateOf(prefs.getBoolean("is_controls_filled", false))
    var isControlsFilled: Boolean
        get() = _isControlsFilled.value
        set(value) {
            _isControlsFilled.value = value
            prefs.edit().putBoolean("is_controls_filled", value).apply()
        }

    private val _useCustomControlsColor = mutableStateOf(prefs.getBoolean("use_custom_controls_color", false))
    var useCustomControlsColor: Boolean
        get() = _useCustomControlsColor.value
        set(value) {
            _useCustomControlsColor.value = value
            prefs.edit().putBoolean("use_custom_controls_color", value).apply()
        }

    private val _controlsColorPalette = mutableStateOf(prefs.getInt("controls_color_palette", 0))
    var controlsColorPalette: Int
        get() = _controlsColorPalette.value
        set(value) {
            _controlsColorPalette.value = value
            prefs.edit().putInt("controls_color_palette", value).apply()
        }

    private val _progressBarStyle = mutableStateOf(prefs.getInt("progress_bar_style", 0))
    var progressBarStyle: Int
        get() = _progressBarStyle.value
        set(value) {
            _progressBarStyle.value = value
            prefs.edit().putInt("progress_bar_style", value).apply()
        }

    private val _isPlayerGradientBackgroundEnabled =
        mutableStateOf(prefs.getBoolean("is_player_gradient_background_enabled", false))
    var isPlayerGradientBackgroundEnabled: Boolean
        get() = _isPlayerGradientBackgroundEnabled.value
        set(value) {
            _isPlayerGradientBackgroundEnabled.value = value
            prefs.edit().putBoolean("is_player_gradient_background_enabled", value).apply()
        }

    // Motor generativo AGSL (0 = Clásico, 1 = Mesh Gradient, 2 = Vidrio Esmerilado + Film Grain, 3 = Aurora Reactiva)
    private val _playerShaderStyle = mutableIntStateOf(prefs.getInt("player_shader_style", 0))
    var playerShaderStyle: Int
        get() = _playerShaderStyle.intValue
        set(value) {
            val clamped = value.coerceIn(0, 3)
            _playerShaderStyle.intValue = clamped
            prefs.edit().putInt("player_shader_style", clamped).apply()
        }

    private val _shaderFilmGrainIntensity = mutableFloatStateOf(prefs.getFloat("shader_film_grain_intensity", 0.40f))
    var shaderFilmGrainIntensity: Float
        get() = _shaderFilmGrainIntensity.floatValue
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            _shaderFilmGrainIntensity.floatValue = clamped
            prefs.edit().putFloat("shader_film_grain_intensity", clamped).apply()
        }

    private val _shaderAnimationSpeed = mutableFloatStateOf(prefs.getFloat("shader_animation_speed", 1.0f))
    var shaderAnimationSpeed: Float
        get() = _shaderAnimationSpeed.floatValue
        set(value) {
            val clamped = value.coerceIn(0.35f, 1.8f)
            _shaderAnimationSpeed.floatValue = clamped
            prefs.edit().putFloat("shader_animation_speed", clamped).apply()
        }

    private val _shaderAudioReactive = mutableStateOf(prefs.getBoolean("shader_audio_reactive", true))
    var shaderAudioReactive: Boolean
        get() = _shaderAudioReactive.value
        set(value) {
            _shaderAudioReactive.value = value
            prefs.edit().putBoolean("shader_audio_reactive", value).apply()
        }

    private val _useQuickPlayer = mutableStateOf(prefs.getBoolean("use_quick_player", true))
    var useQuickPlayer: Boolean
        get() = _useQuickPlayer.value
        set(value) {
            _useQuickPlayer.value = value
            prefs.edit().putBoolean("use_quick_player", value).apply()
        }

    var playbackSpeed: Float
        get() = prefs.getFloat("playback_speed", 1.0f)
        set(value) = prefs.edit().putFloat("playback_speed", value).apply()

    var playbackPitch: Float
        get() = prefs.getFloat("playback_pitch", 1.0f)
        set(value) = prefs.edit().putFloat("playback_pitch", value).apply()

    var isTuning432: Boolean
        get() = prefs.getBoolean("tuning_432", false)
        set(value) = prefs.edit().putBoolean("tuning_432", value).apply()

    var reverbPreset: Int
        get() = prefs.getInt("reverb_preset", 0)
        set(value) = prefs.edit().putInt("reverb_preset", value).apply()

    var balance: Float
        get() = prefs.getFloat("balance", 0.5f)
        set(value) = prefs.edit().putFloat("balance", value).apply()

    var dynamicsPreset: Int
        get() = prefs.getInt("dynamics_preset", 0)
        set(value) = prefs.edit().putInt("dynamics_preset", value).apply()

    var isLoudnessEnabled: Boolean
        get() = prefs.getBoolean("is_loudness_enabled", false)
        set(value) = prefs.edit().putBoolean("is_loudness_enabled", value).apply()

    var loudnessGain: Int
        get() = prefs.getInt("loudness_gain", 0)
        set(value) = prefs.edit().putInt("loudness_gain", value).apply()

    fun getPlaylistShuffle(playlistId: Long): Boolean {
        return prefs.getBoolean("shuffle_playlist_$playlistId", false)
    }

    fun setPlaylistShuffle(playlistId: Long, value: Boolean) {
        prefs.edit().putBoolean("shuffle_playlist_$playlistId", value).apply()
    }

    private val _fontScale = mutableFloatStateOf(prefs.getFloat("font_scale", 1.0f))
    var fontScale: Float
        get() = _fontScale.floatValue
        set(value) {
            _fontScale.floatValue = value
            prefs.edit().putFloat("font_scale", value).apply()
        }

    private val _fontType = mutableStateOf(prefs.getString("font_type", "quicksand") ?: "quicksand")
    var fontType: String
        get() = _fontType.value
        set(value) {
            _fontType.value = value
            prefs.edit().putString("font_type", value).apply()
        }

    private val _customFontFileName = mutableStateOf(prefs.getString("custom_font_file_name", "") ?: "")
    var customFontFileName: String
        get() = _customFontFileName.value
        set(value) {
            _customFontFileName.value = value
            prefs.edit().putString("custom_font_file_name", value).apply()
        }

    private val fontCache = mutableMapOf<String, FontFamily>()

    fun getCustomFontsDir(): File {
        val dir = File(appContext.filesDir, "fonts")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getImportedFonts(): List<File> {
        val dir = getCustomFontsDir()
        return dir.listFiles { file ->
            file.isFile && (
                file.extension.equals("ttf", ignoreCase = true) ||
                    file.extension.equals("otf", ignoreCase = true) ||
                    file.extension.equals("ttc", ignoreCase = true)
                )
        }?.sortedBy { it.name.lowercase() } ?: emptyList()
    }

    fun deleteImportedFont(fileName: String): Boolean {
        val file = File(getCustomFontsDir(), fileName)
        val deleted = if (file.exists()) file.delete() else false
        fontCache.keys.removeAll { it.startsWith(fileName) }
        if (fontType == "custom" && customFontFileName == fileName) {
            fontType = "quicksand"
            customFontFileName = ""
        }
        return deleted
    }

    fun getFontFamilyForFile(file: File): FontFamily {
        val key = "${file.name}_${file.lastModified()}"
        return fontCache.getOrPut(key) {
            try {
                val typeface = android.graphics.Typeface.createFromFile(file)
                if (typeface != null) {
                    FontFamily(typeface)
                } else {
                    quicksand
                }
            } catch (_: Exception) {
                quicksand
            }
        }
    }

    fun resolveFontFamily(): FontFamily {
        return when (fontType) {
            "system" -> FontFamily.Default
            "sans_serif" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "monospace" -> FontFamily.Monospace
            "cursive" -> FontFamily.Cursive
            "custom" -> {
                if (customFontFileName.isNotEmpty()) {
                    val fontFile = File(getCustomFontsDir(), customFontFileName)
                    if (fontFile.exists() && fontFile.canRead()) {
                        getFontFamilyForFile(fontFile)
                    } else {
                        quicksand
                    }
                } else {
                    quicksand
                }
            }
            else -> quicksand
        }
    }

    companion object {
        private const val KEY_PLAYER_LAYOUT_CONFIG = "player_layout_config_v1"
        private const val KEY_HOME_LAYOUT_CONFIG = "home_layout_config_v1"

        // Claves del motor de widgets V2
        private const val KEY_WIDGET_BG_MODE = "widget_bg_mode"
        private const val KEY_WIDGET_AGSL_STYLE = "widget_agsl_style"
        private const val KEY_WIDGET_AGSL_PLAYBACK = "widget_agsl_playback"
        private const val KEY_WIDGET_ARTWORK_STYLE_V2 = "widget_artwork_style_v2"
        private const val KEY_WIDGET_CORNER_RADIUS_DP = "widget_corner_radius_dp"
        private const val KEY_WIDGET_SHOW_BORDER = "widget_show_border"
        private const val KEY_WIDGET_GLASS_OPACITY = "widget_glass_opacity"
        private const val KEY_WIDGET_TOP_CHIP_MODE = "widget_top_chip_mode"
        private const val KEY_WIDGET_CONTROLS_THEME_MODE = "widget_controls_theme_mode"
        private const val KEY_WIDGET_CUSTOM_PLAY_STYLE = "widget_custom_play_style"
        private const val KEY_WIDGET_CUSTOM_ICONS_FILLED = "widget_custom_icons_filled"
        private const val KEY_WIDGET_QUICK_SLOT_1 = "widget_quick_slot_1"
        private const val KEY_WIDGET_QUICK_SLOT_2 = "widget_quick_slot_2"
        private const val KEY_WIDGET_PROGRESS_STYLE = "widget_progress_style"
        private const val KEY_WIDGET_SHOW_UP_NEXT = "widget_show_up_next"
        private const val KEY_WIDGET_SHOW_EXPANDED_QUEUE = "widget_show_expanded_queue"
        private const val KEY_WIDGET_SMART_IDLE = "widget_smart_idle"
        private const val KEY_WIDGET_LIVE_LYRICS = "widget_live_lyrics"

        const val PHYSICAL_COVER_NONE = 0
        const val PHYSICAL_COVER_VINYL = 1
        const val PHYSICAL_COVER_JEWEL_CASE = 2
        const val PHYSICAL_COVER_CASSETTE = 3

        @Volatile
        private var INSTANCE: SettingsManager? = null

        fun getInstance(context: Context): SettingsManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
