package com.demonlab.lune.ui.customization

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.demonlab.lune.R

enum class CustomizationTab(
    val id: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    GENERAL(
        id = "general",
        labelRes = R.string.general,
        icon = Icons.Default.Tune
    ),
    THEME(
        id = "theme",
        labelRes = R.string.theme,
        icon = Icons.Default.Palette
    ),
    BLUR(
        id = "blur",
        labelRes = R.string.blur,
        icon = Icons.Default.BlurOn
    ),
    FONT(
        id = "font",
        labelRes = R.string.font_customization,
        icon = Icons.Default.TextFields
    );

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
