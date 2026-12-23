package com.demonlab.lune.ui.activities

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.demonlab.lune.R
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.ui.components.AppBlurBackdrop
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.player.CoverPalette
import com.demonlab.lune.ui.player.PlayerGradientBackground
import com.demonlab.lune.ui.player.PlayerShaderStyle
import com.demonlab.lune.ui.player.rememberCoverPalette
import com.demonlab.lune.ui.theme.LuneTheme
import com.demonlab.lune.ui.utils.bounceClick
import kotlin.math.roundToInt

class BlurCustomizationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsManager = SettingsManager.getInstance(this)
        enableEdgeToEdge()
        setContent {
            val themeMode = settingsManager.themeMode
            val systemInDarkTheme = isSystemInDarkTheme()
            val targetDarkTheme = when (themeMode) {
                1 -> false
                2 -> true
                else -> systemInDarkTheme
            }

            LuneTheme(
                darkTheme = targetDarkTheme,
                useCustomColors = settingsManager.useCustomColors,
                customColorPalette = settingsManager.customColorPalette,
                useAmoledPitchBlack = settingsManager.useAmoledPitchBlack
            ) {
                BlurCustomizationScreen(
                    onBack = { finish() },
                    settingsManager = settingsManager
                )
            }
        }
    }
}

private data class ShaderModeOption(
    val styleId: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlurCustomizationScreen(
    onBack: () -> Unit,
    settingsManager: SettingsManager
) {
    val context = LocalContext.current
    val playbackManager = remember { PlaybackManager.getInstance(context) }
    val currentSong = playbackManager.currentSong
    val isDarkTheme = when (settingsManager.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val isBlurEnabled = settingsManager.isBlurEnabled
    val isBlurDarkMode = settingsManager.isBlurDarkMode
    val isBlurLightMode = settingsManager.isBlurLightMode
    val hasBlurBackground = isBlurEnabled && ((isDarkTheme && isBlurDarkMode) || (!isDarkTheme && isBlurLightMode))

    val isGradientBgEnabled = settingsManager.isPlayerGradientBackgroundEnabled
    val selectedShaderStyle = settingsManager.playerShaderStyle
    val grainIntensity = settingsManager.shaderFilmGrainIntensity
    val animationSpeed = settingsManager.shaderAnimationSpeed
    val audioReactive = settingsManager.shaderAudioReactive
    val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val coverPalette = if (currentSong != null) {
        rememberCoverPalette(song = currentSong, isDarkTheme = isDarkTheme)
    } else {
        CoverPalette(
            primary = Color(0xFF6C3CE9),
            secondary = Color(0xFF0EA5E9),
            tertiary = Color(0xFFDB2777),
            accent = Color(0xFF34D399)
        )
    }

    val shaderOptions = remember {
        listOf(
            ShaderModeOption(
                styleId = PlayerShaderStyle.CLASSIC,
                title = "Clásico orgánico",
                subtitle = "Degradado flotante original de Lune",
                icon = Icons.Default.ColorLens
            ),
            ShaderModeOption(
                styleId = PlayerShaderStyle.MESH_FLUID,
                title = "Mesh Gradient fluido",
                subtitle = "Manchas líquidas ancladas al foco de la carátula",
                icon = Icons.Default.AutoAwesome
            ),
            ShaderModeOption(
                styleId = PlayerShaderStyle.FROSTED_GRAIN,
                title = "Vidrio esmerilado + Film Grain",
                subtitle = "Refracción suave con grano anti-banding AMOLED",
                icon = Icons.Default.Grain
            ),
            ShaderModeOption(
                styleId = PlayerShaderStyle.REACTIVE_AURORA,
                title = "Aurora reactiva",
                subtitle = "Cortinas luminosas que responden suavemente al audio",
                icon = Icons.Default.GraphicEq
            )
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    AppBlurBackdrop(
        hasBlurBackground = hasBlurBackground,
        isDarkTheme = isDarkTheme,
        currentSong = currentSong
    ) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = if (hasBlurBackground && currentSong != null) Color.Transparent else MaterialTheme.colorScheme.surface,
            topBar = {
                LargeTopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.blur),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (hasBlurBackground && currentSong != null) Color.White else MaterialTheme.colorScheme.primary
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.bounceClick()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (hasBlurBackground && currentSong != null) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = if (hasBlurBackground && currentSong != null) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (hasBlurBackground && currentSong != null) Color.Transparent else MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = if (hasBlurBackground && currentSong != null) Color.Transparent else MaterialTheme.colorScheme.surface,
                        titleContentColor = if (hasBlurBackground && currentSong != null) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SettingsSection(title = stringResource(R.string.general)) {
                    val masterPosition = if (isBlurEnabled) SectionPosition.FIRST else SectionPosition.SINGLE

                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.enable_blur),
                        supportingText = stringResource(R.string.enable_blur_desc),
                        icon = Icons.Default.BlurOn,
                        position = masterPosition,
                        trailingContent = {
                            BouncySwitch(
                                checked = isBlurEnabled,
                                onCheckedChange = {
                                    settingsManager.isBlurEnabled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isBlurEnabled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    AnimatedVisibility(
                        visible = isBlurEnabled,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column {
                            SettingsPreferenceItem(
                                headlineText = stringResource(R.string.blur_dark_mode),
                                supportingText = stringResource(R.string.blur_dark_mode_desc),
                                icon = Icons.Default.DarkMode,
                                position = SectionPosition.MIDDLE,
                                trailingContent = {
                                    BouncySwitch(
                                        checked = isBlurDarkMode,
                                        onCheckedChange = {
                                            settingsManager.isBlurDarkMode = it
                                            if (!it && !isBlurLightMode) {
                                                settingsManager.isBlurEnabled = false
                                            }
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (isBlurDarkMode) Icons.Default.Check else Icons.Default.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    )
                                }
                            )

                            SettingsPreferenceItem(
                                headlineText = stringResource(R.string.blur_light_mode),
                                supportingText = stringResource(R.string.blur_light_mode_desc),
                                icon = Icons.Default.LightMode,
                                position = SectionPosition.LAST,
                                trailingContent = {
                                    BouncySwitch(
                                        checked = isBlurLightMode,
                                        onCheckedChange = {
                                            settingsManager.isBlurLightMode = it
                                            if (!it && !isBlurDarkMode) {
                                                settingsManager.isBlurEnabled = false
                                            }
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (isBlurLightMode) Icons.Default.Check else Icons.Default.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // -------------------------------------------------------------
                // MOTOR DE FONDOS GENERATIVOS (SHADERS AGSL - ANDROID 13+)
                // -------------------------------------------------------------
                SettingsSection(title = "Fondos generativos (AGSL)") {
                    // Vista previa en vivo del shader
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDarkTheme) Color(0xFF0E0E14) else Color(0xFFF3F4F8),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PlayerGradientBackground(
                                colors = coverPalette,
                                modifier = Modifier.fillMaxSize(),
                                hasBlurBackground = true,
                                isDarkTheme = isDarkTheme,
                                alpha = 1f,
                                shaderStyleOverride = selectedShaderStyle,
                                filmGrainOverride = grainIntensity,
                                animationSpeedOverride = animationSpeed,
                                audioReactiveOverride = audioReactive
                            )

                            // Etiqueta superior derecha (motor + 30 FPS)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = if (supportsAgsl && selectedShaderStyle != PlayerShaderStyle.CLASSIC) {
                                        "AGSL • 30 FPS"
                                    } else {
                                        "30 FPS • Ahorro batería"
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            // Pie informativo con la pista usada para la paleta
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = shaderOptions.firstOrNull { it.styleId == selectedShaderStyle }?.title
                                        ?: "Mesh Gradient fluido",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentSong?.let { "Paleta en vivo: ${it.title}" }
                                        ?: "Vista previa con paleta dinámica • Pausa al bloquear",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    SettingsPreferenceItem(
                        headlineText = "Activar fondo generativo",
                        supportingText = "Usa la paleta de la carátula en el reproductor",
                        icon = Icons.Default.AutoAwesome,
                        position = if (isGradientBgEnabled) SectionPosition.FIRST else SectionPosition.SINGLE,
                        trailingContent = {
                            BouncySwitch(
                                checked = isGradientBgEnabled,
                                onCheckedChange = {
                                    settingsManager.isPlayerGradientBackgroundEnabled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isGradientBgEnabled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    AnimatedVisibility(
                        visible = isGradientBgEnabled,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            shaderOptions.forEach { option ->
                                val isSelected = selectedShaderStyle == option.styleId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            settingsManager.playerShaderStyle = option.styleId
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                            alpha = if (hasBlurBackground && currentSong != null) 0.55f else 0.9f
                                        )
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = option.icon,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = option.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Ajustes finos para shaders AGSL (Mesh, Vidrio, Aurora)
                            AnimatedVisibility(
                                visible = selectedShaderStyle != PlayerShaderStyle.CLASSIC,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier.padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Grano de película anti-banding
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                            alpha = if (hasBlurBackground && currentSong != null) 0.55f else 0.9f
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Grain,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "Grano de película (AMOLED)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Text(
                                                    text = "${(grainIntensity * 100).roundToInt()}%",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Slider(
                                                value = grainIntensity,
                                                onValueChange = { settingsManager.shaderFilmGrainIntensity = it },
                                                valueRange = 0f..1f
                                            )
                                        }
                                    }

                                    // Velocidad del shader
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                            alpha = if (hasBlurBackground && currentSong != null) 0.55f else 0.9f
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Speed,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "Velocidad de movimiento",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                Text(
                                                    text = "${String.format("%.1f", animationSpeed)}x",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Slider(
                                                value = animationSpeed,
                                                onValueChange = { settingsManager.shaderAnimationSpeed = it },
                                                valueRange = 0.4f..1.6f
                                            )
                                        }
                                    }

                                    // Reactividad al audio (solo Aurora)
                                    AnimatedVisibility(
                                        visible = selectedShaderStyle == PlayerShaderStyle.REACTIVE_AURORA,
                                        enter = expandVertically(),
                                        exit = shrinkVertically()
                                    ) {
                                        SettingsPreferenceItem(
                                            headlineText = "Reactividad al audio",
                                            supportingText = "Modula brillo y movimiento cuando hay música sonando",
                                            icon = Icons.Default.GraphicEq,
                                            position = SectionPosition.SINGLE,
                                            trailingContent = {
                                                BouncySwitch(
                                                    checked = audioReactive,
                                                    onCheckedChange = {
                                                        settingsManager.shaderAudioReactive = it
                                                    },
                                                    thumbContent = {
                                                        Icon(
                                                            imageVector = if (audioReactive) Icons.Default.Check else Icons.Default.Close,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(SwitchDefaults.IconSize)
                                                        )
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}