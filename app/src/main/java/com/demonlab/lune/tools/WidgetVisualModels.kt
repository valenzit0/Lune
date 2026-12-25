package com.demonlab.lune.tools

import android.graphics.Bitmap
import androidx.annotation.ColorInt

enum class WidgetBackgroundMode(val key: String) {
    BLURRED_ARTWORK("blurred"),
    SOLID("solid"),
    DYNAMIC_PALETTE("dynamic"),
    GLASS("glass"),
    AGSL_SHADER("agsl");

    companion object {
        fun fromKey(key: String?): WidgetBackgroundMode =
            entries.firstOrNull { it.key == key } ?: BLURRED_ARTWORK
    }
}

enum class WidgetAgslStyle(val key: String) {
    CLASSIC("classic"),
    MESH_FLUID("mesh_fluid"),
    FROSTED_GRAIN("frosted_grain"),
    REACTIVE_AURORA("reactive_aurora");

    companion object {
        fun fromKey(key: String?): WidgetAgslStyle =
            entries.firstOrNull { it.key == key } ?: MESH_FLUID
    }
}

enum class WidgetAgslPlaybackMode(val key: String) {
    STATIC_PER_SONG("static"),
    ANIMATED_LOOP("animated");

    companion object {
        fun fromKey(key: String?): WidgetAgslPlaybackMode =
            entries.firstOrNull { it.key == key } ?: STATIC_PER_SONG
    }
}

enum class WidgetArtworkStyle(val key: String) {
    SQUARE("square"),
    CIRCLE("circle"),
    VINYL("vinyl"),
    SLEEVE_VINYL("sleeve_vinyl"),
    CD_CASE("cd_case");

    companion object {
        fun fromKey(key: String?): WidgetArtworkStyle =
            entries.firstOrNull { it.key == key } ?: SQUARE
    }
}

enum class WidgetTopChipMode(val key: String) {
    AUDIO_OUTPUT("output"),
    AUDIO_QUALITY("quality"),
    BOTH("both"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): WidgetTopChipMode =
            entries.firstOrNull { it.key == key } ?: AUDIO_OUTPUT
    }
}

enum class WidgetControlsThemeMode(val key: String) {
    SYNC_WITH_PLAYER("sync"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): WidgetControlsThemeMode =
            entries.firstOrNull { it.key == key } ?: SYNC_WITH_PLAYER
    }
}

enum class WidgetQuickSlotAction(val key: String) {
    NONE("none"),
    FAVORITE("favorite"),
    SHUFFLE("shuffle"),
    REPEAT("repeat"),
    EQUALIZER("equalizer");

    companion object {
        fun fromKey(key: String?): WidgetQuickSlotAction =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class WidgetProgressStyle(val key: String) {
    NONE("none"),
    LINE("line"),
    WAVE("wave");

    companion object {
        fun fromKey(key: String?): WidgetProgressStyle =
            entries.firstOrNull { it.key == key } ?: LINE
    }
}

/**
 * Snapshot inmutable de la configuración visual del widget.
 * Se reutiliza como clave de caché y para la vista previa 1:1 en Compose.
 */
data class WidgetRenderConfig(
    val backgroundMode: WidgetBackgroundMode,
    val agslStyle: WidgetAgslStyle,
    val agslPlaybackMode: WidgetAgslPlaybackMode,
    val artworkStyle: WidgetArtworkStyle,
    val cornerRadiusDp: Float,
    val showBorder: Boolean,
    val glassOpacity: Float,
    @ColorInt val solidBackgroundColor: Int,
    val isDarkTheme: Boolean,
    val topChipMode: WidgetTopChipMode,
    val controlsThemeMode: WidgetControlsThemeMode,
    val customPlayButtonStyle: Int, // 1, 2 o 3
    val customIconsFilled: Boolean,
    val quickSlot1: WidgetQuickSlotAction,
    val quickSlot2: WidgetQuickSlotAction,
    val progressStyle: WidgetProgressStyle,
    val showUpNextLine: Boolean,
    val showExpandedQueue: Boolean,
    val smartIdleMode: Boolean,
    val liveLyricsEnabled: Boolean
)

/**
 * Paleta derivada de la carátula + colores de alto contraste ya calculados.
 */
data class WidgetPalette(
    @ColorInt val dominant: Int,
    @ColorInt val vibrant: Int,
    @ColorInt val muted: Int,
    @ColorInt val deep: Int,
    val focalX: Float,
    val focalY: Float,
    val isLightSurface: Boolean,
    @ColorInt val primaryText: Int,
    @ColorInt val secondaryText: Int,
    @ColorInt val accent: Int,
    @ColorInt val chipBackground: Int,
    @ColorInt val borderColor: Int
)

/**
 * Resultado del motor de fondos: 1 Bitmap nítido o bucle compacto para ViewFlipper.
 */
sealed class WidgetRenderedBackground {
    data class StaticBitmap(
        val bitmap: Bitmap,
        val palette: WidgetPalette
    ) : WidgetRenderedBackground()

    data class AnimatedFrames(
        val frames: List<Bitmap>,
        val frameIntervalMs: Int,
        val palette: WidgetPalette
    ) : WidgetRenderedBackground()
}
