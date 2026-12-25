package com.demonlab.lune.ui.customization

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.demonlab.lune.R
import com.demonlab.lune.tools.AppIconManager
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.ui.activities.GestureCustomizationActivity
import com.demonlab.lune.ui.activities.PlayerCustomizationActivity
import com.demonlab.lune.ui.activities.SectionPosition
import com.demonlab.lune.ui.activities.SettingsPreferenceItem
import com.demonlab.lune.ui.activities.SettingsSection
import com.demonlab.lune.ui.activities.WidgetCustomizationActivity
import com.demonlab.lune.ui.components.AppBlurBackdrop
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.components.rememberBlurSheetColors
import com.demonlab.lune.ui.utils.bounceClick

@Composable
fun GeneralCustomizationSection(
    settingsManager: SettingsManager,
    currentSong: Song?,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    isHapticVibrationEnabled: Boolean,
    isCinematicEnabled: Boolean,
    onHapticChanged: (Boolean) -> Unit,
    onCinematicChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current

    var showAppIconDialog by remember { mutableStateOf(false) }
    var appIconKey by remember { mutableStateOf(AppIconManager.getCurrentIcon(context)) }
    var showCustomTitleDialog by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf(settingsManager.customTitle) }
    var showBitrateSheet by remember { mutableStateOf(false) }
    var isSectionCustomizationEnabled by remember { mutableStateOf(settingsManager.isSectionCustomizationEnabled) }
    var hiddenSectionTabs by remember { mutableStateOf(settingsManager.hiddenSectionTabs) }
    var showAiSection by remember { mutableStateOf(settingsManager.showAiSection) }
    var isCrossfadeCustomDuration by remember { mutableStateOf(settingsManager.isCrossfadeCustomDuration) }
    var crossfadeDurationSeconds by remember { mutableIntStateOf(settingsManager.crossfadeDurationSeconds) }
    var seamlessLooping by remember { mutableStateOf(settingsManager.seamlessLooping) }
    var isScrollToTopEnabled by remember { mutableStateOf(settingsManager.isScrollToTopEnabled) }
    var useQuickPlayer by remember { mutableStateOf(settingsManager.useQuickPlayer) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // 1. General (Identidad y navegación)
        SettingsSection(title = stringResource(R.string.general)) {
            SettingsPreferenceItem(
                headlineText = stringResource(R.string.app_icon_title),
                supportingText = when (appIconKey) {
                    AppIconManager.ICON_DYNAMIC -> stringResource(R.string.app_icon_dynamic)
                    AppIconManager.ICON_MONO_WHITE -> stringResource(R.string.app_icon_mono_white)
                    AppIconManager.ICON_MONO_BLACK -> stringResource(R.string.app_icon_mono_black)
                    else -> stringResource(R.string.app_icon_default)
                },
                icon = Icons.Default.Apps,
                position = SectionPosition.FIRST,
                onClick = { showAppIconDialog = true }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.custom_title),
                supportingText = if (customTitle.isEmpty()) "Lune" else customTitle,
                icon = Icons.Default.Edit,
                position = SectionPosition.MIDDLE,
                onClick = { showCustomTitleDialog = true }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.section_customization),
                supportingText = stringResource(R.string.section_customization_desc),
                icon = Icons.Default.ViewAgenda,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = isSectionCustomizationEnabled,
                        onCheckedChange = { enabled ->
                            isSectionCustomizationEnabled = enabled
                            settingsManager.isSectionCustomizationEnabled = enabled
                            if (!enabled) {
                                hiddenSectionTabs = emptySet()
                                settingsManager.hiddenSectionTabs = emptySet()
                            }
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (isSectionCustomizationEnabled) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            AnimatedVisibility(
                visible = isSectionCustomizationEnabled,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    shape = RoundedCornerShape(4.dp),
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
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val sectionItems = listOf(
                            "ALL" to Icons.Default.LibraryMusic,
                            "FAVORITES" to Icons.Default.Favorite,
                            "PLAYLISTS" to Icons.AutoMirrored.Filled.QueueMusic,
                            "ALBUMS" to Icons.Default.Album,
                            "ARTISTS" to Icons.Default.Person,
                            "GENRES" to Icons.Default.Category,
                            "FOLDERS" to Icons.Default.Folder
                        )

                        sectionItems.forEach { (key, icon) ->
                            val isActive = key !in hiddenSectionTabs
                            Surface(
                                onClick = {
                                    val newHidden = hiddenSectionTabs.toMutableSet()
                                    if (isActive) newHidden.add(key) else newHidden.remove(key)
                                    hiddenSectionTabs = newHidden
                                    settingsManager.hiddenSectionTabs = newHidden
                                },
                                shape = CircleShape,
                                color = if (isActive) {
                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                } else {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.secondaryContainer
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .bounceClick()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (isActive) {
                                            if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.show_ai_section),
                supportingText = stringResource(R.string.show_ai_section_desc),
                icon = Icons.Default.AutoAwesome,
                position = SectionPosition.LAST,
                trailingContent = {
                    BouncySwitch(
                        checked = showAiSection,
                        onCheckedChange = { enabled ->
                            showAiSection = enabled
                            settingsManager.showAiSection = enabled
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (showAiSection) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Reproductor multimedia
        SettingsSection(title = stringResource(R.string.media_player)) {
            SettingsPreferenceItem(
                headlineText = stringResource(R.string.haptic_vibration),
                supportingText = stringResource(R.string.haptic_vibration_desc),
                icon = Icons.Default.PhoneAndroid,
                position = SectionPosition.FIRST,
                trailingContent = {
                    BouncySwitch(
                        checked = isHapticVibrationEnabled,
                        onCheckedChange = onHapticChanged,
                        thumbContent = {
                            Icon(
                                imageVector = if (isHapticVibrationEnabled) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.song_info),
                supportingText = stringResource(R.string.song_info_desc),
                icon = Icons.Default.MusicNote,
                position = SectionPosition.MIDDLE,
                onClick = { showBitrateSheet = true }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.cinematic_player),
                supportingText = stringResource(R.string.cinematic_player_desc),
                icon = Icons.Default.AutoAwesome,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = isCinematicEnabled,
                        onCheckedChange = onCinematicChanged,
                        thumbContent = {
                            Icon(
                                imageVector = if (isCinematicEnabled) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.quick_player),
                supportingText = stringResource(R.string.use_quick_player_desc),
                icon = Icons.Default.Speed,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = useQuickPlayer,
                        onCheckedChange = {
                            useQuickPlayer = it
                            settingsManager.useQuickPlayer = it
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (useQuickPlayer) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.player_customization),
                supportingText = stringResource(R.string.player_customization_desc),
                icon = Icons.Default.Tune,
                position = SectionPosition.LAST,
                onClick = {
                    context.startActivity(Intent(context, PlayerCustomizationActivity::class.java))
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 3. Otros ajustes y módulos (Widget / Gestos se integrarán en Tanda 2)
        SettingsSection(title = stringResource(R.string.other)) {
            SettingsPreferenceItem(
                headlineText = stringResource(R.string.widget_customization),
                supportingText = stringResource(R.string.widget_customization_desc),
                icon = Icons.Default.Widgets,
                position = SectionPosition.FIRST,
                onClick = {
                    context.startActivity(Intent(context, WidgetCustomizationActivity::class.java))
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.gesture),
                supportingText = stringResource(R.string.gesture_desc),
                icon = Icons.Default.Gesture,
                position = SectionPosition.MIDDLE,
                onClick = {
                    context.startActivity(Intent(context, GestureCustomizationActivity::class.java))
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.crossfade_time),
                supportingText = stringResource(R.string.crossfade_time_desc),
                icon = Icons.Default.Tune,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = isCrossfadeCustomDuration,
                        onCheckedChange = {
                            isCrossfadeCustomDuration = it
                            settingsManager.isCrossfadeCustomDuration = it
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (isCrossfadeCustomDuration) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            AnimatedVisibility(
                visible = isCrossfadeCustomDuration,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = if (hasBlurBackground) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "${crossfadeDurationSeconds}s",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = crossfadeDurationSeconds.toFloat(),
                            onValueChange = {
                                crossfadeDurationSeconds = it.toInt()
                                settingsManager.crossfadeDurationSeconds = it.toInt()
                            },
                            valueRange = 1f..12f,
                            steps = 10,
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                activeTrackColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                                activeTickColor = if (hasBlurBackground) Color.Black.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onPrimary,
                                inactiveTickColor = if (hasBlurBackground) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "1s",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "12s",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.seamless_looping),
                supportingText = stringResource(R.string.seamless_looping_desc),
                icon = Icons.Default.AllInclusive,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = seamlessLooping,
                        onCheckedChange = {
                            seamlessLooping = it
                            settingsManager.seamlessLooping = it
                            PlaybackManager.getInstance(context).updateLoopingState()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (seamlessLooping) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = stringResource(R.string.scroll_to_top_button),
                supportingText = stringResource(R.string.scroll_to_top_button_desc),
                icon = Icons.Default.KeyboardArrowUp,
                position = SectionPosition.LAST,
                trailingContent = {
                    BouncySwitch(
                        checked = isScrollToTopEnabled,
                        onCheckedChange = {
                            isScrollToTopEnabled = it
                            settingsManager.isScrollToTopEnabled = it
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (isScrollToTopEnabled) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    // Diálogo: Título personalizado
    if (showCustomTitleDialog) {
        var tempTitle by remember { mutableStateOf(customTitle) }
        AlertDialog(
            onDismissRequest = { showCustomTitleDialog = false },
            containerColor = if (hasBlurBackground) {
                if (isDarkTheme) Color(0xFF1E1E1E).copy(alpha = 0.95f) else Color(0xFFF5F5F5).copy(alpha = 0.95f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            title = {
                Text(
                    stringResource(R.string.custom_title),
                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = tempTitle,
                    onValueChange = { tempTitle = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = if (hasBlurBackground) Color.White.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                        focusedLabelColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    trailingIcon = {
                        IconButton(onClick = { tempTitle = "" }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.restore_default_title),
                                tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    customTitle = tempTitle
                    settingsManager.customTitle = tempTitle
                    showCustomTitleDialog = false
                }) {
                    Text(
                        stringResource(R.string.ok),
                        color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTitleDialog = false }) {
                    Text(
                        stringResource(R.string.cancel),
                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            shape = RoundedCornerShape(28.dp)
        )
    }

    // Diálogo: Selector de ícono de la app
    if (showAppIconDialog) {
        AppIconDialog(
            currentIcon = appIconKey,
            currentSong = currentSong,
            onDismiss = { showAppIconDialog = false },
            onSelectIcon = { newIcon ->
                appIconKey = newIcon
                AppIconManager.applyAppIcon(context, newIcon)
                showAppIconDialog = false
                Toast.makeText(context, context.getString(R.string.app_icon_applied), Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Diálogo: Ubicación de bitrate / info de canción
    if (showBitrateSheet) {
        var tempOnList by remember { mutableStateOf(settingsManager.isBitrateOnList) }
        var tempOnPlayer by remember { mutableStateOf(settingsManager.isBitrateOnPlayer) }
        AlertDialog(
            onDismissRequest = { showBitrateSheet = false },
            containerColor = if (hasBlurBackground) {
                if (isDarkTheme) Color(0xFF1E1E1E).copy(alpha = 0.95f) else Color(0xFFF5F5F5).copy(alpha = 0.95f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            title = {
                Text(
                    stringResource(R.string.song_info),
                    fontWeight = FontWeight.Bold,
                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { tempOnList = !tempOnList }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = tempOnList,
                            onCheckedChange = { tempOnList = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                checkmarkColor = if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary,
                                uncheckedColor = if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.show_in_song_list),
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { tempOnPlayer = !tempOnPlayer }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = tempOnPlayer,
                            onCheckedChange = { tempOnPlayer = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                checkmarkColor = if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary,
                                uncheckedColor = if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.show_in_full_player),
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsManager.isBitrateOnList = tempOnList
                        settingsManager.isBitrateOnPlayer = tempOnPlayer
                        showBitrateSheet = false
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                        contentColor = if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showBitrateSheet = false },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasBlurBackground) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            shape = RoundedCornerShape(28.dp)
        )
    }
}

@Composable
fun AppIconDialog(
    currentIcon: String,
    currentSong: Song? = null,
    onDismiss: () -> Unit,
    onSelectIcon: (String) -> Unit
) {
    val blurColors = rememberBlurSheetColors(currentSong)
    var selectedIconKey by remember { mutableStateOf(currentIcon) }

    val iconOptions = listOf(
        IconOptionData(
            key = AppIconManager.ICON_DEFAULT,
            nameRes = R.string.app_icon_default,
            msgRes = R.string.app_icon_msg_default,
            bgColor = Color(0xFF554492),
            fgDrawableRes = R.drawable.ic_launcher_foreground,
            accentColor = Color(0xFF8E7CE6)
        ),
        IconOptionData(
            key = AppIconManager.ICON_DYNAMIC,
            nameRes = R.string.app_icon_dynamic,
            msgRes = R.string.app_icon_msg_dynamic,
            bgColor = if (blurColors.hasBlur) blurColors.primaryTint else MaterialTheme.colorScheme.primary,
            fgDrawableRes = R.drawable.ic_launcher_dynamic_foreground,
            accentColor = blurColors.primaryTint
        ),
        IconOptionData(
            key = AppIconManager.ICON_MONO_WHITE,
            nameRes = R.string.app_icon_mono_white,
            msgRes = R.string.app_icon_msg_mono_white,
            bgColor = Color.White,
            fgDrawableRes = R.drawable.ic_launcher_mono_white_foreground,
            accentColor = Color(0xFF78909C)
        ),
        IconOptionData(
            key = AppIconManager.ICON_MONO_BLACK,
            nameRes = R.string.app_icon_mono_black,
            msgRes = R.string.app_icon_msg_mono_black,
            bgColor = Color(0xFF141416),
            fgDrawableRes = R.drawable.ic_launcher_mono_black_foreground,
            accentColor = Color(0xFFB0BEC5)
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AppBlurBackdrop(
            hasBlurBackground = blurColors.hasBlur,
            isDarkTheme = blurColors.isDark,
            currentSong = currentSong,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(28.dp),
            isSheet = true
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (blurColors.hasBlur) blurColors.primaryTint.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = blurColors.primaryTint,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.app_icon_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = blurColors.textColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.app_icon_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = blurColors.textSecondaryColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    val chunked = iconOptions.chunked(2)
                    chunked.forEachIndexed { rowIndex, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowItems.forEach { item ->
                                val isSelected = selectedIconKey == item.key
                                val scale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.08f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "iconScale_${item.key}"
                                )

                                Surface(
                                    onClick = { selectedIconKey = item.key },
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isSelected) {
                                        if (blurColors.hasBlur) blurColors.primaryTint.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        blurColors.itemContainerColor
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .bounceClick()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp, horizontal = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = item.bgColor,
                                                shadowElevation = if (isSelected) 6.dp else 2.dp,
                                                border = if (item.key == AppIconManager.ICON_MONO_WHITE) {
                                                    BorderStroke(1.dp, if (blurColors.isDark) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.12f))
                                                } else null,
                                                modifier = Modifier.size(64.dp)
                                            ) {
                                                Image(
                                                    painter = painterResource(item.fgDrawableRes),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            val checkmarkScale by animateFloatAsState(
                                                targetValue = if (isSelected) 1f else 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                ),
                                                label = "checkmarkScale_${item.key}"
                                            )

                                            if (checkmarkScale > 0.01f) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = blurColors.primaryTint,
                                                    modifier = Modifier
                                                        .offset(x = 6.dp, y = (-6).dp)
                                                        .size(22.dp)
                                                        .graphicsLayer {
                                                            scaleX = checkmarkScale
                                                            scaleY = checkmarkScale
                                                            alpha = checkmarkScale.coerceIn(0f, 1f)
                                                        }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = if (blurColors.isDark) Color.Black else Color.White,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Text(
                                            text = stringResource(item.nameRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) blurColors.primaryTint else blurColors.textColor,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                        if (rowIndex < chunked.size - 1) {
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    AnimatedContent(
                        targetState = selectedIconKey,
                        transitionSpec = {
                            (slideInVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) { it / 3 } + fadeIn(tween(220)))
                                .togetherWith(slideOutVertically { -it / 3 } + fadeOut(tween(140)))
                        },
                        label = "funnyMessageTransition"
                    ) { key ->
                        val currentOption = iconOptions.firstOrNull { it.key == key } ?: iconOptions.first()
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = blurColors.itemContainerColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = currentOption.accentColor.copy(alpha = 0.16f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = currentOption.accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(currentOption.msgRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = blurColors.textColor,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.bounceClick()
                        ) {
                            Text(stringResource(R.string.cancel), color = blurColors.textSecondaryColor)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val confirmBtnColor = if (blurColors.hasBlur) blurColors.primaryTint else MaterialTheme.colorScheme.primary
                        val confirmTextColor = if (blurColors.hasBlur && blurColors.isDark) Color.Black else Color.White

                        Button(
                            onClick = { onSelectIcon(selectedIconKey) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = confirmBtnColor,
                                contentColor = confirmTextColor
                            ),
                            modifier = Modifier.bounceClick()
                        ) {
                            Text(
                                text = stringResource(R.string.save),
                                fontWeight = FontWeight.SemiBold,
                                color = confirmTextColor
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class IconOptionData(
    val key: String,
    val nameRes: Int,
    val msgRes: Int,
    val bgColor: Color,
    val fgDrawableRes: Int,
    val accentColor: Color
)
