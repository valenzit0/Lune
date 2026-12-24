package com.demonlab.lune.ui.activities

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.demonlab.lune.R
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.ui.components.AppBlurBackdrop
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.player.AudioQualityBadges
import com.demonlab.lune.ui.player.InlineLyricsPreviewBlock
import com.demonlab.lune.ui.player.ModularPlayerBody
import com.demonlab.lune.ui.player.PlayerBlockItem
import com.demonlab.lune.ui.player.PlayerBlockType
import com.demonlab.lune.ui.player.PlayerGradientBackground
import com.demonlab.lune.ui.player.PlayerLayoutConfig
import com.demonlab.lune.ui.player.QuickActionCallbacks
import com.demonlab.lune.ui.player.QuickActionSlot
import com.demonlab.lune.ui.player.QuickActionState
import com.demonlab.lune.ui.player.ReusableSkipIcon
import com.demonlab.lune.ui.player.rememberCoverPalette
import com.demonlab.lune.ui.player.resolveLabel
import com.demonlab.lune.ui.player.toIcon
import com.demonlab.lune.ui.theme.LuneTheme
import com.demonlab.lune.ui.theme.getControlsPrimaryColor
import com.demonlab.lune.ui.utils.bounceClick
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

class PlayerCustomizationActivity : ComponentActivity() {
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

            var useCustomColors by remember { mutableStateOf(settingsManager.useCustomColors) }
            var customColorPalette by remember { mutableIntStateOf(settingsManager.customColorPalette) }
            var useAmoledPitchBlack by remember { mutableStateOf(settingsManager.useAmoledPitchBlack) }

            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        useCustomColors = settingsManager.useCustomColors
                        customColorPalette = settingsManager.customColorPalette
                        useAmoledPitchBlack = settingsManager.useAmoledPitchBlack
                        settingsManager.reloadPlayerLayoutConfig()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LuneTheme(
                darkTheme = targetDarkTheme,
                useCustomColors = useCustomColors,
                customColorPalette = customColorPalette,
                useAmoledPitchBlack = useAmoledPitchBlack
            ) {
                PlayerCustomizationScreen(
                    onBack = { finish() },
                    settingsManager = settingsManager
                )
            }
        }
    }
}

private data class LayoutPresetSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val config: PlayerLayoutConfig
)

private fun PlayerBlockType.isRequiredBlock(): Boolean =
    this == PlayerBlockType.PRIMARY_CONTROLS

private fun buildLayoutPresets(): List<LayoutPresetSpec> = listOf(
    LayoutPresetSpec(
        id = "classic",
        label = "Clásico",
        icon = Icons.Default.ViewAgenda,
        config = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, true),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, false),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true)
            ),
            quickActionSlots = listOf(
                QuickActionSlot.SHUFFLE,
                QuickActionSlot.REPEAT,
                QuickActionSlot.QUEUE,
                QuickActionSlot.LYRICS
            )
        )
    ),
    LayoutPresetSpec(
        id = "audiophile",
        label = "Audiófilo",
        icon = Icons.Default.GraphicEq,
        config = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, true),
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, false)
            ),
            quickActionSlots = listOf(
                QuickActionSlot.EQUALIZER,
                QuickActionSlot.AUDIO_OUTPUT,
                QuickActionSlot.QUEUE,
                QuickActionSlot.PLAYBACK_SPEED
            )
        )
    ),
    LayoutPresetSpec(
        id = "lyrics",
        label = "Letras",
        icon = Icons.Default.Lyrics,
        config = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, true),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true),
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, false)
            ),
            quickActionSlots = listOf(
                QuickActionSlot.LYRICS,
                QuickActionSlot.FAVORITE,
                QuickActionSlot.QUEUE,
                QuickActionSlot.SLEEP_TIMER
            )
        )
    ),
    LayoutPresetSpec(
        id = "minimal",
        label = "Minimalista",
        icon = Icons.Default.CropSquare,
        config = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, false),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, false),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, false)
            ),
            quickActionSlots = listOf(
                QuickActionSlot.FAVORITE,
                QuickActionSlot.QUEUE,
                QuickActionSlot.SHUFFLE,
                QuickActionSlot.REPEAT
            )
        )
    )
)

private fun moveBlockInConfig(
    config: PlayerLayoutConfig,
    blockType: PlayerBlockType,
    delta: Int
): PlayerLayoutConfig {
    val currentIndex = config.blocks.indexOfFirst { it.type == blockType }
    if (currentIndex == -1) return config
    val targetIndex = (currentIndex + delta).coerceIn(0, config.blocks.lastIndex)
    if (targetIndex == currentIndex) return config
    val updated = config.blocks.toMutableList()
    val item = updated.removeAt(currentIndex)
    updated.add(targetIndex, item)
    return config.copy(blocks = updated)
}

private fun toggleBlockVisibilityInConfig(
    config: PlayerLayoutConfig,
    blockType: PlayerBlockType
): PlayerLayoutConfig {
    if (blockType.isRequiredBlock()) return config
    val updated = config.blocks.map { item ->
        if (item.type == blockType) item.copy(isVisible = !item.isVisible) else item
    }
    return config.copy(blocks = updated)
}

private fun assignQuickSlotInConfig(
    config: PlayerLayoutConfig,
    slotIndex: Int,
    newSlot: QuickActionSlot
): PlayerLayoutConfig {
    if (slotIndex !in config.quickActionSlots.indices) return config
    val updated = config.quickActionSlots.toMutableList()
    val existingIndex = updated.indexOf(newSlot)
    if (existingIndex != -1 && existingIndex != slotIndex) {
        // Intercambio limpio para evitar acciones duplicadas en los 4 slots
        val previous = updated[slotIndex]
        updated[slotIndex] = newSlot
        updated[existingIndex] = previous
    } else {
        updated[slotIndex] = newSlot
    }
    return config.copy(quickActionSlots = updated)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerCustomizationScreen(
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
    val isAmoled = isDarkTheme && settingsManager.useAmoledPitchBlack
    val hasBlurBackground = settingsManager.isBlurEnabled && ((isDarkTheme && settingsManager.isBlurDarkMode) || (!isDarkTheme && settingsManager.isBlurLightMode))

    // Estado reactivo del Plan 1C (Live Slot Editor)
    val layoutConfig by settingsManager.playerLayoutConfig.collectAsState()
    var isLayoutEditMode by remember { mutableStateOf(false) }
    var selectedBlock by remember { mutableStateOf<PlayerBlockType?>(null) }
    var selectedSlotIndex by remember { mutableStateOf<Int?>(null) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var previewQuickState by remember {
        mutableStateOf(
            QuickActionState(
                isFavorite = true,
                isShuffleEnabled = false,
                repeatMode = 1,
                isEqualizerEnabled = playbackManager.isEqEnabled,
                playbackSpeed = settingsManager.playbackSpeed
            )
        )
    }

    val layoutPresets = remember { buildLayoutPresets() }

    val updateLayout: (PlayerLayoutConfig) -> Unit = remember(settingsManager) {
        { newConfig -> settingsManager.savePlayerLayoutConfig(newConfig) }
    }

    var coverShape by remember { mutableIntStateOf(settingsManager.coverShape) }
    var coverScale by remember { mutableFloatStateOf(settingsManager.coverScale) }
    var coverSpin by remember { mutableStateOf(settingsManager.coverSpin) }
    var coverVinylEffect by remember { mutableStateOf(settingsManager.coverVinylEffect) }
    var physicalCoverStyle by remember { mutableIntStateOf(settingsManager.physicalCoverStyle) }
    var jewelCaseGyroEnabled by remember { mutableStateOf(settingsManager.jewelCaseGyroEnabled) }
    var vinylScrubEnabled by remember { mutableStateOf(settingsManager.vinylScrubEnabled) }
    var previewIsPlaying by remember { mutableStateOf(true) }
    var previewProgress by remember { mutableFloatStateOf(0.42f) }

    // Avance suave de progreso en el preview para ver girar los carretes del casete en vivo
    LaunchedEffect(previewIsPlaying, physicalCoverStyle) {
        if (physicalCoverStyle == SettingsManager.PHYSICAL_COVER_CASSETTE && previewIsPlaying) {
            while (true) {
                delay(200L)
                previewProgress = (previewProgress + 0.004f).let { if (it > 1f) 0f else it }
            }
        }
    }

    var progressBarStyle by remember { mutableIntStateOf(settingsManager.progressBarStyle) }

    var controlsIconStyle by remember { mutableIntStateOf(settingsManager.controlsIconStyle) }
    var isControlsFilled by remember { mutableStateOf(settingsManager.isControlsFilled) }
    var useCustomControlsColor by remember { mutableStateOf(settingsManager.useCustomControlsColor) }
    var controlsColorPalette by remember { mutableIntStateOf(settingsManager.controlsColorPalette) }

    // Fase 1A: Fondo del reproductor y motor generativo AGSL
    var isPlayerGradientBackgroundEnabled by remember { mutableStateOf(settingsManager.isPlayerGradientBackgroundEnabled) }
    var playerShaderStyle by remember { mutableIntStateOf(settingsManager.playerShaderStyle) }
    var shaderFilmGrainIntensity by remember { mutableFloatStateOf(settingsManager.shaderFilmGrainIntensity) }
    var shaderAnimationSpeed by remember { mutableFloatStateOf(settingsManager.shaderAnimationSpeed) }
    var shaderAudioReactive by remember { mutableStateOf(settingsManager.shaderAudioReactive) }

    var useQuickPlayer by remember { mutableStateOf(settingsManager.useQuickPlayer) }
    var isLyricsOnCoverEnabled by remember { mutableStateOf(settingsManager.isLyricsOnCoverEnabled) }
    var isGesturesEnabled by remember { mutableStateOf(settingsManager.isGesturesEnabled) }
    var swipeUpAction by remember { mutableIntStateOf(settingsManager.swipeUpAction) }
    var showSwipeUpOptions by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val infiniteTransition = rememberInfiniteTransition(label = "CoverSpinRotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinAnimation"
    )

    val activePrimary = getControlsPrimaryColor(useCustomControlsColor, controlsColorPalette)
    val activeContainerColor = if (useCustomControlsColor) {
        activePrimary.copy(alpha = 0.2f)
    } else if (hasBlurBackground) {
        Color.White.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    }

    val activeIconTint = if (useCustomControlsColor) {
        activePrimary
    } else if (hasBlurBackground) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }

    val cardBgColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    val blurContainerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.30f)

    // Altura acotada del lienzo preview (necesaria porque ModularPlayerBody usa weight(1f) en ARTWORK)
    val hasVisibleArtwork = layoutConfig.visibleBlocks.any { it.type == PlayerBlockType.ARTWORK }
    val hasVisibleLyrics = layoutConfig.visibleBlocks.any { it.type == PlayerBlockType.INLINE_LYRICS }
    val hasVisibleQuickActions = layoutConfig.visibleBlocks.any { it.type == PlayerBlockType.QUICK_ACTIONS }
    val targetPreviewHeight = when {
        isLayoutEditMode -> 565.dp
        hasVisibleArtwork && hasVisibleLyrics -> 555.dp
        hasVisibleArtwork && hasVisibleQuickActions -> 490.dp
        hasVisibleArtwork -> 435.dp
        hasVisibleLyrics -> 355.dp
        else -> 295.dp
    }
    val previewCanvasHeight by animateDpAsState(
        targetValue = targetPreviewHeight,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "PreviewCanvasHeight"
    )

    // Estado del botón Play animado en la vista previa
    var mockShowLabel by remember { mutableStateOf(false) }
    var mockFirstComp by remember { mutableStateOf(true) }
    var mockTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(previewIsPlaying, mockTrigger) {
        if (mockFirstComp) {
            mockFirstComp = false
            return@LaunchedEffect
        }
        mockShowLabel = true
        delay(1300L)
        mockShowLabel = false
    }

    val mockPlayWidth by animateDpAsState(
        targetValue = if (mockShowLabel) 144.dp else 88.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "MockPlayWidth"
    )

    val previewQuickCallbacks = remember {
        QuickActionCallbacks(
            onFavoriteClick = { previewQuickState = previewQuickState.copy(isFavorite = !previewQuickState.isFavorite) },
            onQueueClick = { previewQuickState = previewQuickState.copy(isQueueOpen = !previewQuickState.isQueueOpen) },
            onEqualizerClick = { previewQuickState = previewQuickState.copy(isEqualizerEnabled = !previewQuickState.isEqualizerEnabled) },
            onLyricsClick = { previewQuickState = previewQuickState.copy(isLyricsVisible = !previewQuickState.isLyricsVisible) },
            onSleepTimerClick = { previewQuickState = previewQuickState.copy(isSleepTimerActive = !previewQuickState.isSleepTimerActive) },
            onPlaybackSpeedClick = {
                val nextSpeed = when {
                    previewQuickState.playbackSpeed < 1.1f -> 1.25f
                    previewQuickState.playbackSpeed < 1.4f -> 1.5f
                    else -> 1.0f
                }
                previewQuickState = previewQuickState.copy(playbackSpeed = nextSpeed)
            },
            onShuffleClick = { previewQuickState = previewQuickState.copy(isShuffleEnabled = !previewQuickState.isShuffleEnabled) },
            onRepeatClick = { previewQuickState = previewQuickState.copy(repeatMode = (previewQuickState.repeatMode + 1) % 3) }
        )
    }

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
                            stringResource(R.string.player_customization),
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
                // Unified Live Preview & Live Slot Editor Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = if (hasBlurBackground) (if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.22f)) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(
                        width = if (isLayoutEditMode) 1.5.dp else 1.dp,
                        color = if (isLayoutEditMode) {
                            if (hasBlurBackground) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        } else if (hasBlurBackground) {
                            Color.White.copy(alpha = 0.15f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
                        }
                    )
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (isPlayerGradientBackgroundEnabled) {
                            val previewPalette = rememberCoverPalette(song = currentSong, isDarkTheme = isDarkTheme)
                            PlayerGradientBackground(
                                colors = previewPalette,
                                hasBlurBackground = hasBlurBackground,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.matchParentSize()
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Header del lienzo: título + interruptor rápido Vista previa / Editar bloques
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isLayoutEditMode) "Editor en vivo" else stringResource(R.string.cover_preview),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isLayoutEditMode) {
                                            "Tocá un bloque o slot #1–#4 para editar"
                                        } else {
                                            "Vista real del reproductor modular"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    onClick = {
                                        isLayoutEditMode = !isLayoutEditMode
                                        if (!isLayoutEditMode) {
                                            selectedBlock = null
                                            selectedSlotIndex = null
                                        } else if (selectedBlock == null) {
                                            selectedBlock = layoutConfig.blocks.firstOrNull()?.type
                                        }
                                    },
                                    shape = RoundedCornerShape(percent = 50),
                                    color = if (isLayoutEditMode) {
                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                    } else {
                                        if (hasBlurBackground) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.bounceClick(0.95f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLayoutEditMode) Icons.Default.Done else Icons.Default.DashboardCustomize,
                                            contentDescription = null,
                                            tint = if (isLayoutEditMode) {
                                                if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isLayoutEditMode) "Listo" else "Editar bloques",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLayoutEditMode) {
                                                if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Lienzo modular compartido con FullPlayer
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(previewCanvasHeight)
                            ) {
                                ModularPlayerBody(
                                    config = layoutConfig,
                                    isEditMode = isLayoutEditMode,
                                    selectedBlock = selectedBlock,
                                    selectedSlotIndex = selectedSlotIndex,
                                    onSelectBlock = { blockType ->
                                        selectedBlock = blockType
                                        if (blockType != PlayerBlockType.QUICK_ACTIONS) {
                                            selectedSlotIndex = null
                                        }
                                    },
                                    onSelectQuickSlot = { slotIdx ->
                                        selectedBlock = PlayerBlockType.QUICK_ACTIONS
                                        selectedSlotIndex = slotIdx
                                        editingSlotIndex = slotIdx
                                    },
                                    artworkContent = { slotMod ->
                                        val mockCoverPainter = painterResource(R.drawable.ic_launcher_foreground)
                                        BoxWithConstraints(
                                            modifier = slotMod,
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val targetMax = if (physicalCoverStyle == SettingsManager.PHYSICAL_COVER_CASSETTE) 220.dp else 182.dp
                                            val boundedDim = minOf(maxWidth, maxHeight, targetMax).coerceAtLeast(86.dp)
                                            Box(
                                                modifier = Modifier
                                                    .size(boundedDim)
                                                    .scale(coverScale),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                when (physicalCoverStyle) {
                                                    SettingsManager.PHYSICAL_COVER_VINYL -> {
                                                        InteractiveVinylCover(
                                                            isPlaying = previewIsPlaying,
                                                            progress = previewProgress,
                                                            durationMs = 225_000L,
                                                            onScrubProgress = { previewProgress = it },
                                                            spinEnabled = coverSpin,
                                                            scrubEnabled = vinylScrubEnabled && !isLayoutEditMode,
                                                            showTonearm = true,
                                                            modifier = Modifier.fillMaxSize()
                                                        ) {
                                                            Image(
                                                                painter = mockCoverPainter,
                                                                contentDescription = null,
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                        }
                                                    }

                                                    SettingsManager.PHYSICAL_COVER_JEWEL_CASE -> {
                                                        JewelCaseCover(
                                                            gyroEnabled = jewelCaseGyroEnabled && !isLayoutEditMode,
                                                            modifier = Modifier.fillMaxSize()
                                                        ) {
                                                            Image(
                                                                painter = mockCoverPainter,
                                                                contentDescription = null,
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                        }
                                                    }

                                                    SettingsManager.PHYSICAL_COVER_CASSETTE -> {
                                                        RetroCassetteCover(
                                                            title = currentSong?.title ?: "Starlight Sonata",
                                                            artist = currentSong?.artist ?: "Lune MrDemonc",
                                                            progress = previewProgress,
                                                            durationMs = currentSong?.duration ?: 225_000L,
                                                            labelFontFamily = settingsManager.resolveFontFamily(),
                                                            accentColor = activePrimary,
                                                            modifier = Modifier.fillMaxSize()
                                                        ) {
                                                            Image(
                                                                painter = mockCoverPainter,
                                                                contentDescription = null,
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                        }
                                                    }

                                                    else -> {
                                                        if (coverShape == 2 && coverVinylEffect) {
                                                            VinylRecordCover(
                                                                painter = mockCoverPainter,
                                                                rotation = if (coverSpin) rotation else 0f,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        } else {
                                                            val activeShape = when (coverShape) {
                                                                1 -> RoundedCornerShape(0.dp)
                                                                2 -> CircleShape
                                                                else -> RoundedCornerShape(22.dp)
                                                            }
                                                            Surface(
                                                                shape = activeShape,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .rotate(if (coverShape == 2 && coverSpin) rotation else 0f),
                                                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primaryContainer,
                                                                tonalElevation = if (hasBlurBackground) 0.dp else 8.dp
                                                            ) {
                                                                Image(
                                                                    painter = mockCoverPainter,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.fillMaxSize(),
                                                                    contentScale = ContentScale.Crop
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    trackInfoContent = {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = currentSong?.title ?: "Starlight Sonata",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = currentSong?.artist ?: "Lune MrDemonc",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    audioBadgesContent = {
                                        if (currentSong != null) {
                                            AudioQualityBadges(
                                                song = currentSong,
                                                runtimeSampleRate = currentSong.sampleRate,
                                                runtimeBitDepth = currentSong.bitDepth,
                                                runtimeBitrate = currentSong.bitrate,
                                                useBlurControls = hasBlurBackground,
                                                isDarkTheme = isDarkTheme,
                                                onClick = {},
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                enableScroll = false,
                                                customActiveColor = if (useCustomControlsColor) activePrimary else null,
                                                isGradientEnabled = isPlayerGradientBackgroundEnabled,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(percent = 50),
                                                    color = if (isDarkTheme) Color(0xFFFFB300).copy(alpha = 0.22f) else Color(0xFF241A00).copy(alpha = 0.85f),
                                                    border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFFA000))))
                                                ) {
                                                    Text(
                                                        text = "HI-RES",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFFFFD54F),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(percent = 50),
                                                    color = if (hasBlurBackground) Color.Black.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                                ) {
                                                    Text(
                                                        text = "FLAC",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(percent = 50),
                                                    color = if (hasBlurBackground) Color.Black.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                                ) {
                                                    Text(
                                                        text = "24-bit / 96 kHz",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    inlineLyricsContent = {
                                        InlineLyricsPreviewBlock(
                                            useDarkOverlay = isDarkTheme || hasBlurBackground || isPlayerGradientBackgroundEnabled,
                                            activeAccent = if (useCustomControlsColor) activePrimary else MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    progressBarContent = {
                                        val progressColor = if (hasBlurBackground) Color.White else activePrimary
                                        val progressTrackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                                        val targetAmplitude: (Float) -> Float = { if (previewIsPlaying) 1f else 0f }

                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (progressBarStyle == 1) {
                                                    LinearProgressIndicator(
                                                        progress = { previewProgress },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 4.dp),
                                                        color = progressColor,
                                                        trackColor = progressTrackColor,
                                                        drawStopIndicator = {}
                                                    )
                                                } else {
                                                    LinearWavyProgressIndicator(
                                                        progress = { previewProgress },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 4.dp),
                                                        color = progressColor,
                                                        trackColor = progressTrackColor,
                                                        amplitude = targetAmplitude
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "1:24",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "3:45",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    primaryControlsContent = {
                                        val previewSkipShape = RoundedCornerShape(22.dp)
                                        val previewPlayShape = RoundedCornerShape(26.dp)
                                        val previewSkipBorder = BorderStroke(
                                            width = 1.dp,
                                            color = if (hasBlurBackground) {
                                                if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
                                            } else if (useCustomControlsColor) {
                                                activePrimary.copy(alpha = 0.20f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                            }
                                        )
                                        val previewPlayBorder = BorderStroke(
                                            width = 1.dp,
                                            color = if (hasBlurBackground) {
                                                if (isDarkTheme) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.15f)
                                            } else if (useCustomControlsColor) {
                                                activePrimary.copy(alpha = 0.35f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                            }
                                        )
                                        val previewPlayBg = if (useCustomControlsColor) {
                                            activePrimary
                                        } else if (hasBlurBackground) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                        val previewPlayTint = if (useCustomControlsColor) {
                                            if (activePrimary.luminance() > 0.45f) Color(0xFF141316) else Color.White
                                        } else if (hasBlurBackground) {
                                            Color.Black
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = previewSkipShape,
                                                color = activeContainerColor,
                                                border = previewSkipBorder,
                                                modifier = Modifier.size(58.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    ReusableSkipIcon(
                                                        isNext = false,
                                                        controlsIconStyle = controlsIconStyle,
                                                        isControlsFilled = isControlsFilled,
                                                        tint = activeIconTint,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }

                                            Surface(
                                                onClick = {
                                                    if (isLayoutEditMode) {
                                                        selectedBlock = PlayerBlockType.PRIMARY_CONTROLS
                                                    } else {
                                                        mockTrigger++
                                                        previewIsPlaying = !previewIsPlaying
                                                    }
                                                },
                                                shape = previewPlayShape,
                                                color = previewPlayBg,
                                                border = previewPlayBorder,
                                                modifier = Modifier
                                                    .height(58.dp)
                                                    .width(mockPlayWidth)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.fillMaxSize()
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 8.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (previewIsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                            contentDescription = null,
                                                            tint = previewPlayTint,
                                                            modifier = Modifier.size(32.dp)
                                                        )

                                                        AnimatedVisibility(
                                                            visible = mockShowLabel,
                                                            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                                expandHorizontally(
                                                                    expandFrom = Alignment.Start,
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                        stiffness = Spring.StiffnessMediumLow
                                                                    )
                                                                ) +
                                                                scaleIn(
                                                                    initialScale = 0.8f,
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                        stiffness = Spring.StiffnessMediumLow
                                                                    )
                                                                ),
                                                            exit = fadeOut(animationSpec = tween(150)) +
                                                                shrinkHorizontally(
                                                                    shrinkTowards = Alignment.Start,
                                                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                                                )
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                modifier = Modifier.padding(start = 5.dp, end = 3.dp)
                                                            ) {
                                                                Text(
                                                                    text = stringResource(if (previewIsPlaying) R.string.play_state_play else R.string.play_state_pause),
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = previewPlayTint,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Clip
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = previewSkipShape,
                                                color = activeContainerColor,
                                                border = previewSkipBorder,
                                                modifier = Modifier.size(58.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    ReusableSkipIcon(
                                                        isNext = true,
                                                        controlsIconStyle = controlsIconStyle,
                                                        isControlsFilled = isControlsFilled,
                                                        tint = activeIconTint,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    quickActionState = previewQuickState,
                                    quickActionCallbacks = previewQuickCallbacks,
                                    useBlurControls = hasBlurBackground,
                                    hasBlurBackground = hasBlurBackground,
                                    blurContainerColor = blurContainerColor,
                                    isAmoled = isAmoled,
                                    isDarkTheme = isDarkTheme,
                                    activeAccent = if (useCustomControlsColor) activePrimary else MaterialTheme.colorScheme.primary,
                                    outputIcon = playbackManager.currentOutputIcon,
                                    isCompact = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Barra inspectora contextual cuando el modo edición está activo
                            AnimatedVisibility(
                                visible = isLayoutEditMode && selectedBlock != null,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                val currentSelected = selectedBlock
                                if (currentSelected != null) {
                                    val blockIdx = layoutConfig.blocks.indexOfFirst { it.type == currentSelected }
                                    val blockItem = layoutConfig.blocks.getOrNull(blockIdx)
                                    val canMoveUp = blockIdx > 0
                                    val canMoveDown = blockIdx in 0 until layoutConfig.blocks.lastIndex
                                    val isRequired = currentSelected.isRequiredBlock()

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp),
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (hasBlurBackground) {
                                            Color.Black.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = currentSelected.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (isRequired) "Bloque obligatorio" else if (blockItem?.isVisible == true) "Visible · Posición ${blockIdx + 1}" else "Oculto",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(
                                                    onClick = { updateLayout(moveBlockInConfig(layoutConfig, currentSelected, -1)) },
                                                    enabled = canMoveUp,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowUpward,
                                                        contentDescription = "Subir bloque",
                                                        tint = if (canMoveUp) {
                                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                        } else {
                                                            if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = { updateLayout(moveBlockInConfig(layoutConfig, currentSelected, 1)) },
                                                    enabled = canMoveDown,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ArrowDownward,
                                                        contentDescription = "Bajar bloque",
                                                        tint = if (canMoveDown) {
                                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                        } else {
                                                            if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = { updateLayout(toggleBlockVisibilityInConfig(layoutConfig, currentSelected)) },
                                                    enabled = !isRequired,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = when {
                                                            isRequired -> Icons.Default.Lock
                                                            blockItem?.isVisible == true -> Icons.Default.Visibility
                                                            else -> Icons.Default.VisibilityOff
                                                        },
                                                        contentDescription = "Mostrar u ocultar bloque",
                                                        tint = when {
                                                            isRequired -> if (hasBlurBackground) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                                            blockItem?.isVisible == true -> if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                            else -> if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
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

                Spacer(modifier = Modifier.height(16.dp))

                // =====================================================================
                // Section: Diseño modular del reproductor (Plan 1C - Live Slot Editor)
                // =====================================================================
                SettingsSection(title = "Diseño modular del reproductor") {
                    // 1. Presets rápidos de layout
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Plantillas rápidas",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = {
                                        settingsManager.resetPlayerLayoutConfig()
                                        selectedBlock = null
                                        selectedSlotIndex = null
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = null,
                                        tint = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Restablecer",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                layoutPresets.forEach { preset ->
                                    val isCurrentPreset = layoutConfig == preset.config
                                    Surface(
                                        onClick = { updateLayout(preset.config) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isCurrentPreset) {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                        },
                                        border = BorderStroke(
                                            width = if (isCurrentPreset) 1.8.dp else 1.dp,
                                            color = if (isCurrentPreset) {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                            } else {
                                                if (hasBlurBackground) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .bounceClick(0.95f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = preset.icon,
                                                contentDescription = preset.label,
                                                tint = if (isCurrentPreset) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isCurrentPreset) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isCurrentPreset) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Configurador directo de los 4 slots de accesos rápidos
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        shape = RoundedCornerShape(4.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = "Accesos rápidos (4 slots)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tocá cualquier slot para asignar una de las 12 funciones",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                layoutConfig.quickActionSlots.forEachIndexed { index, slot ->
                                    Surface(
                                        onClick = {
                                            selectedSlotIndex = index
                                            editingSlotIndex = index
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .bounceClick(0.95f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            )
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = slot.toIcon(outputIcon = playbackManager.currentOutputIcon),
                                                            contentDescription = slot.displayName,
                                                            tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = slot.resolveLabel(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Lista de orden y visibilidad de los 7 bloques
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 28.dp, bottomEnd = 28.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Orden y visibilidad de bloques",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))

                            layoutConfig.blocks.forEachIndexed { idx, blockItem ->
                                val isRequired = blockItem.type.isRequiredBlock()
                                val isSelectedRow = isLayoutEditMode && selectedBlock == blockItem.type
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = when {
                                        isSelectedRow -> if (hasBlurBackground) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        hasBlurBackground -> Color.White.copy(alpha = 0.06f)
                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            isLayoutEditMode = true
                                            selectedBlock = blockItem.type
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { updateLayout(moveBlockInConfig(layoutConfig, blockItem.type, -1)) },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowUpward,
                                                contentDescription = "Subir",
                                                tint = if (idx > 0) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { updateLayout(moveBlockInConfig(layoutConfig, blockItem.type, 1)) },
                                            enabled = idx < layoutConfig.blocks.lastIndex,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDownward,
                                                contentDescription = "Bajar",
                                                tint = if (idx < layoutConfig.blocks.lastIndex) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(6.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = blockItem.type.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (blockItem.isVisible) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isRequired) {
                                                Text(
                                                    text = "Siempre visible",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (isRequired) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Obligatorio",
                                                tint = if (hasBlurBackground) Color.White.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier
                                                    .padding(end = 10.dp)
                                                    .size(18.dp)
                                            )
                                        } else {
                                            BouncySwitch(
                                                checked = blockItem.isVisible,
                                                onCheckedChange = {
                                                    updateLayout(toggleBlockVisibilityInConfig(layoutConfig, blockItem.type))
                                                },
                                                thumbContent = {
                                                    Icon(
                                                        imageVector = if (blockItem.isVisible) Icons.Default.Check else Icons.Default.Close,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Fondo del reproductor & Motor generativo AGSL (Fase 1A)
                SettingsSection(title = "Fondo del reproductor") {
                    SettingsPreferenceItem(
                        headlineText = "Fondo con degradado",
                        supportingText = "Usa colores dinámicos de la portada y shaders generativos AGSL",
                        icon = Icons.Default.Gradient,
                        position = if (isPlayerGradientBackgroundEnabled) SectionPosition.FIRST else SectionPosition.SINGLE,
                        trailingContent = {
                            BouncySwitch(
                                checked = isPlayerGradientBackgroundEnabled,
                                onCheckedChange = {
                                    isPlayerGradientBackgroundEnabled = it
                                    settingsManager.isPlayerGradientBackgroundEnabled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isPlayerGradientBackgroundEnabled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    AnimatedVisibility(
                        visible = isPlayerGradientBackgroundEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            val shaderPickerShape = if (playerShaderStyle == 0) {
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
                            } else {
                                RoundedCornerShape(4.dp)
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 1.dp),
                                shape = shaderPickerShape,
                                color = cardBgColor,
                                tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 16.dp)
                                ) {
                                    Text(
                                        text = "Motor generativo AGSL",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Android < 13: se aplicará el modo compatible suavizado",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hasBlurBackground) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    val shaderModes = listOf(
                                        Triple(0, "Clásico", Icons.Default.Gradient),
                                        Triple(1, "Mesh", Icons.Default.BlurOn),
                                        Triple(2, "Vidrio", Icons.Default.Grain),
                                        Triple(3, "Aurora", Icons.Default.AutoAwesome)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        shaderModes.forEach { (styleId, label, icon) ->
                                            val isSelected = playerShaderStyle == styleId
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .bounceClick()
                                                    .clickable {
                                                        playerShaderStyle = styleId
                                                        settingsManager.playerShaderStyle = styleId
                                                    }
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isSelected) {
                                                        if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        if (hasBlurBackground) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                                    },
                                                    border = BorderStroke(
                                                        2.dp,
                                                        if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else Color.Transparent
                                                    ),
                                                    modifier = Modifier.size(56.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                        Icon(
                                                            imageVector = icon,
                                                            contentDescription = label,
                                                            tint = if (isSelected) {
                                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                            } else {
                                                                if (hasBlurBackground) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                            },
                                                            modifier = Modifier.size(26.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (isSelected) {
                                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                    } else {
                                                        if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = playerShaderStyle != 0,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column {
                                    // Sliders de Grano fílmico y Velocidad de animación
                                    val grainSliderState = remember {
                                        SliderState(
                                            value = shaderFilmGrainIntensity,
                                            trackRange = 0f..1f
                                        )
                                    }
                                    LaunchedEffect(shaderFilmGrainIntensity) {
                                        if (grainSliderState.value != shaderFilmGrainIntensity) {
                                            grainSliderState.value = shaderFilmGrainIntensity
                                        }
                                    }

                                    val speedSliderState = remember {
                                        SliderState(
                                            value = shaderAnimationSpeed,
                                            trackRange = 0.35f..1.8f
                                        )
                                    }
                                    LaunchedEffect(shaderAnimationSpeed) {
                                        if (speedSliderState.value != shaderAnimationSpeed) {
                                            speedSliderState.value = shaderAnimationSpeed
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 1.dp),
                                        shape = RoundedCornerShape(4.dp),
                                        color = cardBgColor,
                                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Grano fílmico",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${(shaderFilmGrainIntensity * 100).roundToInt()}%",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Slider(
                                                state = grainSliderState,
                                                onValueChange = { raw ->
                                                    val clamped = raw.coerceIn(0f, 1f)
                                                    shaderFilmGrainIntensity = clamped
                                                    settingsManager.shaderFilmGrainIntensity = clamped
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                    activeTrackColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                    inactiveTrackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            )

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Velocidad de animación",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = String.format(Locale.US, "%.2fx", shaderAnimationSpeed),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Slider(
                                                state = speedSliderState,
                                                onValueChange = { raw ->
                                                    val clamped = raw.coerceIn(0.35f, 1.8f)
                                                    shaderAnimationSpeed = clamped
                                                    settingsManager.shaderAnimationSpeed = clamped
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                    activeTrackColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                    inactiveTrackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            )
                                        }
                                    }

                                    SettingsPreferenceItem(
                                        headlineText = "Reactivo al audio",
                                        supportingText = "El fondo pulsa y acelera suavemente con el ritmo de la música",
                                        icon = Icons.Default.GraphicEq,
                                        position = SectionPosition.LAST,
                                        trailingContent = {
                                            BouncySwitch(
                                                checked = shaderAudioReactive,
                                                onCheckedChange = {
                                                    shaderAudioReactive = it
                                                    settingsManager.shaderAudioReactive = it
                                                },
                                                thumbContent = {
                                                    Icon(
                                                        imageVector = if (shaderAudioReactive) Icons.Default.Check else Icons.Default.Close,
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

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Carátula física interactiva (Fase 1B)
                SettingsSection(title = "Carátula física interactiva") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val physicalModes = listOf(
                                Triple(SettingsManager.PHYSICAL_COVER_NONE, "Estándar", Icons.Default.CropSquare),
                                Triple(SettingsManager.PHYSICAL_COVER_VINYL, "Vinilo", Icons.Default.Album),
                                Triple(SettingsManager.PHYSICAL_COVER_JEWEL_CASE, "Estuche CD", Icons.Default.DiscFull),
                                Triple(SettingsManager.PHYSICAL_COVER_CASSETTE, "Casete", Icons.Default.LibraryMusic)
                            )

                            physicalModes.forEach { (mode, label, icon) ->
                                val isSelected = physicalCoverStyle == mode
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .bounceClick()
                                        .clickable {
                                            physicalCoverStyle = mode
                                            settingsManager.physicalCoverStyle = mode
                                        }
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                        },
                                        border = BorderStroke(
                                            2.dp,
                                            if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else Color.Transparent
                                        ),
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = if (isSelected) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                                },
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isSelected) {
                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Opciones contextuales según el formato físico activo
                AnimatedVisibility(
                    visible = physicalCoverStyle != SettingsManager.PHYSICAL_COVER_NONE,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        when (physicalCoverStyle) {
                            SettingsManager.PHYSICAL_COVER_VINYL -> {
                                SettingsSection(title = "Opciones del vinilo") {
                                    SettingsPreferenceItem(
                                        headlineText = stringResource(R.string.cover_spin),
                                        supportingText = "Gira al reproducir y frena con inercia al pausar",
                                        icon = Icons.Default.Refresh,
                                        position = SectionPosition.FIRST,
                                        trailingContent = {
                                            BouncySwitch(
                                                checked = coverSpin,
                                                onCheckedChange = {
                                                    coverSpin = it
                                                    settingsManager.coverSpin = it
                                                },
                                                thumbContent = {
                                                    Icon(
                                                        imageVector = if (coverSpin) Icons.Default.Check else Icons.Default.Close,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                                    )
                                                }
                                            )
                                        }
                                    )
                                    SettingsPreferenceItem(
                                        headlineText = "Arrastrar vinilo para buscar",
                                        supportingText = "Girá el disco con el dedo para adelantar o retroceder",
                                        icon = Icons.Default.TouchApp,
                                        position = SectionPosition.LAST,
                                        trailingContent = {
                                            BouncySwitch(
                                                checked = vinylScrubEnabled,
                                                onCheckedChange = {
                                                    vinylScrubEnabled = it
                                                    settingsManager.vinylScrubEnabled = it
                                                },
                                                thumbContent = {
                                                    Icon(
                                                        imageVector = if (vinylScrubEnabled) Icons.Default.Check else Icons.Default.Close,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                                    )
                                                }
                                            )
                                        }
                                    )
                                }
                            }

                            SettingsManager.PHYSICAL_COVER_JEWEL_CASE -> {
                                SettingsSection(title = "Opciones del estuche CD") {
                                    SettingsPreferenceItem(
                                        headlineText = "Reflejo y parallax con giroscopio",
                                        supportingText = "Reacciona al inclinar el teléfono (sensor de baja frecuencia)",
                                        icon = Icons.Default.ScreenRotation,
                                        position = SectionPosition.SINGLE,
                                        trailingContent = {
                                            BouncySwitch(
                                                checked = jewelCaseGyroEnabled,
                                                onCheckedChange = {
                                                    jewelCaseGyroEnabled = it
                                                    settingsManager.jewelCaseGyroEnabled = it
                                                },
                                                thumbContent = {
                                                    Icon(
                                                        imageVector = if (jewelCaseGyroEnabled) Icons.Default.Check else Icons.Default.Close,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                                    )
                                                }
                                            )
                                        }
                                    )
                                }
                            }

                            SettingsManager.PHYSICAL_COVER_CASSETTE -> {
                                SettingsSection(title = "Opciones del casete") {
                                    SettingsPreferenceItem(
                                        headlineText = "Fuente de la etiqueta manuscrita",
                                        supportingText = "Usa la tipografía elegida en Fuentes (tocar para cambiar)",
                                        icon = Icons.Default.FontDownload,
                                        position = SectionPosition.SINGLE,
                                        onClick = {
                                            context.startActivity(Intent(context, FontCustomizationActivity::class.java))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Cover Size
                SettingsSection(title = stringResource(R.string.cover_size)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(stringResource(R.string.size_small), style = MaterialTheme.typography.labelSmall, color = if (coverScale == 0.70f) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant))
                                Text(stringResource(R.string.size_medium), style = MaterialTheme.typography.labelSmall, color = if (coverScale == 0.85f) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant))
                                Text(stringResource(R.string.size_large), style = MaterialTheme.typography.labelSmall, color = if (coverScale == 1.0f) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant))
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (hasBlurBackground) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val sizes = listOf(
                                    0.70f to "70%",
                                    0.85f to "85%",
                                    1.0f to "100%"
                                )
                                sizes.forEach { (scaleVal, text) ->
                                    val isSelected = coverScale == scaleVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else Color.Transparent)
                                            .bounceClick()
                                            .clickable {
                                                coverScale = scaleVal
                                                settingsManager.coverScale = scaleVal
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = text,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) (if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSecondaryContainer)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section: Circular Effects (visible when coverShape == 2)
                AnimatedVisibility(
                    visible = coverShape == 2,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        SettingsSection(title = stringResource(R.string.circular_effects)) {
                            SettingsPreferenceItem(
                                headlineText = stringResource(R.string.cover_spin),
                                supportingText = stringResource(R.string.cover_spin_desc),
                                icon = Icons.Default.Refresh,
                                position = SectionPosition.FIRST,
                                trailingContent = {
                                    BouncySwitch(
                                        checked = coverSpin,
                                        onCheckedChange = {
                                            coverSpin = it
                                            settingsManager.coverSpin = it
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (coverSpin) Icons.Default.Check else Icons.Default.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize)
                                            )
                                        }
                                    )
                                }
                            )

                            SettingsPreferenceItem(
                                headlineText = stringResource(R.string.cover_vinyl),
                                supportingText = stringResource(R.string.cover_vinyl_desc),
                                icon = Icons.Default.Album,
                                position = SectionPosition.LAST,
                                trailingContent = {
                                    BouncySwitch(
                                        checked = coverVinylEffect,
                                        onCheckedChange = {
                                            coverVinylEffect = it
                                            settingsManager.coverVinylEffect = it
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (coverVinylEffect) Icons.Default.Check else Icons.Default.Close,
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

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Progress Bar Style (Wave vs Straight/Linear)
                SettingsSection(title = stringResource(R.string.progress_bar_style_title)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val cardShape = RoundedCornerShape(20.dp)

                            // Option 0: Wave (Onda)
                            val isWaveSelected = progressBarStyle == 0
                            Surface(
                                onClick = {
                                    progressBarStyle = 0
                                    settingsManager.progressBarStyle = 0
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick()
                                    .clip(cardShape),
                                shape = cardShape,
                                color = if (isWaveSelected) {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                },
                                border = BorderStroke(
                                    width = 2.dp,
                                    color = if (isWaveSelected) {
                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Transparent
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.progress_bar_wave),
                                            fontWeight = if (isWaveSelected) FontWeight.Bold else FontWeight.Medium,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isWaveSelected) {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                            } else {
                                                if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isWaveSelected) {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            border = if (!isWaveSelected) BorderStroke(1.5.dp, if (hasBlurBackground) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline) else null,
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            if (isWaveSelected) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    LinearWavyProgressIndicator(
                                        progress = { 0.65f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        color = if (isWaveSelected) {
                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        },
                                        trackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        amplitude = { 1f }
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }

                            // Option 1: Linear / Straight (Recta)
                            val isLinearSelected = progressBarStyle == 1
                            Surface(
                                onClick = {
                                    progressBarStyle = 1
                                    settingsManager.progressBarStyle = 1
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick()
                                    .clip(cardShape),
                                shape = cardShape,
                                color = if (isLinearSelected) {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                },
                                border = BorderStroke(
                                    width = 2.dp,
                                    color = if (isLinearSelected) {
                                        if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Transparent
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.progress_bar_line),
                                            fontWeight = if (isLinearSelected) FontWeight.Bold else FontWeight.Medium,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isLinearSelected) {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                            } else {
                                                if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isLinearSelected) {
                                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            border = if (!isLinearSelected) BorderStroke(1.5.dp, if (hasBlurBackground) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline) else null,
                                            modifier = Modifier.size(18.dp)
                                        ) {
                                            if (isLinearSelected) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    LinearProgressIndicator(
                                        progress = { 0.65f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        color = if (isLinearSelected) {
                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        },
                                        trackColor = if (hasBlurBackground) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                        drawStopIndicator = {}
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Controls Button Style
                SettingsSection(title = stringResource(R.string.controls_style_title)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = cardBgColor,
                        tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val styles = listOf(
                                0 to stringResource(R.string.shape_default),
                                1 to "Play 2",
                                2 to "Play 3"
                            )

                            styles.forEach { (index, label) ->
                                val isSelected = controlsIconStyle == index

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .bounceClick()
                                        .clickable {
                                            controlsIconStyle = index
                                            settingsManager.controlsIconStyle = index
                                        }
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                        },
                                        border = BorderStroke(2.dp, if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else Color.Transparent),
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            ReusableSkipIcon(
                                                isNext = true,
                                                controlsIconStyle = index,
                                                isControlsFilled = isControlsFilled,
                                                tint = if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)),
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) (if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary) else (if (hasBlurBackground) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Controls Settings (Filled & Custom Colors)
                SettingsSection(title = stringResource(R.string.categories)) {
                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.controls_filled),
                        supportingText = stringResource(R.string.controls_filled_desc),
                        icon = Icons.Default.CheckCircle,
                        position = SectionPosition.FIRST,
                        trailingContent = {
                            BouncySwitch(
                                checked = isControlsFilled,
                                onCheckedChange = {
                                    isControlsFilled = it
                                    settingsManager.isControlsFilled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isControlsFilled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.controls_custom_color),
                        supportingText = stringResource(R.string.controls_custom_color_desc),
                        icon = Icons.Default.Palette,
                        position = if (useCustomControlsColor) SectionPosition.MIDDLE else SectionPosition.LAST,
                        trailingContent = {
                            BouncySwitch(
                                checked = useCustomControlsColor,
                                onCheckedChange = {
                                    useCustomControlsColor = it
                                    settingsManager.useCustomControlsColor = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (useCustomControlsColor) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    if (useCustomControlsColor) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 1.dp),
                            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                            color = cardBgColor,
                            tonalElevation = if (hasBlurBackground) 0.dp else 1.dp
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = stringResource(R.string.color_palette),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    val palettes = listOf(
                                        0 to MaterialTheme.colorScheme.primary, // App default / Material You
                                        1 to Color(0xFFB04B38), // Sunset Peach
                                        2 to Color(0xFF386B52), // Sage Green
                                        3 to Color(0xFF2E6580), // Ocean Breeze
                                        4 to Color(0xFF6E568F), // Lavender Mist
                                        5 to Color(0xFF7F5700), // Warm Amber
                                        6 to (if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFF141316)) // Black
                                    )
                                    palettes.forEach { (index, color) ->
                                        val isSelected = controlsColorPalette == index
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                                .then(
                                                    if (index == 6 && !isSelected) {
                                                        Modifier.border(
                                                            1.5.dp,
                                                            if (hasBlurBackground) Color.White.copy(alpha = 0.45f)
                                                            else (if (isDarkTheme) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.20f)),
                                                            CircleShape
                                                        )
                                                    } else Modifier
                                                )
                                                .bounceClick()
                                                .clickable {
                                                    controlsColorPalette = index
                                                    settingsManager.controlsColorPalette = index
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Default.Check,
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

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Gestures
                SettingsSection(title = stringResource(R.string.gesture)) {
                    val masterPosition = if (isGesturesEnabled) SectionPosition.FIRST else SectionPosition.SINGLE
                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.enable_gestures),
                        supportingText = stringResource(R.string.enable_gestures_desc),
                        icon = Icons.Default.Gesture,
                        position = masterPosition,
                        trailingContent = {
                            BouncySwitch(
                                checked = isGesturesEnabled,
                                onCheckedChange = {
                                    isGesturesEnabled = it
                                    settingsManager.isGesturesEnabled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isGesturesEnabled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )

                    AnimatedVisibility(
                        visible = isGesturesEnabled,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        val actionLabel = when (swipeUpAction) {
                            1 -> stringResource(R.string.open_queue)
                            2 -> stringResource(R.string.eq_title)
                            3 -> stringResource(R.string.add_to_playlist)
                            4 -> stringResource(R.string.option_share)
                            else -> stringResource(R.string.disabled)
                        }
                        SettingsPreferenceItem(
                            headlineText = stringResource(R.string.change_gesture),
                            supportingText = actionLabel,
                            icon = Icons.Default.SwipeUp,
                            position = SectionPosition.LAST,
                            onClick = { showSwipeUpOptions = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Player Modes
                SettingsSection(title = stringResource(R.string.player_modes_title)) {
                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.quick_player),
                        supportingText = stringResource(R.string.use_quick_player_desc),
                        icon = Icons.Default.Speed,
                        position = SectionPosition.SINGLE,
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
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section: Lyrics
                SettingsSection(title = stringResource(R.string.option_lyrics)) {
                    SettingsPreferenceItem(
                        headlineText = stringResource(R.string.lyrics_on_cover_title),
                        supportingText = stringResource(R.string.lyrics_on_cover_desc),
                        icon = Icons.Default.Lyrics,
                        position = SectionPosition.SINGLE,
                        trailingContent = {
                            BouncySwitch(
                                checked = isLyricsOnCoverEnabled,
                                onCheckedChange = {
                                    isLyricsOnCoverEnabled = it
                                    settingsManager.isLyricsOnCoverEnabled = it
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (isLyricsOnCoverEnabled) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize)
                                    )
                                }
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // BottomSheet selector de los 4 slots de accesos rápidos (Plan 1C)
            val activeEditSlotIndex = editingSlotIndex
            if (activeEditSlotIndex != null) {
                val currentAssignedSlot = layoutConfig.quickActionSlots.getOrNull(activeEditSlotIndex)
                ModalBottomSheet(
                    onDismissRequest = { editingSlotIndex = null },
                    containerColor = if (hasBlurBackground) Color.Transparent else MaterialTheme.colorScheme.surface,
                    dragHandle = null,
                    contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
                ) {
                    AppBlurBackdrop(
                        hasBlurBackground = hasBlurBackground,
                        isDarkTheme = isDarkTheme,
                        currentSong = currentSong,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = 24.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                BottomSheetDefaults.DragHandle(
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Slot #${activeEditSlotIndex + 1} · Acceso rápido",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Si elegís una acción ya en uso, intercambiará de lugar automáticamente",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuickActionSlot.entries.forEach { option ->
                                    val isCurrent = option == currentAssignedSlot
                                    val otherSlotIndex = layoutConfig.quickActionSlots.indexOf(option)
                                        .takeIf { it != -1 && it != activeEditSlotIndex }

                                    Surface(
                                        onClick = {
                                            updateLayout(
                                                assignQuickSlotInConfig(
                                                    config = layoutConfig,
                                                    slotIndex = activeEditSlotIndex,
                                                    newSlot = option
                                                )
                                            )
                                            editingSlotIndex = null
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isCurrent) {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                        } else {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = if (isCurrent) {
                                            BorderStroke(1.5.dp, if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary)
                                        } else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isCurrent) {
                                                    if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (hasBlurBackground) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                                                },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = option.toIcon(outputIcon = playbackManager.currentOutputIcon),
                                                        contentDescription = null,
                                                        tint = if (isCurrent) {
                                                            if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(14.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = option.displayName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (otherSlotIndex != null) {
                                                    Text(
                                                        text = "En uso en Slot #${otherSlotIndex + 1} (se intercambiará)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.68f) else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }

                                            when {
                                                isCurrent -> Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                otherSlotIndex != null -> Icon(
                                                    imageVector = Icons.Default.SwapHoriz,
                                                    contentDescription = null,
                                                    tint = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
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

            if (showSwipeUpOptions) {
                val swipeUpOptions = listOf(
                    stringResource(R.string.disabled),
                    stringResource(R.string.open_queue),
                    stringResource(R.string.eq_title),
                    stringResource(R.string.add_to_playlist),
                    stringResource(R.string.option_share)
                )
                ModalBottomSheet(
                    onDismissRequest = { showSwipeUpOptions = false },
                    containerColor = if (hasBlurBackground) Color.Transparent else MaterialTheme.colorScheme.surface,
                    dragHandle = null,
                    contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
                ) {
                    AppBlurBackdrop(
                        hasBlurBackground = hasBlurBackground,
                        isDarkTheme = isDarkTheme,
                        currentSong = currentSong,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = 24.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                BottomSheetDefaults.DragHandle(
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.change_gesture),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                            )
                            swipeUpOptions.forEachIndexed { index, title ->
                                val isSelected = swipeUpAction == index
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            swipeUpAction = index
                                            settingsManager.swipeUpAction = index
                                            showSwipeUpOptions = false
                                        }
                                        .padding(horizontal = 24.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null,
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary,
                                            unselectedColor = if (hasBlurBackground) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = title,
                                        color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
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
