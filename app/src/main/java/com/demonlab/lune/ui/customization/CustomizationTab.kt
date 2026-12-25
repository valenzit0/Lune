package com.demonlab.lune.ui.customization

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.graphics.vector.ImageVector
import com.demonlab.lune.R

enum class CustomizationTab(
    val id: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val shortLabel: String? = null
) {
    GENERAL("general", R.string.general, Icons.Default.Tune),
    THEME("theme", R.string.theme, Icons.Default.Palette),
    PLAYER("player", R.string.player_customization, Icons.Default.Album, shortLabel = "Reproductor"),
    BLUR("blur", R.string.blur, Icons.Default.BlurOn),
    FONT("font", R.string.font_customization, Icons.Default.FontDownload),
    WIDGETS("widgets", R.string.widget_customization, Icons.Default.Widgets, shortLabel = "Widgets");

    companion object {
        fun fromId(id: String?): CustomizationTab {
            return entries.firstOrNull { it.id == id } ?: GENERAL
        }
    }
}

data class CustomizationSearchItem(
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val targetTab: CustomizationTab? = null,
    val externalAction: (() -> Unit)? = null
)
