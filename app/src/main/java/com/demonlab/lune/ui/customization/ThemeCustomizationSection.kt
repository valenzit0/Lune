package com.demonlab.lune.ui.customization

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.demonlab.lune.R
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.ui.activities.SectionPosition
import com.demonlab.lune.ui.activities.SettingsPreferenceItem
import com.demonlab.lune.ui.activities.SettingsSection
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.utils.bounceClick

@Composable
fun ThemeCustomizationSection(
    settingsManager: SettingsManager,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    themeMode: Int,
    useCustomColors: Boolean,
    customColorPalette: Int,
    useAmoledPitchBlack: Boolean,
    onThemeModeChanged: (Int) -> Unit,
    onCustomColorsChanged: (Boolean) -> Unit,
    onColorPaletteChanged: (Int) -> Unit,
    onAmoledChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // 1. Modo del Tema (Auto / Claro / Oscuro)
        SettingsSection(title = stringResource(R.string.theme_mode_title)) {
            val options = listOf(
                Triple(0, stringResource(R.string.theme_auto), Icons.Outlined.BrightnessAuto),
                Triple(1, stringResource(R.string.theme_light), Icons.Default.LightMode),
                Triple(2, stringResource(R.string.theme_dark), Icons.Default.DarkMode)
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                shape = RoundedCornerShape(28.dp),
                color = if (hasBlurBackground) {
                    if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    options.forEach { (mode, label, icon) ->
                        val isSelected = themeMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick()
                                .clickable {
                                    settingsManager.themeMode = mode
                                    onThemeModeChanged(mode)
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) {
                                if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
                            } else {
                                if (hasBlurBackground) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) {
                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                } else {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 16.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                    } else {
                                        if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Modo AMOLED (Negro Puro)
        SettingsSection(title = stringResource(R.string.amoled_pitch_black)) {
            SettingsPreferenceItem(
                headlineText = stringResource(R.string.amoled_pitch_black),
                supportingText = stringResource(R.string.amoled_pitch_black_desc),
                icon = Icons.Default.DarkMode,
                position = SectionPosition.SINGLE,
                trailingContent = {
                    BouncySwitch(
                        checked = useAmoledPitchBlack,
                        onCheckedChange = onAmoledChanged,
                        thumbContent = {
                            Icon(
                                imageVector = if (useAmoledPitchBlack) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Paleta de colores personalizados
        SettingsSection(title = stringResource(R.string.color_palette)) {
            val position = if (useCustomColors) SectionPosition.FIRST else SectionPosition.SINGLE
            SettingsPreferenceItem(
                headlineText = stringResource(R.string.use_custom_colors),
                supportingText = stringResource(R.string.use_custom_colors_desc),
                icon = Icons.Default.Palette,
                position = position,
                trailingContent = {
                    BouncySwitch(
                        checked = useCustomColors,
                        onCheckedChange = onCustomColorsChanged,
                        thumbContent = {
                            Icon(
                                imageVector = if (useCustomColors) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            AnimatedVisibility(
                visible = useCustomColors,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp)
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp, topStart = 4.dp, topEnd = 4.dp)),
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp, topStart = 4.dp, topEnd = 4.dp),
                    color = if (hasBlurBackground) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val palettes = listOf(
                                0 to Color(0xFF6650a4),
                                1 to Color(0xFFB04B38),
                                2 to Color(0xFF386B52),
                                3 to Color(0xFF2E6580),
                                4 to Color(0xFF6E568F),
                                5 to Color(0xFF7F5700),
                                6 to (if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFF141316))
                            )
                            palettes.forEach { (index, color) ->
                                val isSelected = customColorPalette == index
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .bounceClick()
                                        .clickable { onColorPaletteChanged(index) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = color,
                                        modifier = Modifier.fillMaxSize(),
                                        border = if (isSelected) BorderStroke(
                                            3.dp,
                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                        ) else if (index == 6) BorderStroke(
                                            1.5.dp,
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.45f)
                                            else (if (isDarkTheme) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.20f))
                                        ) else null
                                    ) {
                                        if (isSelected) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Icon(
                                                    Icons.Default.Brush,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}
