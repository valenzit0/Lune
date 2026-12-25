@file:OptIn(ExperimentalLayoutApi::class)

package com.demonlab.lune.ui.customization

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.demonlab.lune.R
import com.demonlab.lune.tools.*
import com.demonlab.lune.ui.activities.SectionPosition
import com.demonlab.lune.ui.activities.SettingsPreferenceItem
import com.demonlab.lune.ui.activities.SettingsSection
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.utils.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class WidgetPreviewPreset(val label: String) {
    STANDARD_4X2("4×2"),
    EXPANDED_4X4("4×4"),
    COMPACT_2X2("2×2"),
    IDLE("Sin música")
}

private val LightSolidPresets = listOf(
    0xFFFFFFFF.toInt(),
    0xFFF4F1EA.toInt(),
    0xFFEBF2FA.toInt(),
    0xFFF3ECF8.toInt(),
    0xFFEAF6EE.toInt(),
    0xFFFCEEEB.toInt()
)

private val DarkSolidPresets = listOf(
    0xFF1E1E24.toInt(),
    0xFF000000.toInt(),
    0xFF121826.toInt(),
    0xFF1F1629.toInt(),
    0xFF12211B.toInt(),
    0xFF28181A.toInt()
)

@Composable
fun WidgetCustomizationSection(
    settingsManager: SettingsManager,
    currentSong: Song?,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val useBlurStyle = hasBlurBackground && currentSong != null

    // Estados reactivos directos desde SettingsManager
    val backgroundMode = settingsManager.widgetBackgroundMode
    val agslStyle = settingsManager.widgetAgslStyle
    val agslPlaybackMode = settingsManager.widgetAgslPlaybackMode
    val artworkStyle = settingsManager.widgetArtworkStyleV2
    val cornerRadiusDp = settingsManager.widgetCornerRadiusDp
    val showBorder = settingsManager.widgetShowBorder
    val glassOpacity = settingsManager.widgetGlassOpacity
    val backgroundBlur = settingsManager.widgetBackgroundBlur
    val backgroundDarkness = settingsManager.widgetBackgroundDarkness
    val lightSolidColor = settingsManager.widgetLightBackgroundColor
    val darkSolidColor = settingsManager.widgetDarkBackgroundColor
    val topChipMode = settingsManager.widgetTopChipMode
    val controlsThemeMode = settingsManager.widgetControlsThemeMode
    val customPlayStyle = settingsManager.widgetCustomPlayButtonStyle
    val customIconsFilled = settingsManager.widgetCustomIconsFilled
    val quickSlot1 = settingsManager.widgetQuickSlot1
    val quickSlot2 = settingsManager.widgetQuickSlot2
    val progressStyle = settingsManager.widgetProgressStyle
    val showUpNext = settingsManager.widgetShowUpNext
    val showExpandedQueue = settingsManager.widgetShowExpandedQueue
    val smartIdleMode = settingsManager.widgetSmartIdleMode
    val liveLyricsEnabled = settingsManager.widgetLiveLyricsEnabled

    val isBlurBg = backgroundMode == WidgetBackgroundMode.BLURRED_ARTWORK
    val isSolidBg = backgroundMode == WidgetBackgroundMode.SOLID
    val isGlassBg = backgroundMode.name.contains("GLASS", ignoreCase = true) ||
        backgroundMode.key.contains("glass", ignoreCase = true)
    val isAgslBg = backgroundMode.name.contains("AGSL", ignoreCase = true) ||
        backgroundMode.key.contains("agsl", ignoreCase = true) ||
        backgroundMode.name.contains("SHADER", ignoreCase = true)

    var previewIsNight by remember {
        mutableStateOf(
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        )
    }
    var previewPreset by remember { mutableStateOf(WidgetPreviewPreset.STANDARD_4X2) }

    fun notifyWidgetUpdate() {
        LuneWidgetProvider.requestFullUpdate(
            context = context,
            invalidateCaches = true
        )
        try {
            val serviceIntent = Intent(context, MusicService::class.java).apply {
                action = MusicService.ACTION_UPDATE_WIDGET
            }
            context.startService(serviceIntent)
        } catch (_: Exception) {
        }
    }

    // Carátula real para la vista previa 1:1
    var previewRawArt by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(currentSong?.id, currentSong?.coverUrl) {
        previewRawArt = withContext(Dispatchers.IO) {
            if (currentSong != null) {
                LuneWidgetProvider.fetchAlbumArt(context, currentSong)
            } else {
                null
            } ?: drawableToBitmap(context, R.drawable.ic_launcher_foreground, 256)
        }
    }

    val renderConfig = remember(
        previewIsNight,
        backgroundMode,
        agslStyle,
        agslPlaybackMode,
        artworkStyle,
        cornerRadiusDp,
        showBorder,
        glassOpacity,
        lightSolidColor,
        darkSolidColor,
        topChipMode,
        controlsThemeMode,
        customPlayStyle,
        customIconsFilled,
        quickSlot1,
        quickSlot2,
        progressStyle,
        showUpNext,
        showExpandedQueue,
        smartIdleMode,
        liveLyricsEnabled
    ) {
        settingsManager.buildWidgetRenderConfig(previewIsNight)
    }

    val previewHeightDp = when (previewPreset) {
        WidgetPreviewPreset.STANDARD_4X2 -> 148.dp
        WidgetPreviewPreset.EXPANDED_4X4 -> 252.dp
        WidgetPreviewPreset.COMPACT_2X2 -> 178.dp
        WidgetPreviewPreset.IDLE -> 132.dp
    }

    // Renderizado real con WidgetRenderEngine en hilo de fondo
    var renderedBg by remember { mutableStateOf<WidgetRenderedBackground?>(null) }
    var renderedArt by remember { mutableStateOf<Bitmap?>(null) }
    var renderedBorder by remember { mutableStateOf<Bitmap?>(null) }
    var renderedProgress by remember { mutableStateOf<Bitmap?>(null) }
    var agslFrameIdx by remember { mutableIntStateOf(0) }
    var wavePhase by remember { mutableFloatStateOf(0f) }

    val bgMediaKey = remember(
        currentSong?.id,
        previewPreset,
        previewIsNight,
        backgroundBlur,
        backgroundDarkness,
        lightSolidColor,
        darkSolidColor,
        glassOpacity,
        cornerRadiusDp,
        showBorder
    ) {
        "prev_${currentSong?.id ?: 0}_${previewPreset.name}_${previewIsNight}_${backgroundBlur}_${(backgroundDarkness * 100).toInt()}_${lightSolidColor}_${darkSolidColor}_${(glassOpacity * 100).toInt()}_${cornerRadiusDp.toInt()}_$showBorder"
    }

    LaunchedEffect(renderConfig, previewRawArt, bgMediaKey, previewPreset) {
        val targetW = with(density) { (if (previewPreset == WidgetPreviewPreset.COMPACT_2X2) 190.dp else 330.dp).roundToPx() }
        val targetH = with(density) { previewHeightDp.roundToPx() }
        val artHeight = with(density) { (if (previewPreset == WidgetPreviewPreset.COMPACT_2X2) 74.dp else 94.dp).roundToPx() }

        val (bg, art, border) = withContext(Dispatchers.Default) {
            val computedBg = WidgetRenderEngine.renderBackground(
                context = context,
                mediaKey = bgMediaKey,
                artwork = if (previewPreset == WidgetPreviewPreset.IDLE) null else previewRawArt,
                config = renderConfig,
                targetWidthPx = targetW,
                targetHeightPx = targetH
            )
            val palette = when (computedBg) {
                is WidgetRenderedBackground.StaticBitmap -> computedBg.palette
                is WidgetRenderedBackground.AnimatedFrames -> computedBg.palette
            }
            val computedArt = if (previewPreset == WidgetPreviewPreset.IDLE) {
                null
            } else {
                WidgetRenderEngine.renderArtwork(
                    context = context,
                    mediaKey = "prev_art_${currentSong?.id ?: 0}_${artworkStyle.key}_${palette.accent}",
                    artwork = previewRawArt,
                    style = artworkStyle,
                    accentColor = palette.accent,
                    heightPx = artHeight
                )
            }
            val computedBorder = if (computedBg is WidgetRenderedBackground.AnimatedFrames && renderConfig.showBorder) {
                WidgetRenderEngine.renderBorderOverlay(
                    context = context,
                    widthPx = targetW,
                    heightPx = targetH,
                    cornerRadiusDp = renderConfig.cornerRadiusDp,
                    borderColor = palette.borderColor
                )
            } else {
                null
            }
            Triple(computedBg, computedArt, computedBorder)
        }
        renderedBg = bg
        renderedArt = art
        renderedBorder = border
        agslFrameIdx = 0
    }

    // Loop de frames en vivo cuando el modo AGSL está en Animado
    LaunchedEffect(renderedBg) {
        val animated = renderedBg as? WidgetRenderedBackground.AnimatedFrames ?: return@LaunchedEffect
        if (animated.frames.size <= 1) return@LaunchedEffect
        val interval = animated.frameIntervalMs.toLong().coerceIn(50L, 400L)
        while (isActive) {
            delay(interval)
            agslFrameIdx = (agslFrameIdx + 1) % animated.frames.size
        }
    }

    // Renderizado de barra de progreso real (con animación suave si es onda)
    val activePalette = when (val bg = renderedBg) {
        is WidgetRenderedBackground.StaticBitmap -> bg.palette
        is WidgetRenderedBackground.AnimatedFrames -> bg.palette
        null -> null
    }

    LaunchedEffect(progressStyle, activePalette, previewPreset) {
        if (progressStyle == WidgetProgressStyle.NONE || previewPreset == WidgetPreviewPreset.IDLE) {
            renderedProgress = null
            return@LaunchedEffect
        }
        val palette = activePalette ?: return@LaunchedEffect
        val isWave = progressStyle.name.contains("WAVE", ignoreCase = true) ||
            progressStyle.key.contains("wave", ignoreCase = true)
        val barW = with(density) { (if (previewPreset == WidgetPreviewPreset.COMPACT_2X2) 150.dp else 220.dp).roundToPx() }
        val barH = with(density) { 14.dp.roundToPx() }
        val trackColor = ColorUtils.setAlphaComponent(palette.primaryText, 64)

        if (!isWave) {
            renderedProgress = withContext(Dispatchers.Default) {
                WidgetRenderEngine.renderProgressBar(
                    progress = 0.42f,
                    style = progressStyle,
                    widthPx = barW,
                    heightPx = barH,
                    activeColor = palette.accent,
                    trackColor = trackColor,
                    wavePhase = 0f
                )
            }
        } else {
            while (isActive) {
                renderedProgress = withContext(Dispatchers.Default) {
                    WidgetRenderEngine.renderProgressBar(
                        progress = 0.42f,
                        style = progressStyle,
                        widthPx = barW,
                        heightPx = barH,
                        activeColor = palette.accent,
                        trackColor = trackColor,
                        wavePhase = wavePhase
                    )
                }
                delay(180L)
                wavePhase = (wavePhase + 0.35f) % (Math.PI.toFloat() * 2f)
            }
        }
    }

    val cardBgColor = if (useBlurStyle) {
        if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val primaryTextColor = if (useBlurStyle) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (useBlurStyle) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentTint = if (useBlurStyle) Color.White else MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // =====================================================================
        // TARJETA DE VISTA PREVIA 1:1 REAL
        // =====================================================================
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            color = if (useBlurStyle) {
                if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            },
            border = BorderStroke(
                1.dp,
                if (useBlurStyle) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.cover_preview),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryTextColor
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (useBlurStyle) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .bounceClick()
                            .clickable { previewIsNight = !previewIsNight }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (previewIsNight) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = accentTint
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (previewIsNight) stringResource(R.string.theme_dark) else stringResource(R.string.theme_light),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = primaryTextColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Selector de tamaño / estado de la vista previa
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WidgetPreviewPreset.entries.forEach { preset ->
                        val selected = previewPreset == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                if (useBlurStyle) Color.White else MaterialTheme.colorScheme.primary
                            } else {
                                if (useBlurStyle) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .bounceClick()
                                .clickable { previewPreset = preset }
                        ) {
                            Text(
                                text = preset.label,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    if (useBlurStyle) Color.Black else MaterialTheme.colorScheme.onPrimary
                                } else {
                                    primaryTextColor
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Fondo de escritorio simulado (para apreciar Glass y radios reales)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                if (previewIsNight) {
                                    listOf(Color(0xFF171C3A), Color(0xFF2D1E47), Color(0xFF142736))
                                } else {
                                    listOf(Color(0xFF7CA7E8), Color(0xFFA98DE8), Color(0xFFE6A5C4))
                                }
                            )
                        )
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiveWidgetPreviewBox(
                        preset = previewPreset,
                        config = renderConfig,
                        settingsManager = settingsManager,
                        currentSong = currentSong,
                        renderedBg = renderedBg,
                        agslFrameIdx = agslFrameIdx,
                        renderedArt = renderedArt,
                        renderedBorder = renderedBorder,
                        renderedProgress = renderedProgress,
                        previewHeightDp = previewHeightDp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =====================================================================
        // SECCIÓN 1: FONDO Y SUPERFICIE
        // =====================================================================
        SettingsSection(title = stringResource(R.string.widget_background_section)) {
            GroupedCardSurface(
                position = SectionPosition.FIRST,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.Palette,
                        title = "Estilo de fondo",
                        subtitle = "Elegí entre blur, sólido, dinámico, vidrio o shaders AGSL",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetBackgroundMode.entries.forEach { mode ->
                            SelectablePillChip(
                                label = backgroundModeLabel(mode),
                                selected = backgroundMode == mode,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetBackgroundMode(mode)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }

            // Opciones específicas: Desenfocado
            AnimatedVisibility(
                visible = isBlurBg,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column {
                    SliderSettingCard(
                        icon = Icons.Default.BlurOn,
                        title = stringResource(R.string.widget_blur),
                        subtitle = stringResource(R.string.widget_blur_desc),
                        valueLabel = "${backgroundBlur}%",
                        value = backgroundBlur.toFloat(),
                        valueRange = 10f..100f,
                        onValueChange = { settingsManager.widgetBackgroundBlur = it.roundToInt() },
                        onValueChangeFinished = { notifyWidgetUpdate() },
                        position = SectionPosition.MIDDLE,
                        cardBgColor = cardBgColor,
                        useBlurStyle = useBlurStyle,
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        accentTint = accentTint
                    )
                    SliderSettingCard(
                        icon = Icons.Default.Opacity,
                        title = stringResource(R.string.widget_darkness),
                        subtitle = stringResource(R.string.widget_darkness_desc),
                        valueLabel = "${(backgroundDarkness * 100).roundToInt()}%",
                        value = backgroundDarkness,
                        valueRange = 0.10f..0.90f,
                        onValueChange = { settingsManager.widgetBackgroundDarkness = it },
                        onValueChangeFinished = { notifyWidgetUpdate() },
                        position = SectionPosition.MIDDLE,
                        cardBgColor = cardBgColor,
                        useBlurStyle = useBlurStyle,
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        accentTint = accentTint
                    )
                }
            }

            // Opciones específicas: Fondo Sólido (color Día + color Noche)
            AnimatedVisibility(
                visible = isSolidBg,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                GroupedCardSurface(
                    position = SectionPosition.MIDDLE,
                    color = cardBgColor,
                    useBlurStyle = useBlurStyle
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        SectionCardHeader(
                            icon = Icons.Default.FormatColorFill,
                            title = "Colores de fondo sólido",
                            subtitle = "El texto ajusta su contraste automáticamente",
                            primaryColor = primaryTextColor,
                            secondaryColor = secondaryTextColor,
                            iconTint = accentTint
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tema claro",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ColorSwatchRow(
                            colors = LightSolidPresets,
                            selectedColor = lightSolidColor,
                            onSelect = { colorInt ->
                                settingsManager.widgetLightBackgroundColor = colorInt
                                previewIsNight = false
                                notifyWidgetUpdate()
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tema oscuro",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ColorSwatchRow(
                            colors = DarkSolidPresets,
                            selectedColor = darkSolidColor,
                            onSelect = { colorInt ->
                                settingsManager.widgetDarkBackgroundColor = colorInt
                                previewIsNight = true
                                notifyWidgetUpdate()
                            }
                        )
                    }
                }
            }

            // Opciones específicas: Cristal / Glass
            AnimatedVisibility(
                visible = isGlassBg,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                SliderSettingCard(
                    icon = Icons.Default.Opacity,
                    title = "Opacidad del cristal",
                    subtitle = "Controla cuánto deja pasar tu fondo de pantalla",
                    valueLabel = "${(glassOpacity * 100).roundToInt()}%",
                    value = glassOpacity,
                    valueRange = 0.10f..0.85f,
                    onValueChange = { settingsManager.updateWidgetGlassOpacity(it) },
                    onValueChangeFinished = { notifyWidgetUpdate() },
                    position = SectionPosition.MIDDLE,
                    cardBgColor = cardBgColor,
                    useBlurStyle = useBlurStyle,
                    primaryColor = primaryTextColor,
                    secondaryColor = secondaryTextColor,
                    accentTint = accentTint
                )
            }

            // Opciones específicas: Shaders AGSL
            AnimatedVisibility(
                visible = isAgslBg,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                GroupedCardSurface(
                    position = SectionPosition.MIDDLE,
                    color = cardBgColor,
                    useBlurStyle = useBlurStyle
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        SectionCardHeader(
                            icon = Icons.Default.AutoAwesome,
                            title = "Motor generativo AGSL",
                            subtitle = "Genera fondos fluidos con los colores de la carátula",
                            primaryColor = primaryTextColor,
                            secondaryColor = secondaryTextColor,
                            iconTint = accentTint
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Estilo de shader",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetAgslStyle.entries.forEach { style ->
                                SelectablePillChip(
                                    label = agslStyleLabel(style),
                                    selected = agslStyle == style,
                                    useBlurStyle = useBlurStyle,
                                    onClick = {
                                        settingsManager.updateWidgetAgslStyle(style)
                                        notifyWidgetUpdate()
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Movimiento",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryTextColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetAgslPlaybackMode.entries.forEach { mode ->
                                SelectablePillChip(
                                    label = agslPlaybackLabel(mode),
                                    selected = agslPlaybackMode == mode,
                                    useBlurStyle = useBlurStyle,
                                    onClick = {
                                        settingsManager.updateWidgetAgslPlaybackMode(mode)
                                        notifyWidgetUpdate()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Radio de esquinas dinámico
            SliderSettingCard(
                icon = Icons.Default.RoundedCorner,
                title = "Radio de esquinas",
                subtitle = "Ajusta la curvatura del marco del widget",
                valueLabel = "${cornerRadiusDp.roundToInt()} dp",
                value = cornerRadiusDp,
                valueRange = 8f..32f,
                onValueChange = { settingsManager.updateWidgetCornerRadiusDp(it) },
                onValueChangeFinished = { notifyWidgetUpdate() },
                position = SectionPosition.MIDDLE,
                cardBgColor = cardBgColor,
                useBlurStyle = useBlurStyle,
                primaryColor = primaryTextColor,
                secondaryColor = secondaryTextColor,
                accentTint = accentTint
            )

            // Borde cristalino
            SettingsPreferenceItem(
                headlineText = "Borde sutil",
                supportingText = "Añade un contorno fino que resalta el widget sobre el fondo",
                icon = Icons.Default.BorderStyle,
                position = SectionPosition.LAST,
                trailingContent = {
                    BouncySwitch(
                        checked = showBorder,
                        onCheckedChange = {
                            settingsManager.updateWidgetShowBorder(it)
                            notifyWidgetUpdate()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (showBorder) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =====================================================================
        // SECCIÓN 2: CARÁTULA FÍSICA
        // =====================================================================
        SettingsSection(title = stringResource(R.string.widget_cover_section)) {
            GroupedCardSurface(
                position = SectionPosition.SINGLE,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.Album,
                        title = "Formato de carátula",
                        subtitle = "Elegí entre portada clásica o formatos físicos coleccionables",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetArtworkStyle.entries.forEach { style ->
                            SelectablePillChip(
                                label = artworkStyleLabel(style),
                                selected = artworkStyle == style,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetArtworkStyleV2(style)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =====================================================================
        // SECCIÓN 3: CONTROLES Y ACCESOS RÁPIDOS
        // =====================================================================
        SettingsSection(title = "Controles y accesos rápidos") {
            GroupedCardSurface(
                position = SectionPosition.FIRST,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.Style,
                        title = "Estilo de controles",
                        subtitle = "Sincronizá con el reproductor o definí un diseño propio",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetControlsThemeMode.entries.forEach { mode ->
                            SelectablePillChip(
                                label = controlsThemeLabel(mode),
                                selected = controlsThemeMode == mode,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetControlsThemeMode(mode)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsThemeMode != WidgetControlsThemeMode.SYNC_WITH_PLAYER,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column {
                    GroupedCardSurface(
                        position = SectionPosition.MIDDLE,
                        color = cardBgColor,
                        useBlurStyle = useBlurStyle
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                            SectionCardHeader(
                                icon = Icons.Default.PlayArrow,
                                title = "Botón Play / Pausa",
                                subtitle = "Forma principal del botón central",
                                primaryColor = primaryTextColor,
                                secondaryColor = secondaryTextColor,
                                iconTint = accentTint
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1 to "Minimalista", 2 to "Circular", 3 to "Squircle").forEach { (id, label) ->
                                    SelectablePillChip(
                                        label = label,
                                        selected = customPlayStyle == id,
                                        useBlurStyle = useBlurStyle,
                                        onClick = {
                                            settingsManager.updateWidgetCustomPlayButtonStyle(id)
                                            notifyWidgetUpdate()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    SettingsPreferenceItem(
                        headlineText = "Íconos rellenos",
                        supportingText = "Usa siluetas sólidas para los controles personalizados",
                        icon = Icons.Default.Tune,
                        position = SectionPosition.MIDDLE,
                        trailingContent = {
                            BouncySwitch(
                                checked = customIconsFilled,
                                onCheckedChange = {
                                    settingsManager.updateWidgetCustomIconsFilled(it)
                                    notifyWidgetUpdate()
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (customIconsFilled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )
                }
            }

            // Slots rápidos 1 y 2
            GroupedCardSurface(
                position = SectionPosition.LAST,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.TouchApp,
                        title = "Accesos rápidos laterales",
                        subtitle = "Botones extra a izquierda y derecha de los controles (3×2 y 4×N)",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Acceso izquierdo (Slot 1)",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryTextColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetQuickSlotAction.entries.forEach { action ->
                            SelectablePillChip(
                                label = quickSlotLabel(action),
                                selected = quickSlot1 == action,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetQuickSlot1(action)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Acceso derecho (Slot 2)",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryTextColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetQuickSlotAction.entries.forEach { action ->
                            SelectablePillChip(
                                label = quickSlotLabel(action),
                                selected = quickSlot2 == action,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetQuickSlot2(action)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =====================================================================
        // SECCIÓN 4: INFORMACIÓN, PROGRESO Y COLA
        // =====================================================================
        SettingsSection(title = "Información, progreso y cola") {
            GroupedCardSurface(
                position = SectionPosition.FIRST,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.HighQuality,
                        title = "Etiquetas superiores",
                        subtitle = "Muestra salida de audio activa y/o calidad del archivo (FLAC, MP3)",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetTopChipMode.entries.forEach { mode ->
                            SelectablePillChip(
                                label = topChipLabel(mode),
                                selected = topChipMode == mode,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetTopChipMode(mode)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }

            GroupedCardSurface(
                position = SectionPosition.MIDDLE,
                color = cardBgColor,
                useBlurStyle = useBlurStyle
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    SectionCardHeader(
                        icon = Icons.Default.LinearScale,
                        title = "Barra de progreso",
                        subtitle = "Se actualiza cada segundo solo con pantalla encendida",
                        primaryColor = primaryTextColor,
                        secondaryColor = secondaryTextColor,
                        iconTint = accentTint
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetProgressStyle.entries.forEach { style ->
                            SelectablePillChip(
                                label = progressStyleLabel(style),
                                selected = progressStyle == style,
                                useBlurStyle = useBlurStyle,
                                onClick = {
                                    settingsManager.updateWidgetProgressStyle(style)
                                    notifyWidgetUpdate()
                                }
                            )
                        }
                    }
                }
            }

            SettingsPreferenceItem(
                headlineText = "Mostrar \"Siguiente:\"",
                supportingText = "Muestra una línea discreta con el próximo tema en widgets 4×2",
                icon = Icons.Default.QueueMusic,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = showUpNext,
                        onCheckedChange = {
                            settingsManager.updateWidgetShowUpNext(it)
                            notifyWidgetUpdate()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (showUpNext) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = "Mini-cola en widgets altos",
                supportingText = "Al estirar el widget a 4×3 o 4×4 muestra los próximos 3 temas tocables",
                icon = Icons.Default.GraphicEq,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = showExpandedQueue,
                        onCheckedChange = {
                            settingsManager.updateWidgetShowExpandedQueue(it)
                            notifyWidgetUpdate()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (showExpandedQueue) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = "Letras en vivo (.lrc)",
                supportingText = "Muestra el verso sincronizado actual si la canción tiene letra",
                icon = Icons.Default.Lyrics,
                position = SectionPosition.MIDDLE,
                trailingContent = {
                    BouncySwitch(
                        checked = liveLyricsEnabled,
                        onCheckedChange = {
                            settingsManager.updateWidgetLiveLyricsEnabled(it)
                            notifyWidgetUpdate()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (liveLyricsEnabled) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }
            )

            SettingsPreferenceItem(
                headlineText = "Modo \"Sin reproducción\" inteligente",
                supportingText = "Muestra accesos directos (Reanudar, Aleatorio, Favoritos) cuando no hay música activa",
                icon = Icons.Default.Widgets,
                position = SectionPosition.LAST,
                trailingContent = {
                    BouncySwitch(
                        checked = smartIdleMode,
                        onCheckedChange = {
                            settingsManager.updateWidgetSmartIdleMode(it)
                            notifyWidgetUpdate()
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (smartIdleMode) Icons.Default.Check else Icons.Default.Close,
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
}

// =============================================================================
// VISTA PREVIA 1:1 REAL CON MOTOR WIDGETRENDERENGINE
// =============================================================================

@Composable
private fun LiveWidgetPreviewBox(
    preset: WidgetPreviewPreset,
    config: WidgetRenderConfig,
    settingsManager: SettingsManager,
    currentSong: Song?,
    renderedBg: WidgetRenderedBackground?,
    agslFrameIdx: Int,
    renderedArt: Bitmap?,
    renderedBorder: Bitmap?,
    renderedProgress: Bitmap?,
    previewHeightDp: androidx.compose.ui.unit.Dp
) {
    val palette = when (renderedBg) {
        is WidgetRenderedBackground.StaticBitmap -> renderedBg.palette
        is WidgetRenderedBackground.AnimatedFrames -> renderedBg.palette
        null -> null
    }
    val primaryColor = palette?.let { Color(it.primaryText) } ?: Color.White
    val secondaryColor = palette?.let { Color(it.secondaryText) } ?: Color(0xFFD0D0D0)
    val accentColor = palette?.let { Color(it.accent) } ?: Color.White

    val bgBitmap: Bitmap? = when (renderedBg) {
        is WidgetRenderedBackground.StaticBitmap -> renderedBg.bitmap
        is WidgetRenderedBackground.AnimatedFrames -> renderedBg.frames.getOrNull(agslFrameIdx % renderedBg.frames.size.coerceAtLeast(1))
        null -> null
    }

    val shape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val widthModifier = if (preset == WidgetPreviewPreset.COMPACT_2X2) {
        Modifier.width(196.dp)
    } else {
        Modifier.fillMaxWidth()
    }

    Box(
        modifier = widthModifier
            .height(previewHeightDp)
            .clip(shape)
    ) {
        if (bgBitmap != null) {
            Image(
                bitmap = bgBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E1E24))
            )
        }

        if (renderedBorder != null) {
            Image(
                bitmap = renderedBorder.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (preset == WidgetPreviewPreset.IDLE && config.smartIdleMode) {
            // Vista previa del modo Idle inteligente
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Lune · Listo para escuchar",
                    color = primaryColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Reanudar", "Aleatorio", "Favoritos").forEach { label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(primaryColor.copy(alpha = 0.16f))
                                .border(0.75.dp, primaryColor.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                color = primaryColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else if (preset == WidgetPreviewPreset.COMPACT_2X2) {
            // Vista previa 2x2
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (renderedArt != null) {
                    Image(
                        bitmap = renderedArt.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(72.dp)
                            .widthIn(max = 104.dp)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = currentSong?.title ?: "Midnight Echoes",
                    color = primaryColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentSong?.artist ?: "Lune Sessions",
                    color = secondaryColor,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                PreviewPlaybackControls(
                    config = config,
                    settingsManager = settingsManager,
                    primaryColor = primaryColor,
                    accentColor = accentColor,
                    showQuickSlots = false,
                    compact = true
                )
                if (renderedProgress != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Image(
                        bitmap = renderedProgress.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )
                }
            }
        } else {
            // Vista previa 4x2 y 4x4
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (renderedArt != null) {
                        Image(
                            bitmap = renderedArt.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(92.dp)
                                .widthIn(max = 126.dp)
                                .padding(end = 10.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (config.topChipMode != WidgetTopChipMode.NONE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (config.topChipMode == WidgetTopChipMode.AUDIO_QUALITY || config.topChipMode == WidgetTopChipMode.BOTH) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(primaryColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "FLAC · 48kHz",
                                            color = accentColor,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (config.topChipMode == WidgetTopChipMode.AUDIO_OUTPUT || config.topChipMode == WidgetTopChipMode.BOTH) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(primaryColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Speaker,
                                            contentDescription = null,
                                            tint = primaryColor,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Speaker",
                                            color = primaryColor,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = currentSong?.title ?: "Midnight Echoes",
                            color = primaryColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentSong?.artist ?: "Lune Sessions",
                            color = secondaryColor,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (config.liveLyricsEnabled) {
                            Text(
                                text = "♪ Bajo las luces de la ciudad...",
                                color = accentColor,
                                fontSize = 10.sp,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        } else if (config.showUpNextLine && preset != WidgetPreviewPreset.EXPANDED_4X4) {
                            Text(
                                text = "Siguiente: Neon Horizon",
                                color = secondaryColor,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(5.dp))
                        PreviewPlaybackControls(
                            config = config,
                            settingsManager = settingsManager,
                            primaryColor = primaryColor,
                            accentColor = accentColor,
                            showQuickSlots = true,
                            compact = false
                        )
                    }
                }

                if (renderedProgress != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1:42", color = secondaryColor, fontSize = 9.sp)
                        Image(
                            bitmap = renderedProgress.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .padding(horizontal = 6.dp)
                        )
                        Text("3:58", color = secondaryColor, fontSize = 9.sp)
                    }
                }

                if (preset == WidgetPreviewPreset.EXPANDED_4X4 && config.showExpandedQueue) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "A CONTINUACIÓN",
                        color = secondaryColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    listOf(
                        "Neon Horizon" to "Synthwave Club",
                        "Velvet Rain" to "Aether",
                        "Starlight Drive" to "Koda"
                    ).forEach { (title, artist) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(primaryColor.copy(alpha = 0.12f))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title,
                                color = primaryColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = artist,
                                color = secondaryColor,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewPlaybackControls(
    config: WidgetRenderConfig,
    settingsManager: SettingsManager,
    primaryColor: Color,
    accentColor: Color,
    showQuickSlots: Boolean,
    compact: Boolean
) {
    val resolvedPlayStyle = if (config.controlsThemeMode == WidgetControlsThemeMode.SYNC_WITH_PLAYER) {
        when {
            settingsManager.isControlsFilled && settingsManager.controlsIconStyle == 2 -> 3
            settingsManager.isControlsFilled -> 2
            else -> 1
        }
    } else {
        config.customPlayButtonStyle.coerceIn(1, 3)
    }

    val skipSize = if (compact) 22.dp else 25.dp
    val playContainerSize = if (compact) 30.dp else 34.dp
    val spacing = if (compact) 8.dp else 9.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showQuickSlots && config.quickSlot1 != WidgetQuickSlotAction.NONE) {
            Icon(
                imageVector = quickSlotIcon(config.quickSlot1),
                contentDescription = null,
                tint = if (config.quickSlot1 == WidgetQuickSlotAction.FAVORITE) accentColor else primaryColor.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
        }

        Icon(
            imageVector = Icons.Default.SkipPrevious,
            contentDescription = null,
            tint = primaryColor,
            modifier = Modifier.size(skipSize)
        )

        when (resolvedPlayStyle) {
            2 -> {
                Box(
                    modifier = Modifier
                        .size(playContainerSize)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = contrastIconColor(accentColor),
                        modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                    )
                }
            }

            3 -> {
                Box(
                    modifier = Modifier
                        .size(playContainerSize)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = contrastIconColor(accentColor),
                        modifier = Modifier.size(if (compact) 20.dp else 22.dp)
                    )
                }
            }

            else -> {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(playContainerSize)
                )
            }
        }

        Icon(
            imageVector = Icons.Default.SkipNext,
            contentDescription = null,
            tint = primaryColor,
            modifier = Modifier.size(skipSize)
        )

        if (showQuickSlots && config.quickSlot2 != WidgetQuickSlotAction.NONE) {
            Icon(
                imageVector = quickSlotIcon(config.quickSlot2),
                contentDescription = null,
                tint = primaryColor.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// =============================================================================
// COMPONENTES REUTILIZABLES ESTILO LUNE
// =============================================================================

@Composable
private fun GroupedCardSurface(
    position: SectionPosition,
    color: Color,
    useBlurStyle: Boolean,
    content: @Composable () -> Unit
) {
    val shape = when (position) {
        SectionPosition.SINGLE -> RoundedCornerShape(20.dp)
        SectionPosition.FIRST -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        SectionPosition.MIDDLE -> RoundedCornerShape(4.dp)
        SectionPosition.LAST -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        shape = shape,
        color = color,
        tonalElevation = if (useBlurStyle) 0.dp else 1.dp,
        content = content
    )
}

@Composable
private fun SectionCardHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryColor: Color,
    secondaryColor: Color,
    iconTint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = primaryColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryColor
            )
        }
    }
}

@Composable
private fun SelectablePillChip(
    label: String,
    selected: Boolean,
    useBlurStyle: Boolean,
    onClick: () -> Unit
) {
    val containerColor = when {
        selected && useBlurStyle -> Color.White
        selected -> MaterialTheme.colorScheme.primary
        useBlurStyle -> Color.White.copy(alpha = 0.13f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    }
    val textColor = when {
        selected && useBlurStyle -> Color.Black
        selected -> MaterialTheme.colorScheme.onPrimary
        useBlurStyle -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = if (!selected && useBlurStyle) BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)) else null,
        modifier = Modifier
            .bounceClick()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
    }
}

@Composable
private fun SliderSettingCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    position: SectionPosition,
    cardBgColor: Color,
    useBlurStyle: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    accentTint: Color
) {
    GroupedCardSurface(
        position = position,
        color = cardBgColor,
        useBlurStyle = useBlurStyle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryColor
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentTint
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = accentTint,
                    activeTrackColor = accentTint,
                    inactiveTrackColor = if (useBlurStyle) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    colors: List<Int>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEach { colorInt ->
            val selected = colorInt == selectedColor
            val swatchColor = Color(colorInt)
            val checkTint = contrastIconColor(swatchColor)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .bounceClick()
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(colorInt) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// =============================================================================
// ETIQUETAS Y HELPERS
// =============================================================================

private fun backgroundModeLabel(mode: WidgetBackgroundMode): String {
    val n = mode.name.uppercase()
    return when {
        n.contains("BLUR") -> "Desenfocado"
        n.contains("SOLID") -> "Sólido"
        n.contains("DYNAMIC") || n.contains("MATERIAL") -> "Dinámico"
        n.contains("GLASS") -> "Cristal"
        n.contains("AGSL") || n.contains("SHADER") -> "AGSL Fluido"
        else -> mode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun agslStyleLabel(style: WidgetAgslStyle): String {
    val n = style.name.uppercase()
    return when {
        n.contains("MESH") -> "Malla Fluida"
        n.contains("AURORA") -> "Aurora"
        n.contains("GRAIN") || n.contains("FROST") || n.contains("GLASS") -> "Vidrio + Grano"
        n.contains("NEBULA") -> "Nebulosa"
        else -> style.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun agslPlaybackLabel(mode: WidgetAgslPlaybackMode): String {
    val n = mode.name.uppercase()
    return when {
        n.contains("STATIC") -> "Estático por canción"
        n.contains("ANIM") || n.contains("LOOP") -> "Animado en bucle"
        else -> mode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun artworkStyleLabel(style: WidgetArtworkStyle): String {
    val n = style.name.uppercase()
    return when {
        n.contains("SLEEVE") -> "Funda + Vinilo"
        n.contains("JEWEL") || n.contains("CD") || n.contains("CASE") -> "Estuche CD"
        n.contains("VINYL") -> "Vinilo"
        n.contains("CIRCLE") -> "Circular"
        n.contains("SQUARE") -> "Cuadrada"
        else -> style.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun controlsThemeLabel(mode: WidgetControlsThemeMode): String {
    return if (mode == WidgetControlsThemeMode.SYNC_WITH_PLAYER) {
        "Sincronizar con reproductor"
    } else {
        "Personalizado"
    }
}

private fun quickSlotLabel(action: WidgetQuickSlotAction): String = when (action) {
    WidgetQuickSlotAction.NONE -> "Ninguno"
    WidgetQuickSlotAction.FAVORITE -> "Favorito"
    WidgetQuickSlotAction.SHUFFLE -> "Aleatorio"
    WidgetQuickSlotAction.REPEAT -> "Repetir"
    WidgetQuickSlotAction.EQUALIZER -> "Ecualizador"
}

private fun quickSlotIcon(action: WidgetQuickSlotAction): ImageVector = when (action) {
    WidgetQuickSlotAction.FAVORITE -> Icons.Default.Favorite
    WidgetQuickSlotAction.SHUFFLE -> Icons.Default.Shuffle
    WidgetQuickSlotAction.REPEAT -> Icons.Default.Repeat
    WidgetQuickSlotAction.EQUALIZER -> Icons.Default.Equalizer
    WidgetQuickSlotAction.NONE -> Icons.Default.FavoriteBorder
}

private fun topChipLabel(mode: WidgetTopChipMode): String = when (mode) {
    WidgetTopChipMode.NONE -> "Ocultas"
    WidgetTopChipMode.AUDIO_OUTPUT -> "Salida de audio"
    WidgetTopChipMode.AUDIO_QUALITY -> "Calidad"
    WidgetTopChipMode.BOTH -> "Ambas"
}

private fun progressStyleLabel(style: WidgetProgressStyle): String {
    val n = style.name.uppercase()
    return when {
        n.contains("NONE") -> "Oculta"
        n.contains("WAVE") -> "Onda"
        n.contains("LINE") -> "Línea fina"
        else -> style.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun contrastIconColor(background: Color): Color {
    val luminance = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
    return if (luminance > 0.55f) Color(0xFF141418) else Color.White
}

private fun drawableToBitmap(context: android.content.Context, drawableRes: Int, sizePx: Int): Bitmap? {
    return try {
        val drawable = ContextCompat.getDrawable(context, drawableRes) ?: return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bmp
    } catch (_: Exception) {
        null
    }
}
