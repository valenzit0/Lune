package com.demonlab.lune.ui.sharecard

import com.demonlab.lune.tools.Song
import java.util.Locale

enum class ShareCardTemplate(val displayName: String) {
    MINIMAL_POSTER("Póster"),
    LYRIC_QUOTE("Letra"),
    VINYL_CARD("Vinilo"),
    AUDIOPHILE_SPEC("Hi-Fi")
}

enum class ShareCardAspectRatio(
    val displayName: String,
    val ratio: Float,
    val widthPx: Int,
    val heightPx: Int
) {
    STORY_9_16("9:16", 9f / 16f, 1080, 1920),
    PORTRAIT_4_5("4:5", 4f / 5f, 1080, 1350),
    SQUARE_1_1("1:1", 1f, 1080, 1080)
}

enum class ShareCardTheme(val displayName: String) {
    COVER_GRADIENT("Carátula"),
    DARK_AMOLED("Oscuro"),
    LIGHT_PAPER("Papel"),
    VAPOR_NOIR("Noir")
}

data class ShareCardState(
    val song: Song,
    val template: ShareCardTemplate = ShareCardTemplate.MINIMAL_POSTER,
    val aspectRatio: ShareCardAspectRatio = ShareCardAspectRatio.STORY_9_16,
    val theme: ShareCardTheme = ShareCardTheme.COVER_GRADIENT,
    val lyricQuote: String = "",
    val showTechSpecs: Boolean = true,
    val showWatermark: Boolean = true,
    val runtimeSampleRate: Int? = null,
    val runtimeBitDepth: Int? = null,
    val runtimeBitrate: Int? = null
) {
    fun buildTechSpecsLabel(): String {
        val format = song.format.uppercase().ifBlank {
            song.path.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
        }
        val sr = runtimeSampleRate ?: song.sampleRate
        val bd = runtimeBitDepth ?: song.bitDepth
        val br = runtimeBitrate ?: song.bitrate

        val parts = mutableListOf(format)
        if (bd != null && bd > 0) parts.add("${bd}-bit")
        if (sr != null && sr > 0) {
            val khz = if (sr % 1000 == 0) "${sr / 1000} kHz" else String.format(Locale.US, "%.1f kHz", sr / 1000f)
            parts.add(khz)
        } else if (br != null && br > 0) {
            parts.add("${br / 1000} kbps")
        }
        return parts.joinToString(" • ")
    }

    fun audioTierBadge(): String? {
        val sr = runtimeSampleRate ?: song.sampleRate ?: 0
        val bd = runtimeBitDepth ?: song.bitDepth ?: 0
        val br = runtimeBitrate ?: song.bitrate ?: 0
        val fmt = song.format.uppercase()
        return when {
            song.isHiRes || (sr >= 48000 && bd >= 24) || sr >= 88200 -> "HI-RES"
            song.isHiFi || fmt in listOf("FLAC", "WAV", "ALAC", "APE", "AIFF", "WV") || br > 320000 -> "HI-FI"
            br >= 256000 -> "HQ"
            else -> null
        }
    }
}
