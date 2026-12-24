package com.demonlab.lune.ui.activities

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ShieldMoon
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.demonlab.lune.R
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.tools.toArtwork
import com.demonlab.lune.ui.components.SongCoverImage
import com.demonlab.lune.ui.lyrics.LyricsLine
import com.demonlab.lune.ui.lyrics.TIME_TAG_PATTERN
import com.demonlab.lune.ui.lyrics.parseLyrics
import com.demonlab.lune.ui.player.PlayerGradientBackground
import com.demonlab.lune.ui.player.ReusableSkipIcon
import com.demonlab.lune.ui.player.rememberCoverPalette
import com.demonlab.lune.ui.theme.LuneTheme
import com.demonlab.lune.ui.utils.bounceClick
import com.demonlab.lune.ui.utils.fastSmoothScrollToItem
import com.demonlab.lune.ui.utils.formatDuration
import com.demonlab.lune.ui.utils.triggerLightVibration
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class AmbientStandbyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureLockscreenAndCutout()
        enableEdgeToEdge()
        hideSystemBars()

        val settingsManager = SettingsManager.getInstance(this)

        setContent {
            LuneTheme(
                darkTheme = true,
                useCustomColors = settingsManager.useCustomColors,
                customColorPalette = settingsManager.customColorPalette
            ) {
                AmbientStandbyScreen(
                    onExit = { finish() },
                    onBrightnessChange = { brightness ->
                        applyWindowBrightness(brightness)
                    },
                    onKeepScreenOnChange = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    override fun onDestroy() {
        applyWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun configureLockscreenAndCutout() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun applyWindowBrightness(brightness: Float) {
        val lp = window.attributes
        if (lp.screenBrightness != brightness) {
            lp.screenBrightness = brightness
            window.attributes = lp
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientStandbyScreen(
    onExit: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val playbackManager = remember { PlaybackManager.getInstance(context) }
    val vibrator = remember(context) { context.getSystemService(Vibrator::class.java) }

    val song = playbackManager.currentSong
    val isPlaying = playbackManager.isPlaying
    val rawLyrics = playbackManager.currentLyrics
    val visualizerData by playbackManager.visualizerData.collectAsState()

    // Preferencias reactivas del Modo Ambient
    val use24HourClock = settingsManager.ambientUse24HourClock
    val pixelShiftEnabled = settingsManager.ambientPixelShiftEnabled
    val autoDimEnabled = settingsManager.ambientAutoDimEnabled
    val dimLevel = settingsManager.ambientDimLevel
    val autoDimTimeoutSec = settingsManager.ambientAutoDimTimeoutSeconds
    val showLyrics = settingsManager.ambientShowLyrics
    val ambientKeepScreenOn = settingsManager.ambientKeepScreenOn
    val useFluidBackground = settingsManager.ambientUseFluidBackground

    val effectiveKeepScreenOn = ambientKeepScreenOn || settingsManager.keepScreenOn

    LaunchedEffect(effectiveKeepScreenOn) {
        onKeepScreenOnChange(effectiveKeepScreenOn)
    }

    DisposableEffect(Unit) {
        onDispose {
            onBrightnessChange(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            onKeepScreenOnChange(false)
        }
    }

    // Reloj en tiempo real y contador de minutos para pixel shift
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            nowMillis = System.currentTimeMillis()
            val delayToNextSec = 1000L - (nowMillis % 1000L)
            delay(delayToNextSec.coerceIn(100L, 1000L))
        }
    }

    val currentMinuteTick = nowMillis / 60_000L

    // Desplazamiento anti burn-in (pixel shift) suave cada minuto
    var shiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(currentMinuteTick, pixelShiftEnabled) {
        if (pixelShiftEnabled) {
            shiftStep = ((currentMinuteTick % 12L).toInt() + 12) % 12
        } else {
            shiftStep = 0
        }
    }

    val targetShiftX = remember(shiftStep, pixelShiftEnabled) {
        if (!pixelShiftEnabled) 0.dp
        else {
            val angle = shiftStep * (Math.PI / 6.0)
            (cos(angle) * 14.0).toFloat().dp
        }
    }
    val targetShiftY = remember(shiftStep, pixelShiftEnabled) {
        if (!pixelShiftEnabled) 0.dp
        else {
            val angle = shiftStep * (Math.PI / 6.0)
            (sin(angle) * 10.0).toFloat().dp
        }
    }

    val pixelShiftX by animateDpAsState(
        targetValue = targetShiftX,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "ambientPixelShiftX"
    )
    val pixelShiftY by animateDpAsState(
        targetValue = targetShiftY,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "ambientPixelShiftY"
    )

    // Estado de interacción, controles visibles y atenuación automática
    var showSettingsSheet by remember { mutableStateOf(false) }
    var isDimmed by remember { mutableStateOf(false) }
    var areControlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    val onUserInteraction = remember {
        {
            isDimmed = false
            areControlsVisible = true
            interactionNonce++
        }
    }

    // Temporizador para ocultar chrome secundario y activar atenuación automática
    LaunchedEffect(interactionNonce, autoDimEnabled, autoDimTimeoutSec, showSettingsSheet) {
        if (showSettingsSheet) {
            isDimmed = false
            areControlsVisible = true
            return@LaunchedEffect
        }

        val controlsHideMs = minOf(6_000L, (autoDimTimeoutSec * 1000L) / 2L).coerceAtLeast(3_500L)
        delay(controlsHideMs)
        areControlsVisible = false

        if (autoDimEnabled) {
            val remainingMs = (autoDimTimeoutSec * 1000L - controlsHideMs).coerceAtLeast(1_500L)
            delay(remainingMs)
            isDimmed = true
        }
    }

    // Ajuste de brillo de ventana al atenuarse
    LaunchedEffect(isDimmed, dimLevel, showSettingsSheet) {
        if (isDimmed && !showSettingsSheet) {
            // Mapear dimLevel (0.15..0.85) -> brillo bajo (0.35..0.02)
            val targetBrightness = (0.42f - dimLevel * 0.46f).coerceIn(0.02f, 0.35f)
            onBrightnessChange(targetBrightness)
        } else {
            onBrightnessChange(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }

    val dimScrimAlpha by animateFloatAsState(
        targetValue = if (isDimmed) (dimLevel * 0.82f).coerceIn(0.15f, 0.78f) else 0f,
        animationSpec = tween(durationMillis = 900, easing = LinearOutSlowInEasing),
        label = "ambientDimScrim"
    )
    val contentLuminanceAlpha by animateFloatAsState(
        targetValue = if (isDimmed) (1f - dimLevel * 0.42f).coerceIn(0.45f, 0.92f) else 1f,
        animationSpec = tween(durationMillis = 900, easing = LinearOutSlowInEasing),
        label = "ambientContentAlpha"
    )

    // Progreso de reproducción y letras sincronizadas
    var currentProgress by remember { mutableFloatStateOf(playbackManager.getProgress()) }
    var currentPositionMs by remember { mutableLongStateOf(playbackManager.currentPosition().toLong()) }

    LaunchedEffect(song?.id, isPlaying) {
        while (isActive) {
            currentProgress = playbackManager.getProgress()
            currentPositionMs = playbackManager.currentPosition().toLong()
            delay(if (isPlaying) 120L else 400L)
        }
    }

    val lyricsLines = remember(rawLyrics) {
        parseLyrics(rawLyrics, 0L)
    }
    val hasSyncedLyrics = lyricsLines.size >= 2
    val hasRawLyrics = !rawLyrics.isNullOrBlank()
    val shouldShowLyricsPane = showLyrics && song != null && (hasSyncedLyrics || hasRawLyrics)

    // Fondo fluido basado en la carátula
    val coverPalette = rememberCoverPalette(song = song, isDarkTheme = true)
    val audioIntensity = remember(visualizerData, isPlaying) {
        if (!isPlaying || visualizerData.isEmpty()) 0f
        else (visualizerData.take(16).average().toFloat() * 0.85f).coerceIn(0f, 1f)
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val appFont = remember(settingsManager.fontType, settingsManager.customFontFileName) {
        settingsManager.resolveFontFamily()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    onUserInteraction()
                }
            }
    ) {
        // Capa 1: Fondo fluido de la carátula (o negro puro OLED si el usuario lo desactiva)
        if (useFluidBackground) {
            PlayerGradientBackground(
                colors = coverPalette,
                hasBlurBackground = false,
                isDarkTheme = true,
                alpha = if (isDimmed) 0.35f else 0.78f,
                audioIntensity = audioIntensity,
                modifier = Modifier.fillMaxSize()
            )
            // Velo oscuro sutil para legibilidad de reloj y letras en mesa de luz
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.42f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Black.copy(alpha = 0.58f)
                            )
                        )
                    )
            )
        }

        // Capa 2: Contenido principal con Pixel Shift anti burn-in
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .offset(x = pixelShiftX, y = pixelShiftY)
                .graphicsLayer { alpha = contentLuminanceAlpha }
                .padding(
                    horizontal = if (isLandscape) 32.dp else 22.dp,
                    vertical = if (isLandscape) 20.dp else 24.dp
                )
        ) {
            val compactLayout = maxWidth < 360.dp || maxHeight < 420.dp

            if (isLandscape) {
                AmbientLandscapeLayout(
                    nowMillis = nowMillis,
                    use24HourClock = use24HourClock,
                    fontFamily = appFont,
                    song = song,
                    isPlaying = isPlaying,
                    progress = currentProgress,
                    currentPositionMs = currentPositionMs,
                    rawLyrics = rawLyrics,
                    lyricsLines = lyricsLines,
                    showLyricsPane = shouldShowLyricsPane,
                    accentColor = coverPalette.primary,
                    controlsIconStyle = settingsManager.controlsIconStyle,
                    isControlsFilled = settingsManager.isControlsFilled,
                    isDimmed = isDimmed,
                    areControlsVisible = areControlsVisible,
                    compact = compactLayout,
                    onTogglePlay = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        if (isPlaying) playbackManager.pause() else playbackManager.resume()
                    },
                    onPrevious = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        playbackManager.playPreviousFromService()
                    },
                    onNext = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        playbackManager.playNextFromService()
                    },
                    onSeekToLine = { timeMs ->
                        playbackManager.seekToTimeMs(timeMs)
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                    }
                )
            } else {
                AmbientPortraitLayout(
                    nowMillis = nowMillis,
                    use24HourClock = use24HourClock,
                    fontFamily = appFont,
                    song = song,
                    isPlaying = isPlaying,
                    progress = currentProgress,
                    currentPositionMs = currentPositionMs,
                    rawLyrics = rawLyrics,
                    lyricsLines = lyricsLines,
                    showLyricsPane = shouldShowLyricsPane,
                    accentColor = coverPalette.primary,
                    controlsIconStyle = settingsManager.controlsIconStyle,
                    isControlsFilled = settingsManager.isControlsFilled,
                    isDimmed = isDimmed,
                    areControlsVisible = areControlsVisible,
                    compact = compactLayout,
                    onTogglePlay = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        if (isPlaying) playbackManager.pause() else playbackManager.resume()
                    },
                    onPrevious = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        playbackManager.playPreviousFromService()
                    },
                    onNext = {
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                        playbackManager.playNextFromService()
                    },
                    onSeekToLine = { timeMs ->
                        playbackManager.seekToTimeMs(timeMs)
                        if (settingsManager.isHapticVibrationEnabled) {
                            vibrator?.triggerLightVibration()
                        }
                    }
                )
            }
        }

        // Capa 3: Scrim de atenuación automática (no intercepta toques)
        if (dimScrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimScrimAlpha))
            )
        }

        // Capa 4: Barra superior flotante (aparece al tocar y se oculta sola)
        AnimatedVisibility(
            visible = areControlsVisible && !isDimmed,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(420)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ambient",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Alternar letras rápidamente
                    if (song != null) {
                        AmbientChromeButton(
                            icon = Icons.Default.Lyrics,
                            contentDescription = "Mostrar u ocultar letras",
                            highlighted = showLyrics,
                            onClick = {
                                settingsManager.ambientShowLyrics = !showLyrics
                            }
                        )
                    }

                    // Atenuar manualmente de inmediato (ideal al apoyar en mesa de luz)
                    AmbientChromeButton(
                        icon = Icons.Default.BrightnessLow,
                        contentDescription = "Atenuar ahora",
                        highlighted = false,
                        onClick = {
                            areControlsVisible = false
                            isDimmed = true
                        }
                    )

                    // Abrir ajustes de Modo Ambient
                    AmbientChromeButton(
                        icon = Icons.Default.Tune,
                        contentDescription = "Configuración de Modo Ambient",
                        highlighted = showSettingsSheet,
                        onClick = { showSettingsSheet = true }
                    )

                    // Salir del Modo Ambient
                    AmbientChromeButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Salir de Modo Ambient",
                        highlighted = false,
                        onClick = onExit
                    )
                }
            }
        }

        // Panel de configuración del Modo Ambient
        if (showSettingsSheet) {
            AmbientSettingsBottomSheet(
                settingsManager = settingsManager,
                onDismiss = {
                    showSettingsSheet = false
                    interactionNonce++
                }
            )
        }
    }
}

@Composable
private fun AmbientLandscapeLayout(
    nowMillis: Long,
    use24HourClock: Boolean,
    fontFamily: FontFamily,
    song: Song?,
    isPlaying: Boolean,
    progress: Float,
    currentPositionMs: Long,
    rawLyrics: String?,
    lyricsLines: List<LyricsLine>,
    showLyricsPane: Boolean,
    accentColor: Color,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    isDimmed: Boolean,
    areControlsVisible: Boolean,
    compact: Boolean,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekToLine: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 30.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Columna izquierda: Reloj grande + pista actual + controles
        Column(
            modifier = Modifier
                .weight(if (showLyricsPane) 0.96f else 1.1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(modifier = Modifier.height(if (compact) 4.dp else 12.dp))

            AmbientClockDisplay(
                nowMillis = nowMillis,
                use24HourClock = use24HourClock,
                fontFamily = fontFamily,
                timeFontSize = if (compact) 58.sp else if (showLyricsPane) 76.sp else 92.sp,
                horizontalAlignment = Alignment.Start
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (song != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showLyricsPane) {
                        AmbientCompactTrackCard(
                            song = song,
                            coverSize = if (compact) 54.dp else 68.dp
                        )
                    } else {
                        AmbientTrackMetaBlock(
                            song = song,
                            centered = false
                        )
                    }

                    AmbientProgressStrip(
                        progress = progress,
                        durationMs = song.duration,
                        accentColor = accentColor,
                        showTimestamps = areControlsVisible && !isDimmed
                    )

                    AmbientPlaybackControls(
                        isPlaying = isPlaying,
                        controlsIconStyle = controlsIconStyle,
                        isControlsFilled = isControlsFilled,
                        isDimmed = isDimmed,
                        centered = false,
                        compact = compact,
                        onPrevious = onPrevious,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext
                    )
                }
            } else {
                AmbientIdleLabel(centered = false)
            }
        }

        // Columna derecha: Letras sincronizadas en vista dividida O Carátula hero grande
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = showLyricsPane,
                transitionSpec = {
                    fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                },
                label = "ambientLandscapeRightPane"
            ) { showingLyrics ->
                if (showingLyrics && song != null) {
                    AmbientLyricsSplitPane(
                        rawLyrics = rawLyrics,
                        lyricsLines = lyricsLines,
                        currentPositionMs = currentPositionMs,
                        accentColor = accentColor,
                        textAlign = TextAlign.Start,
                        onSeekToLine = onSeekToLine,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (song != null) {
                    AmbientHeroArtwork(
                        song = song,
                        modifier = Modifier
                            .fillMaxHeight(0.86f)
                            .aspectRatio(1f)
                    )
                } else {
                    AmbientNoMusicArtwork(
                        modifier = Modifier
                            .size(180.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientPortraitLayout(
    nowMillis: Long,
    use24HourClock: Boolean,
    fontFamily: FontFamily,
    song: Song?,
    isPlaying: Boolean,
    progress: Float,
    currentPositionMs: Long,
    rawLyrics: String?,
    lyricsLines: List<LyricsLine>,
    showLyricsPane: Boolean,
    accentColor: Color,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    isDimmed: Boolean,
    areControlsVisible: Boolean,
    compact: Boolean,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekToLine: (Long) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Parte superior: Reloj tipográfico grande
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (compact) 14.dp else 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AmbientClockDisplay(
                nowMillis = nowMillis,
                use24HourClock = use24HourClock,
                fontFamily = fontFamily,
                timeFontSize = if (compact) 62.sp else if (showLyricsPane) 74.sp else 88.sp,
                horizontalAlignment = Alignment.CenterHorizontally
            )
        }

        // Centro: Vista dividida con letras o carátula hero
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (song == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AmbientNoMusicArtwork(modifier = Modifier.size(140.dp))
                    AmbientIdleLabel(centered = true)
                }
            } else if (showLyricsPane) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AmbientCompactTrackCard(
                        song = song,
                        coverSize = 56.dp
                    )
                    AmbientLyricsSplitPane(
                        rawLyrics = rawLyrics,
                        lyricsLines = lyricsLines,
                        currentPositionMs = currentPositionMs,
                        accentColor = accentColor,
                        textAlign = TextAlign.Center,
                        onSeekToLine = onSeekToLine,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AmbientHeroArtwork(
                        song = song,
                        modifier = Modifier
                            .fillMaxWidth(0.74f)
                            .widthIn(max = 310.dp)
                            .aspectRatio(1f)
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    AmbientTrackMetaBlock(
                        song = song,
                        centered = true
                    )
                }
            }
        }

        // Parte inferior: Progreso y controles minimalistas
        if (song != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AmbientProgressStrip(
                    progress = progress,
                    durationMs = song.duration,
                    accentColor = accentColor,
                    showTimestamps = areControlsVisible && !isDimmed
                )
                AmbientPlaybackControls(
                    isPlaying = isPlaying,
                    controlsIconStyle = controlsIconStyle,
                    isControlsFilled = isControlsFilled,
                    isDimmed = isDimmed,
                    centered = true,
                    compact = compact,
                    onPrevious = onPrevious,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext
                )
            }
        }
    }
}

@Composable
private fun AmbientClockDisplay(
    nowMillis: Long,
    use24HourClock: Boolean,
    fontFamily: FontFamily,
    timeFontSize: androidx.compose.ui.unit.TextUnit,
    horizontalAlignment: Alignment.Horizontal
) {
    val locale = Locale.getDefault()
    val dateObj = remember(nowMillis / 1000L) { Date(nowMillis) }

    val timeText = remember(dateObj, use24HourClock, locale) {
        val pattern = if (use24HourClock) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, locale).format(dateObj)
    }
    val amPmText = remember(dateObj, use24HourClock, locale) {
        if (use24HourClock) ""
        else SimpleDateFormat("a", locale).format(dateObj).uppercase(locale)
    }
    val dateText = remember(nowMillis / 60_000L, locale) {
        val formatted = SimpleDateFormat("EEE, d MMM", locale).format(Date(nowMillis))
        formatted.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    Column(
        horizontalAlignment = horizontalAlignment
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = fontFamily,
                    fontSize = timeFontSize,
                    lineHeight = timeFontSize * 1.02f,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
            if (amPmText.isNotEmpty()) {
                Text(
                    text = amPmText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp
            ),
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AmbientHeroArtwork(
    song: Song,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        shape = shape,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 18.dp,
        modifier = modifier
    ) {
        Crossfade(
            targetState = song.toArtwork(),
            animationSpec = tween(420, easing = LinearOutSlowInEasing),
            label = "ambientHeroCoverCrossfade"
        ) { targetArtwork ->
            SongCoverImage(
                coverUrl = targetArtwork.coverUrl ?: targetArtwork.uri,
                contentDescription = song.title,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                iconScale = 0.6f
            )
        }
    }
}

@Composable
private fun AmbientCompactTrackCard(
    song: Song,
    coverSize: Dp
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val coverShape = RoundedCornerShape(14.dp)
            Crossfade(
                targetState = song.toArtwork(),
                animationSpec = tween(350),
                label = "ambientCompactCover"
            ) { targetArtwork ->
                SongCoverImage(
                    coverUrl = targetArtwork.coverUrl ?: targetArtwork.uri,
                    contentDescription = song.title,
                    modifier = Modifier.size(coverSize),
                    shape = coverShape,
                    iconScale = 0.65f
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AmbientTrackMetaBlock(
    song: Song,
    centered: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            modifier = Modifier.basicMarquee()
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AmbientLyricsSplitPane(
    rawLyrics: String?,
    lyricsLines: List<LyricsLine>,
    currentPositionMs: Long,
    accentColor: Color,
    textAlign: TextAlign,
    onSeekToLine: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val hasSynced = lyricsLines.size >= 2

    val activeIndex = remember(currentPositionMs, lyricsLines) {
        if (!hasSynced) 0
        else lyricsLines.indexOfLast { it.timeMs <= currentPositionMs }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIndex, hasSynced) {
        if (hasSynced && lyricsLines.isNotEmpty()) {
            listState.fastSmoothScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    val edgeFadeBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.12f to Color.Black,
            0.85f to Color.Black,
            1.00f to Color.Transparent
        )
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(brush = edgeFadeBrush, blendMode = BlendMode.DstIn)
                }
        ) {
            if (hasSynced) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    itemsIndexed(lyricsLines) { index, line ->
                        val isActive = index == activeIndex
                        val lineColor by animateColorAsState(
                            targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.34f),
                            animationSpec = tween(280),
                            label = "ambientLyricColor"
                        )
                        val lineScale by animateFloatAsState(
                            targetValue = if (isActive) 1.03f else 0.96f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "ambientLyricScale"
                        )

                        if (line.text.isBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSeekToLine(line.timeMs) },
                                contentAlignment = if (textAlign == TextAlign.Center) {
                                    Alignment.Center
                                } else {
                                    Alignment.CenterStart
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = if (isActive) accentColor else Color.White.copy(alpha = 0.28f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else if (isActive && line.words.isNotEmpty()) {
                            val annotated = buildAnnotatedString {
                                for (word in line.words) {
                                    val passed = word.timeMs <= currentPositionMs
                                    withStyle(
                                        SpanStyle(
                                            color = if (passed) Color.White else Color.White.copy(alpha = 0.45f),
                                            fontWeight = if (passed) FontWeight.Bold else FontWeight.Medium
                                        )
                                    ) {
                                        append(word.text)
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 29.sp,
                                    textAlign = textAlign
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = lineScale
                                        scaleY = lineScale
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSeekToLine(line.timeMs) }
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = lineScale
                                        scaleY = lineScale
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSeekToLine(line.timeMs) },
                                horizontalAlignment = if (textAlign == TextAlign.Center) {
                                    Alignment.CenterHorizontally
                                } else {
                                    Alignment.Start
                                }
                            ) {
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 21.sp,
                                        lineHeight = 29.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = textAlign
                                    ),
                                    color = lineColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!line.translation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = line.translation,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textAlign = textAlign
                                        ),
                                        color = lineColor.copy(alpha = if (isActive) 0.78f else 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!rawLyrics.isNullOrBlank()) {
                val plainLines = remember(rawLyrics) {
                    rawLyrics.lines()
                        .map { TIME_TAG_PATTERN.matcher(it).replaceAll("").trim() }
                        .filter { it.isNotBlank() }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = if (textAlign == TextAlign.Center) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    }
                ) {
                    plainLines.forEach { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                lineHeight = 26.sp,
                                textAlign = textAlign
                            ),
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientProgressStrip(
    progress: Float,
    durationMs: Long,
    accentColor: Color,
    showTimestamps: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = Color.White.copy(alpha = 0.85f),
            trackColor = accentColor.copy(alpha = 0.25f),
            drawStopIndicator = {}
        )

        AnimatedVisibility(
            visible = showTimestamps,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(350))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration((durationMs * progress).toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
                Text(
                    text = formatDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
private fun AmbientPlaybackControls(
    isPlaying: Boolean,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    isDimmed: Boolean,
    centered: Boolean,
    compact: Boolean,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    val controlsAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.35f else 1f,
        animationSpec = tween(500),
        label = "ambientControlsAlpha"
    )
    val skipSize = if (compact) 44.dp else 52.dp
    val playSize = if (compact) 54.dp else 64.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = controlsAlpha },
        horizontalArrangement = if (centered) {
            Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(14.dp, Alignment.Start)
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onPrevious,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            modifier = Modifier
                .size(skipSize)
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                ReusableSkipIcon(
                    isNext = false,
                    controlsIconStyle = controlsIconStyle,
                    isControlsFilled = isControlsFilled,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                )
            }
        }

        Surface(
            onClick = onTogglePlay,
            shape = RoundedCornerShape(if (compact) 18.dp else 22.dp),
            color = Color.White.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier
                .size(width = playSize + 12.dp, height = playSize)
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                val avd = AnimatedImageVector.animatedVectorResource(R.drawable.avd_play_pause_morph)
                Icon(
                    painter = rememberAnimatedVectorPainter(avd, atEnd = isPlaying),
                    contentDescription = "Reproducir o pausar",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 28.dp else 34.dp)
                )
            }
        }

        Surface(
            onClick = onNext,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            modifier = Modifier
                .size(skipSize)
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                ReusableSkipIcon(
                    isNext = true,
                    controlsIconStyle = controlsIconStyle,
                    isControlsFilled = isControlsFilled,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                )
            }
        }
    }
}

@Composable
private fun AmbientChromeButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (highlighted) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f)
        ),
        modifier = Modifier
            .size(40.dp)
            .bounceClick()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun AmbientNoMusicArtwork(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Bedtime,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(52.dp)
            )
        }
    }
}

@Composable
private fun AmbientIdleLabel(centered: Boolean) {
    Text(
        text = "Sin reproducción activa",
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.55f),
        textAlign = if (centered) TextAlign.Center else TextAlign.Start
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmbientSettingsBottomSheet(
    settingsManager: SettingsManager,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val use24HourClock = settingsManager.ambientUse24HourClock
    val pixelShiftEnabled = settingsManager.ambientPixelShiftEnabled
    val autoDimEnabled = settingsManager.ambientAutoDimEnabled
    val dimLevel = settingsManager.ambientDimLevel
    val autoDimTimeoutSec = settingsManager.ambientAutoDimTimeoutSeconds
    val showLyrics = settingsManager.ambientShowLyrics
    val ambientKeepScreenOn = settingsManager.ambientKeepScreenOn
    val useFluidBackground = settingsManager.ambientUseFluidBackground

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF141418),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bedtime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Modo Ambient / StandBy",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Personalizá el reloj, protección OLED y atenuación",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            // 1. Formato de reloj
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Formato de reloj",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = use24HourClock,
                        onClick = { settingsManager.ambientUse24HourClock = true },
                        label = { Text("24 horas (22:45)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            labelColor = Color.White.copy(alpha = 0.72f)
                        )
                    )
                    FilterChip(
                        selected = !use24HourClock,
                        onClick = { settingsManager.ambientUse24HourClock = false },
                        label = { Text("12 horas (10:45 PM)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            labelColor = Color.White.copy(alpha = 0.72f)
                        )
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // 2. Vista dividida con letras
            AmbientSettingSwitchRow(
                icon = Icons.Default.Lyrics,
                title = "Letras en vista dividida",
                subtitle = "Muestra las letras sincronizadas junto al reloj y la carátula",
                checked = showLyrics,
                onCheckedChange = { settingsManager.ambientShowLyrics = it }
            )

            // 3. Fondo fluido
            AmbientSettingSwitchRow(
                icon = Icons.Default.AutoAwesome,
                title = "Fondo fluido dinámico",
                subtitle = "Desactivalo para usar negro puro AMOLED en mesa de luz",
                checked = useFluidBackground,
                onCheckedChange = { settingsManager.ambientUseFluidBackground = it }
            )

            // 4. Pixel shift anti burn-in
            AmbientSettingSwitchRow(
                icon = Icons.Default.ShieldMoon,
                title = "Anti burn-in (Pixel Shift)",
                subtitle = "Desplaza suavemente la interfaz cada minuto para cuidar paneles OLED",
                checked = pixelShiftEnabled,
                onCheckedChange = { settingsManager.ambientPixelShiftEnabled = it }
            )

            // 5. Mantener pantalla encendida
            AmbientSettingSwitchRow(
                icon = Icons.Default.ScreenLockPortrait,
                title = "Mantener pantalla encendida",
                subtitle = if (settingsManager.keepScreenOn) {
                    "Activo también en ajustes generales de Lune"
                } else {
                    "Evita que la pantalla se apague durante el modo StandBy"
                },
                checked = ambientKeepScreenOn,
                onCheckedChange = { settingsManager.ambientKeepScreenOn = it }
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // 6. Atenuación automática + tiempo + nivel
            AmbientSettingSwitchRow(
                icon = Icons.Default.BrightnessLow,
                title = "Atenuación automática",
                subtitle = "Reduce el brillo y oscurece la pantalla tras inactividad",
                checked = autoDimEnabled,
                onCheckedChange = { settingsManager.ambientAutoDimEnabled = it }
            )

            if (autoDimEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tiempo antes de atenuar",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { seconds ->
                            FilterChip(
                                selected = autoDimTimeoutSec == seconds,
                                onClick = { settingsManager.ambientAutoDimTimeoutSeconds = seconds },
                                label = { Text("${seconds}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White,
                                    labelColor = Color.White.copy(alpha = 0.72f)
                                )
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Nivel de atenuación",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = "${(dimLevel * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = dimLevel,
                    onValueChange = { settingsManager.ambientDimLevel = it },
                    valueRange = 0.15f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )
            }
        }
    }
}

@Composable
private fun AmbientSettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.60f)
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
