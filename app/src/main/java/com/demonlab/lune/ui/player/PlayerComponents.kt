package com.demonlab.lune.ui.player

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Vibrator
import androidx.core.content.ContextCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import kotlin.math.pow
import kotlin.math.roundToInt
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demonlab.lune.R
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.tools.toArtwork
import com.demonlab.lune.ui.data.Album
import com.demonlab.lune.ui.components.SongCoverImage
import com.demonlab.lune.ui.components.VinylRecordAsyncCover
import com.demonlab.lune.ui.components.WaveformVisualizer
import com.demonlab.lune.ui.activities.AmbientStandbyActivity
import com.demonlab.lune.ui.activities.EqualizerActivity
import com.demonlab.lune.ui.activities.InteractiveVinylCover
import com.demonlab.lune.ui.activities.JewelCaseCover
import com.demonlab.lune.ui.activities.RetroCassetteCover
import com.demonlab.lune.ui.sharecard.ShareCardEditorSheet
import com.demonlab.lune.ui.sharecard.ShareCardTemplate
import com.demonlab.lune.ui.sheets.AddToPlaylistDialog
import com.demonlab.lune.ui.sheets.AudioDetailsBottomSheet
import com.demonlab.lune.ui.sheets.CustomRepeatDialog
import com.demonlab.lune.ui.sheets.GoToArtistOrAlbumBottomSheet
import com.demonlab.lune.ui.sheets.PlayerOptionsBottomSheet
import com.demonlab.lune.ui.sheets.QueueBottomSheet
import com.demonlab.lune.ui.sheets.VisualizerSettingsBottomSheet
import com.demonlab.lune.ui.theme.getControlsPrimaryColor
import com.demonlab.lune.ui.utils.bounceClick
import com.demonlab.lune.ui.utils.formatDuration
import com.demonlab.lune.ui.utils.songSwipeGestures
import com.demonlab.lune.ui.utils.triggerLightVibration
import com.demonlab.lune.ui.viewmodels.MusicViewModel
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ============================================================================
// Plan 1C: Constructor modular del reproductor (Live Slot Editor)
// ============================================================================

data class QuickActionState(
    val isFavorite: Boolean = false,
    val isLyricsVisible: Boolean = false,
    val isSleepTimerActive: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val isEqualizerEnabled: Boolean = false,
    val isQueueOpen: Boolean = false
)

data class QuickActionCallbacks(
    val onFavoriteClick: () -> Unit = {},
    val onQueueClick: () -> Unit = {},
    val onEqualizerClick: () -> Unit = {},
    val onLyricsClick: () -> Unit = {},
    val onSleepTimerClick: () -> Unit = {},
    val onPlaybackSpeedClick: () -> Unit = {},
    val onOpenFolderClick: () -> Unit = {},
    val onAddToPlaylistClick: () -> Unit = {},
    val onShuffleClick: () -> Unit = {},
    val onRepeatClick: () -> Unit = {},
    val onRepeatLongClick: (() -> Unit)? = null,
    val onShareClick: () -> Unit = {},
    val onAudioOutputClick: () -> Unit = {}
)

fun QuickActionSlot.toIcon(
    state: QuickActionState = QuickActionState(),
    outputIcon: ImageVector? = null
): ImageVector = when (this) {
    QuickActionSlot.FAVORITE -> if (state.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder
    QuickActionSlot.QUEUE -> Icons.AutoMirrored.Filled.QueueMusic
    QuickActionSlot.EQUALIZER -> Icons.Default.GraphicEq
    QuickActionSlot.LYRICS -> Icons.Default.Lyrics
    QuickActionSlot.SLEEP_TIMER -> Icons.Default.Timer
    QuickActionSlot.PLAYBACK_SPEED -> Icons.Default.Speed
    QuickActionSlot.OPEN_FOLDER -> Icons.Default.Folder
    QuickActionSlot.ADD_TO_PLAYLIST -> Icons.AutoMirrored.Filled.PlaylistAdd
    QuickActionSlot.SHUFFLE -> Icons.Default.Shuffle
    QuickActionSlot.REPEAT -> if (state.repeatMode == 1) Icons.Default.RepeatOne else Icons.Default.Repeat
    QuickActionSlot.SHARE -> Icons.Default.Share
    QuickActionSlot.AUDIO_OUTPUT -> outputIcon ?: Icons.Default.Headphones
}

fun QuickActionSlot.isSlotActive(state: QuickActionState): Boolean = when (this) {
    QuickActionSlot.FAVORITE -> state.isFavorite
    QuickActionSlot.LYRICS -> state.isLyricsVisible
    QuickActionSlot.SLEEP_TIMER -> state.isSleepTimerActive
    QuickActionSlot.PLAYBACK_SPEED -> abs(state.playbackSpeed - 1.0f) > 0.01f
    QuickActionSlot.SHUFFLE -> state.isShuffleEnabled
    QuickActionSlot.REPEAT -> state.repeatMode > 0
    QuickActionSlot.EQUALIZER -> state.isEqualizerEnabled
    QuickActionSlot.QUEUE -> state.isQueueOpen
    else -> false
}

fun QuickActionSlot.resolveLabel(state: QuickActionState = QuickActionState()): String = when (this) {
    QuickActionSlot.PLAYBACK_SPEED -> {
        if (abs(state.playbackSpeed - 1.0f) > 0.01f) {
            formatSpeedBadge(state.playbackSpeed)
        } else {
            displayName
        }
    }
    QuickActionSlot.ADD_TO_PLAYLIST -> "Playlist"
    QuickActionSlot.AUDIO_OUTPUT -> "Salida"
    else -> displayName
}

private fun formatSpeedBadge(speed: Float): String {
    val rounded = (speed * 100f).roundToInt() / 100f
    return when {
        rounded % 1f == 0f -> "${rounded.toInt()}x"
        (rounded * 10f) % 1f == 0f -> String.format(Locale.US, "%.1fx", rounded)
        else -> String.format(Locale.US, "%.2fx", rounded)
    }
}

private fun dispatchQuickAction(slot: QuickActionSlot, callbacks: QuickActionCallbacks) {
    when (slot) {
        QuickActionSlot.FAVORITE -> callbacks.onFavoriteClick()
        QuickActionSlot.QUEUE -> callbacks.onQueueClick()
        QuickActionSlot.EQUALIZER -> callbacks.onEqualizerClick()
        QuickActionSlot.LYRICS -> callbacks.onLyricsClick()
        QuickActionSlot.SLEEP_TIMER -> callbacks.onSleepTimerClick()
        QuickActionSlot.PLAYBACK_SPEED -> callbacks.onPlaybackSpeedClick()
        QuickActionSlot.OPEN_FOLDER -> callbacks.onOpenFolderClick()
        QuickActionSlot.ADD_TO_PLAYLIST -> callbacks.onAddToPlaylistClick()
        QuickActionSlot.SHUFFLE -> callbacks.onShuffleClick()
        QuickActionSlot.REPEAT -> callbacks.onRepeatClick()
        QuickActionSlot.SHARE -> callbacks.onShareClick()
        QuickActionSlot.AUDIO_OUTPUT -> callbacks.onAudioOutputClick()
    }
}

@Composable
fun EditableBlockWrapper(
    blockItem: PlayerBlockItem,
    isEditMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useDarkOverlay: Boolean = true,
    content: @Composable () -> Unit
) {
    if (!isEditMode) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            content()
        }
        return
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> primaryColor
            !blockItem.isVisible -> if (useDarkOverlay) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.20f)
            else -> if (useDarkOverlay) Color.White.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.24f)
        },
        animationSpec = tween(180),
        label = "editableBlockBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> primaryColor.copy(alpha = 0.16f)
            !blockItem.isVisible -> if (useDarkOverlay) Color.Black.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.08f)
            else -> if (useDarkOverlay) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.16f)
        },
        animationSpec = tween(180),
        label = "editableBlockBg"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (blockItem.isVisible) {
            content()
        } else {
            val mutedTint = if (useDarkOverlay) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = mutedTint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${blockItem.type.displayName} (oculto)",
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ModularPlayerBody(
    config: PlayerLayoutConfig,
    isEditMode: Boolean,
    artworkContent: @Composable (Modifier) -> Unit,
    trackInfoContent: @Composable () -> Unit,
    audioBadgesContent: @Composable () -> Unit,
    inlineLyricsContent: @Composable () -> Unit,
    progressBarContent: @Composable () -> Unit,
    primaryControlsContent: @Composable () -> Unit,
    quickActionState: QuickActionState,
    quickActionCallbacks: QuickActionCallbacks,
    modifier: Modifier = Modifier,
    selectedBlock: PlayerBlockType? = null,
    selectedSlotIndex: Int? = null,
    onSelectBlock: (PlayerBlockType) -> Unit = {},
    onSelectQuickSlot: (Int) -> Unit = {},
    excludeBlocks: Set<PlayerBlockType> = emptySet(),
    useBlurControls: Boolean = false,
    hasBlurBackground: Boolean = false,
    blurContainerColor: Color = Color.Black.copy(alpha = 0.5f),
    isAmoled: Boolean = false,
    isDarkTheme: Boolean = true,
    activeAccent: Color = MaterialTheme.colorScheme.primary,
    outputIcon: ImageVector? = null,
    isLandscape: Boolean = false,
    isCompact: Boolean = false,
    blockTransitionModifier: (PlayerBlockType) -> Modifier = { Modifier }
) {
    val baseBlocks = if (isEditMode) config.blocks else config.visibleBlocks
    val blocksToRender = baseBlocks.filterNot { it.type in excludeBlocks }
    val hasVisibleArtwork = blocksToRender.any { it.type == PlayerBlockType.ARTWORK && it.isVisible }

    val blockSpacing = when {
        isEditMode -> 6.dp
        isCompact -> 5.dp
        isLandscape -> 8.dp
        else -> 10.dp
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = if (!hasVisibleArtwork && !isEditMode) {
            Arrangement.spacedBy(blockSpacing, Alignment.CenterVertically)
        } else {
            Arrangement.spacedBy(blockSpacing)
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        blocksToRender.forEach { blockItem ->
            key(blockItem.type) {
                val isSelected = isEditMode && selectedBlock == blockItem.type
                val transitionMod = if (isEditMode) Modifier else blockTransitionModifier(blockItem.type)
                val baseBlockModifier = if (blockItem.type == PlayerBlockType.ARTWORK && blockItem.isVisible) {
                    Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth()
                        .heightIn(min = if (isEditMode) 96.dp else if (isCompact) 92.dp else 140.dp)
                } else {
                    Modifier.fillMaxWidth()
                }

                EditableBlockWrapper(
                    blockItem = blockItem,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    onClick = { onSelectBlock(blockItem.type) },
                    useDarkOverlay = isDarkTheme || hasBlurBackground || useBlurControls,
                    modifier = baseBlockModifier.then(transitionMod)
                ) {
                    when (blockItem.type) {
                        PlayerBlockType.ARTWORK -> artworkContent(Modifier.fillMaxSize())
                        PlayerBlockType.TRACK_INFO -> trackInfoContent()
                        PlayerBlockType.AUDIO_BADGES -> audioBadgesContent()
                        PlayerBlockType.INLINE_LYRICS -> inlineLyricsContent()
                        PlayerBlockType.PROGRESS_BAR -> progressBarContent()
                        PlayerBlockType.PRIMARY_CONTROLS -> primaryControlsContent()
                        PlayerBlockType.QUICK_ACTIONS -> QuickActionSlotsRow(
                            slots = config.quickActionSlots,
                            state = quickActionState,
                            callbacks = quickActionCallbacks,
                            isEditMode = isEditMode,
                            selectedSlotIndex = selectedSlotIndex,
                            onSlotEditClick = { index ->
                                onSelectBlock(PlayerBlockType.QUICK_ACTIONS)
                                onSelectQuickSlot(index)
                            },
                            useBlurControls = useBlurControls,
                            hasBlurBackground = hasBlurBackground,
                            blurContainerColor = blurContainerColor,
                            isAmoled = isAmoled,
                            isDarkTheme = isDarkTheme,
                            activeAccent = activeAccent,
                            outputIcon = outputIcon,
                            isLandscape = isLandscape,
                            isCompact = isCompact
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionSlotsRow(
    slots: List<QuickActionSlot>,
    state: QuickActionState,
    callbacks: QuickActionCallbacks,
    isEditMode: Boolean,
    selectedSlotIndex: Int?,
    onSlotEditClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    useBlurControls: Boolean = false,
    hasBlurBackground: Boolean = false,
    blurContainerColor: Color = Color.Black.copy(alpha = 0.5f),
    isAmoled: Boolean = false,
    isDarkTheme: Boolean = true,
    activeAccent: Color = MaterialTheme.colorScheme.primary,
    outputIcon: ImageVector? = null,
    isLandscape: Boolean = false,
    isCompact: Boolean = false
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        slots.forEachIndexed { index, slot ->
            val isSlotSelected = isEditMode && selectedSlotIndex == index
            val isActive = !isEditMode && slot.isSlotActive(state)
            val label = slot.resolveLabel(state)
            val icon = slot.toIcon(state = state, outputIcon = outputIcon)

            QuickActionSlotPill(
                slotIndex = index,
                icon = icon,
                label = label,
                isActive = isActive,
                isEditMode = isEditMode,
                isSlotSelected = isSlotSelected,
                onClick = {
                    if (isEditMode) {
                        onSlotEditClick(index)
                    } else {
                        dispatchQuickAction(slot, callbacks)
                    }
                },
                onLongClick = if (!isEditMode && slot == QuickActionSlot.REPEAT) {
                    callbacks.onRepeatLongClick
                } else {
                    null
                },
                useBlurControls = useBlurControls,
                hasBlurBackground = hasBlurBackground,
                blurContainerColor = blurContainerColor,
                isAmoled = isAmoled,
                isDarkTheme = isDarkTheme,
                activeAccent = activeAccent,
                isLandscape = isLandscape,
                isCompact = isCompact,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickActionSlotPill(
    slotIndex: Int,
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    isEditMode: Boolean,
    isSlotSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    useBlurControls: Boolean = false,
    hasBlurBackground: Boolean = false,
    blurContainerColor: Color = Color.Black.copy(alpha = 0.5f),
    isAmoled: Boolean = false,
    isDarkTheme: Boolean = true,
    activeAccent: Color = MaterialTheme.colorScheme.primary,
    isLandscape: Boolean = false,
    isCompact: Boolean = false
) {
    val isBlur = useBlurControls || hasBlurBackground
    val highlighted = isActive || isSlotSelected

    val outerCornerDp by animateDpAsState(
        targetValue = if (highlighted) 14.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "quickSlotOuterCorner"
    )
    val pillShape = RoundedCornerShape(outerCornerDp)

    val iconCornerPercent by animateIntAsState(
        targetValue = if (highlighted) 30 else 50,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "quickSlotIconCorner"
    )
    val iconShape = RoundedCornerShape(percent = iconCornerPercent)

    val targetPillBg = when {
        isSlotSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
        isBlur -> if (isActive) Color.White.copy(alpha = 0.22f) else blurContainerColor
        isActive -> activeAccent.copy(alpha = 0.16f)
        isAmoled -> Color(0xFF222222)
        isDarkTheme -> Color.Black.copy(alpha = 0.40f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val pillBg by animateColorAsState(targetValue = targetPillBg, animationSpec = tween(200), label = "quickSlotBg")

    val targetIconBg = when {
        isSlotSelected -> MaterialTheme.colorScheme.primary
        isBlur -> if (isActive) Color.White else Color.White.copy(alpha = 0.14f)
        isActive -> activeAccent
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }
    val iconBg by animateColorAsState(targetValue = targetIconBg, animationSpec = tween(200), label = "quickSlotIconBg")

    val targetIconTint = when {
        isSlotSelected -> MaterialTheme.colorScheme.onPrimary
        isBlur -> if (isActive) Color.Black else Color.White.copy(alpha = 0.88f)
        isActive -> if (activeAccent.luminance() > 0.55f) Color(0xFF141316) else Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconTint by animateColorAsState(targetValue = targetIconTint, animationSpec = tween(200), label = "quickSlotIconTint")

    val targetLabelColor = when {
        isSlotSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isBlur -> if (isActive) Color.White else Color.White.copy(alpha = 0.82f)
        isActive -> activeAccent
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val labelColor by animateColorAsState(targetValue = targetLabelColor, animationSpec = tween(200), label = "quickSlotLabel")

    val borderStroke = when {
        isSlotSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        isEditMode -> BorderStroke(
            1.dp,
            if (isBlur || isDarkTheme) Color.White.copy(alpha = 0.32f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
        else -> null
    }

    val badgeSize = when {
        isCompact -> 24.dp
        isLandscape -> 26.dp
        else -> 28.dp
    }
    val iconSize = when {
        isCompact -> 14.dp
        isLandscape -> 15.dp
        else -> 16.dp
    }
    val verticalPadding = when {
        isCompact -> 5.dp
        isLandscape -> 6.dp
        else -> 8.dp
    }
    val labelSize = when {
        isCompact -> 9.sp
        isLandscape -> 10.sp
        else -> 10.5.sp
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Box(
        modifier = modifier
            .bounceClick(0.95f)
            .clip(pillShape)
            .background(pillBg, pillShape)
            .then(
                if (borderStroke != null) Modifier.border(borderStroke, pillShape) else Modifier
            )
            .then(clickModifier)
            .padding(horizontal = 4.dp, vertical = verticalPadding)
    ) {
        if (isEditMode) {
            Text(
                text = "#${slotIndex + 1}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isSlotSelected) {
                    MaterialTheme.colorScheme.primary
                } else if (isBlur || isDarkTheme) {
                    Color.White.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .background(iconBg, iconShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = labelSize,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun InlineLyricsCompactBlock(
    song: Song,
    playbackManager: PlaybackManager,
    isDarkTheme: Boolean,
    hasBlurBackground: Boolean,
    useBlurControls: Boolean,
    blurContainerColor: Color,
    isGradientEnabled: Boolean,
    isAmoled: Boolean,
    onOpenFullLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val containerBg = when {
        useBlurControls || hasBlurBackground -> blurContainerColor
        isAmoled -> Color(0xFF1A1A1A)
        isDarkTheme -> Color.Black.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val hasLyrics = playbackManager.currentLyrics != null
    val blockHeight = if (isCompact) 66.dp else 94.dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerBg,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (useBlurControls || hasBlurBackground || isDarkTheme) {
                Color.White.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(blockHeight)
            .clip(RoundedCornerShape(18.dp))
    ) {
        if (hasLyrics) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                CoverLyricsView(
                    song = song,
                    playbackManager = playbackManager,
                    isDarkTheme = isDarkTheme,
                    hasBlurBackground = hasBlurBackground,
                    isGradientEnabled = isGradientEnabled,
                    isAmoled = isAmoled,
                    onOpenFullLyrics = onOpenFullLyrics,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onOpenFullLyrics)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = null,
                    tint = if (useBlurControls || hasBlurBackground) {
                        Color.White.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.option_lyrics),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (useBlurControls || hasBlurBackground) {
                        Color.White.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun InlineLyricsPreviewBlock(
    useDarkOverlay: Boolean = true,
    activeAccent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val bgColor = if (useDarkOverlay) {
        Color.Black.copy(alpha = 0.32f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val mutedColor = if (useDarkOverlay) {
        Color.White.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val activeColor = if (useDarkOverlay) Color.White else activeAccent

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Cuando cae la noche en la ciudad",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "y el ritmo vuelve a empezar",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = activeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "todo brilla bajo la luz lunar",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================
// Componentes existentes + FullPlayer integrado con el constructor modular
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumStackedCarousel(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
    bottomPadding: Dp,
    hasBlurBackground: Boolean = false,
    activePlaylistId: Long? = null
) {
    val initialPage = remember(activePlaylistId, albums) {
        if (activePlaylistId != null) {
            val idx = albums.indexOfFirst { it.id == activePlaylistId }
            if (idx >= 0) idx else 0
        } else 0
    }
    val pagerState = rememberPagerState(pageCount = { albums.size })

    LaunchedEffect(activePlaylistId) {
        if (initialPage > 0) {
            pagerState.scrollToPage(initialPage)
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 32.dp, bottom = bottomPadding + 32.dp),
        pageSpacing = (-240).dp
    ) { page ->
        val album = albums[page]
        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
        val absPageOffset = abs(pageOffset)

        val scale = 1f - (absPageOffset * 0.1f).coerceIn(0f, 0.4f)
        val alpha = if (pageOffset > 3f || pageOffset < -1f) 0f else (1f - (absPageOffset * 0.3f)).coerceIn(0f, 1f)
        val translationY = if (pageOffset > 0) {
            (pageOffset * 60.dp.value)
        } else {
            -(pageOffset * 300.dp.value)
        }

        val zIndex = 100f - absPageOffset
        val isPlaying = album.id == activePlaylistId

        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    this.translationY = translationY
                    this.shadowElevation = if (pageOffset == 0f) 16f else 4f
                }
                .zIndex(zIndex)
                .fillMaxWidth(0.75f)
                .aspectRatio(0.85f)
                .clickable { onAlbumClick(album) },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxSize()
            ) {
                Box {
                    AsyncImage(
                        model = album.coverUrl ?: album.albumArtUri ?: R.drawable.ic_lune_placeholder,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (hasBlurBackground) Color.Black.copy(alpha = 0.60f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                            contentColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (isPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = Color.White
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                )
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = album.artist,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioQualityBadges(
    song: Song,
    runtimeSampleRate: Int?,
    runtimeBitDepth: Int?,
    runtimeBitrate: Int?,
    useBlurControls: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    enableScroll: Boolean = false,
    customActiveColor: Color? = null,
    isGradientEnabled: Boolean = false
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val isGradientActive = isGradientEnabled || settingsManager.isPlayerGradientBackgroundEnabled

    val format = song.format.uppercase().ifEmpty {
        song.path.substringAfterLast('.', "").uppercase().ifEmpty { "AUDIO" }
    }
    val effectiveSampleRate = runtimeSampleRate ?: song.sampleRate
    val effectiveBitDepth = runtimeBitDepth ?: song.bitDepth
    val effectiveBitrate = runtimeBitrate ?: song.bitrate

    val isHiRes = song.isHiRes ||
        ((effectiveSampleRate ?: 0) >= 48000 && (effectiveBitDepth ?: 0) >= 24) ||
        (effectiveSampleRate ?: 0) >= 88200 ||
        format in listOf("DSF", "DFF") ||
        ((effectiveBitrate ?: 0) >= 2304000)

    val isHiFi = !isHiRes && (song.isHiFi ||
        format in listOf("FLAC", "WAV", "ALAC", "APE", "AIFF", "WV", "WAVPACK") ||
        ((effectiveBitrate ?: 0) > 320000))

    val isHq = !isHiRes && !isHiFi && ((effectiveBitrate ?: 0) >= 256000)

    val tierName = when {
        isHiRes -> "HI-RES"
        isHiFi -> "HI-FI"
        isHq -> "HQ"
        else -> null
    }

    val dynamicPrimary = customActiveColor ?: MaterialTheme.colorScheme.primary

    val tierBg = when {
        isHiRes -> {
            if (!isDarkTheme) {
                Color(0xFF241A00).copy(alpha = if (isGradientActive || useBlurControls) 0.88f else 0.82f)
            } else {
                if (useBlurControls) Color(0xFFFFB300).copy(alpha = 0.28f)
                else if (isGradientActive) Color(0xFF261D00).copy(alpha = 0.75f)
                else Color(0xFFFFB300).copy(alpha = 0.20f)
            }
        }
        isHiFi -> {
            if (useBlurControls) {
                if (isDarkTheme) dynamicPrimary.copy(alpha = 0.24f) else dynamicPrimary.copy(alpha = 0.18f)
            } else if (isGradientActive) {
                if (isDarkTheme) dynamicPrimary.copy(alpha = 0.28f) else dynamicPrimary.copy(alpha = 0.18f)
            } else {
                dynamicPrimary.copy(alpha = 0.16f)
            }
        }
        else -> {
            if (useBlurControls) {
                if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
            } else if (isGradientActive) {
                if (isDarkTheme) Color.White.copy(alpha = 0.18f) else dynamicPrimary.copy(alpha = 0.14f)
            } else {
                dynamicPrimary.copy(alpha = 0.12f)
            }
        }
    }

    val tierBorder: BorderStroke? = when {
        isHiRes -> BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFFA000)))
        )
        isHiFi -> BorderStroke(1.dp, dynamicPrimary.copy(alpha = 0.35f))
        else -> BorderStroke(0.8.dp, if (useBlurControls && isDarkTheme) Color.White.copy(alpha = 0.25f) else dynamicPrimary.copy(alpha = 0.25f))
    }

    val tierColor = when {
        isHiRes -> if (!isDarkTheme) Color(0xFFFFD54F) else Color(0xFFFFC107)
        isHiFi -> dynamicPrimary
        else -> if (useBlurControls && isDarkTheme) Color.White else dynamicPrimary
    }

    val badgeBorder: BorderStroke? = when {
        useBlurControls -> BorderStroke(0.8.dp, if (isDarkTheme) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.15f))
        isGradientActive -> BorderStroke(1.dp, if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f))
        else -> BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    }

    val badgeBg = when {
        useBlurControls -> if (isDarkTheme) Color.Black.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.65f)
        isGradientActive -> {
            if (isDarkTheme) Color.Black.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        }
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }

    val badgeTextColor = when {
        useBlurControls -> if (isDarkTheme) Color.White else Color(0xFF1C1B1F)
        isGradientActive -> if (isDarkTheme) Color.White else MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface
    }

    val specsTextColor = when {
        useBlurControls -> if (isDarkTheme) Color.White.copy(alpha = 0.85f) else Color(0xFF1C1B1F).copy(alpha = 0.85f)
        isGradientActive -> if (isDarkTheme) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val sampleRateStr = effectiveSampleRate?.let {
        if (it % 1000 == 0) "${it / 1000} kHz" else "${String.format(Locale.US, "%.1f", it / 1000f)} kHz"
    }
    val bitDepthStr = effectiveBitDepth?.let { if (it > 0) "${it}-bit" else null }
    val bitrateStr = effectiveBitrate?.let { if (it > 0) "${it / 1000} kbps" else null }

    val specsText = when {
        bitDepthStr != null && sampleRateStr != null -> "$bitDepthStr / $sampleRateStr"
        sampleRateStr != null -> sampleRateStr
        bitrateStr != null -> bitrateStr
        else -> null
    }

    val badgeContent: @Composable () -> Unit = {
        if (tierName != null) {
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = tierBg,
                border = tierBorder
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    if (isHiRes) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = tierColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = tierName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = tierColor
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = badgeBg,
            border = badgeBorder
        ) {
            Text(
                text = format,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeTextColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        if (specsText != null) {
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = badgeBg,
                border = badgeBorder
            ) {
                Text(
                    text = specsText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = specsTextColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }

    if (enableScroll) {
        Box(
            modifier = modifier,
            contentAlignment = if (horizontalAlignment == Alignment.CenterHorizontally) Alignment.Center else Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .bounceClick()
                    .clickable { onClick() }
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp, horizontalAlignment),
                verticalAlignment = Alignment.CenterVertically
            ) {
                badgeContent()
            }
        }
    } else {
        Row(
            modifier = modifier
                .bounceClick()
                .clickable { onClick() },
            horizontalArrangement = Arrangement.spacedBy(5.dp, horizontalAlignment),
            verticalAlignment = Alignment.CenterVertically
        ) {
            badgeContent()
        }
    }
}

@Composable
fun UnifiedMarqueeHeader(
    song: Song,
    useBlurControls: Boolean,
    blurContainerColor: Color,
    isAmoled: Boolean,
    isDarkTheme: Boolean,
    settingsManager: SettingsManager,
    runtimeSampleRate: Int?,
    runtimeBitDepth: Int?,
    runtimeBitrate: Int?,
    onArtistClick: ((String) -> Unit)?,
    onAudioBadgesClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
    customActiveColor: Color? = null,
    isGradientEnabled: Boolean = false,
    showInlineAudioBadges: Boolean = true
) {
    key(song.id) {
        var marqueeOffset by remember(song.id) { mutableFloatStateOf(0f) }
        var isUserInteracting by remember(song.id) { mutableStateOf(false) }
        var containerWidth by remember { mutableIntStateOf(0) }
        var titleWidth by remember(song.id) { mutableIntStateOf(0) }
        var artistRowWidth by remember(song.id) { mutableIntStateOf(0) }

        val density = LocalDensity.current
        val speedPxPerSec = with(density) { 28.dp.toPx() }
        val spacingPx = with(density) { 40.dp.toPx() }

        val isTitleLong = containerWidth > 0 && titleWidth > containerWidth
        val isArtistLong = containerWidth > 0 && artistRowWidth > containerWidth
        val shouldScroll = isTitleLong || isArtistLong

        val cycle = when {
            isTitleLong && isArtistLong -> maxOf(titleWidth, artistRowWidth) + spacingPx
            isTitleLong -> titleWidth + spacingPx
            isArtistLong -> artistRowWidth + spacingPx
            else -> 0f
        }

        LaunchedEffect(song.id) {
            marqueeOffset = 0f
            isUserInteracting = false
        }

        LaunchedEffect(song.id, shouldScroll, isUserInteracting) {
            if (isUserInteracting || !shouldScroll) return@LaunchedEffect
            delay(1500L)
            var lastFrameNanos = withFrameNanos { it }
            while (isActive && !isUserInteracting && shouldScroll) {
                withFrameNanos { frameNanos ->
                    val dtSec = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    lastFrameNanos = frameNanos
                    marqueeOffset += speedPxPerSec * dtSec
                }
            }
        }

        val titleContent: @Composable (Boolean) -> Unit = { isMeasuring ->
            Text(
                text = song.title,
                style = if (isCompact) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Start,
                color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = if (isMeasuring) {
                    Modifier.onSizeChanged { titleWidth = it.width }
                } else {
                    Modifier
                }
            )
        }

        val artistRowContent: @Composable (Boolean) -> Unit = { isMeasuring ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp),
                modifier = if (isMeasuring) {
                    Modifier.onSizeChanged { artistRowWidth = it.width }
                } else {
                    Modifier
                }
            ) {
                Surface(
                    color = if (useBlurControls) blurContainerColor else if (isAmoled) Color(0xFF222222) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier
                        .bounceClick(0.95f)
                        .clickable { onArtistClick?.invoke(song.artist) }
                ) {
                    Text(
                        text = song.artist,
                        style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.padding(
                            horizontal = if (isCompact) 8.dp else 12.dp,
                            vertical = if (isCompact) 2.dp else 4.dp
                        )
                    )
                }

                if (showInlineAudioBadges && settingsManager.isBitrateOnPlayer) {
                    AudioQualityBadges(
                        song = song,
                        runtimeSampleRate = runtimeSampleRate,
                        runtimeBitDepth = runtimeBitDepth,
                        runtimeBitrate = runtimeBitrate,
                        useBlurControls = useBlurControls,
                        isDarkTheme = isDarkTheme,
                        onClick = onAudioBadgesClick,
                        horizontalAlignment = Alignment.Start,
                        enableScroll = false,
                        customActiveColor = customActiveColor,
                        isGradientEnabled = isGradientEnabled
                    )
                }
            }
        }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged { containerWidth = it.width }
                .pointerInput(song.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                            val downChange = downEvent.changes.firstOrNull { it.pressed } ?: continue
                            val downId = downChange.id
                            isUserInteracting = true

                            var isDragging = false
                            var totalDx = 0f
                            val touchSlop = viewConfiguration.touchSlop

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == downId }
                                    if (change == null || !change.pressed) {
                                        break
                                    }

                                    val dx = change.position.x - change.previousPosition.x
                                    val dy = change.position.y - change.previousPosition.y

                                    if (!isDragging) {
                                        totalDx += dx
                                        if (abs(totalDx) > touchSlop) {
                                            if (abs(totalDx) > abs(dy)) {
                                                isDragging = true
                                                change.consume()
                                                marqueeOffset = (marqueeOffset - dx).coerceAtLeast(0f)
                                            } else {
                                                break
                                            }
                                        }
                                    } else {
                                        change.consume()
                                        marqueeOffset = (marqueeOffset - dx).coerceAtLeast(0f)
                                    }
                                }
                            } finally {
                                isUserInteracting = false
                            }
                        }
                    }
                },
            horizontalAlignment = Alignment.Start
        ) {
            // Line 1: Song Title
            if (!isTitleLong) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                ) {
                    titleContent(true)
                }
            } else {
                val offsetInCycle = if (cycle > 0f) ((marqueeOffset % cycle) + cycle) % cycle else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative((-offsetInCycle).roundToInt(), 0)
                            }
                        }
                    ) {
                        titleContent(true)
                    }

                    Box(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative((-offsetInCycle + cycle).roundToInt(), 0)
                            }
                        }
                    ) {
                        titleContent(false)
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 6.dp))

            // Line 2: Artist & optional Audio Badges Row
            if (!isArtistLong) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                ) {
                    artistRowContent(true)
                }
            } else {
                val offsetInCycle = if (cycle > 0f) ((marqueeOffset % cycle) + cycle) % cycle else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative((-offsetInCycle).roundToInt(), 0)
                            }
                        }
                    ) {
                        artistRowContent(true)
                    }

                    Box(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                            val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
                            layout(layoutWidth, placeable.height) {
                                placeable.placeRelative((-offsetInCycle + cycle).roundToInt(), 0)
                            }
                        }
                    ) {
                        artistRowContent(false)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FullPlayer(
    song: Song,
    isPlaying: Boolean,
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onMinimize: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRefreshSongs: (() -> Unit)? = null,
    onSyncFavorite: ((Long, Boolean) -> Unit)? = null,
    showWaveform: Boolean,
    onToggleWaveform: () -> Unit,
    visualizerData: FloatArray = remember { FloatArray(0) },
    coverShape: Int,
    coverScale: Float,
    coverSpin: Boolean,
    coverVinylEffect: Boolean,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    useCustomControlsColor: Boolean,
    controlsColorPalette: Int,
    onShowLyrics: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isPlayerGradientBackgroundEnabled: Boolean = false,
    expansionFraction: Float = 1f,
    miniCoverBounds: Rect? = null,
    onOpenFolderClick: ((String) -> Unit)? = null,
    onSleepTimerClick: (() -> Unit)? = null,
    onPlaybackSpeedClick: (() -> Unit)? = null,
    onAudioOutputClick: (() -> Unit)? = null,
    isSleepTimerActive: Boolean = false
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val playbackManager = remember { PlaybackManager.getInstance(context) }
    val layoutConfig by settingsManager.playerLayoutConfig.collectAsState()

    val activity = context as? Activity

    var isGesturesEnabled by remember { mutableStateOf(settingsManager.isGesturesEnabled) }
    var swipeUpAction by remember { mutableIntStateOf(settingsManager.swipeUpAction) }
    var useAmoledPitchBlack by remember { mutableStateOf(settingsManager.useAmoledPitchBlack) }
    var isLyricsOnCoverEnabled by remember { mutableStateOf(settingsManager.isLyricsOnCoverEnabled) }
    var physicalCoverStyle by remember { mutableIntStateOf(settingsManager.physicalCoverStyle) }
    var jewelCaseGyroEnabled by remember { mutableStateOf(settingsManager.jewelCaseGyroEnabled) }
    var vinylScrubEnabled by remember { mutableStateOf(settingsManager.vinylScrubEnabled) }
    var currentPlaybackSpeed by remember { mutableFloatStateOf(settingsManager.playbackSpeed) }
    val showCoverLyrics = playbackManager.showCoverLyrics
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isGesturesEnabled = settingsManager.isGesturesEnabled
                swipeUpAction = settingsManager.swipeUpAction
                useAmoledPitchBlack = settingsManager.useAmoledPitchBlack
                isLyricsOnCoverEnabled = settingsManager.isLyricsOnCoverEnabled
                physicalCoverStyle = settingsManager.physicalCoverStyle
                jewelCaseGyroEnabled = settingsManager.jewelCaseGyroEnabled
                vinylScrubEnabled = settingsManager.vinylScrubEnabled
                currentPlaybackSpeed = settingsManager.playbackSpeed
                settingsManager.reloadPlayerLayoutConfig()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cassetteLabelFont = settingsManager.resolveFontFamily()
    val isInteractiveVinylScrubbing =
        physicalCoverStyle == SettingsManager.PHYSICAL_COVER_VINYL && vinylScrubEnabled

    val isCinematic = settingsManager.isCinematicPlayerEnabled

    val isLandscapeDevice = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isInMultiWindow = activity?.isInMultiWindowMode == true

    DisposableEffect(isCinematic, isLandscapeDevice, isInMultiWindow) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (!isInMultiWindow && (isCinematic || isLandscapeDevice)) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {
            if (!isInMultiWindow && (isCinematic || isLandscapeDevice)) {
                val window = activity?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }

    LaunchedEffect(song.id) {
        playbackManager.preloadSurroundingArtwork()
    }
    val liveVisualizerData by playbackManager.visualizerData.collectAsState()
    val effectiveVisualizerData = if (visualizerData.isNotEmpty()) visualizerData else liveVisualizerData

    DisposableEffect(isPlaying, showWaveform) {
        val hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission && isPlaying) {
            playbackManager.startVisualizer()
        }
        onDispose {
            if (!playbackManager.isMiniPlayerVisualizerEnabled) {
                playbackManager.stopVisualizer()
            }
        }
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistInPlayer by remember { mutableStateOf(false) }
    var showVisualizerSettings by remember { mutableStateOf(false) }
    var showCustomRepeatDialog by remember { mutableStateOf(false) }
    var showArtistOrAlbumSheet by remember { mutableStateOf(false) }
    var showShareCardSheet by remember { mutableStateOf(false) }

    val shareCurrentSong: () -> Unit = remember(context, song.path) {
        {
            try {
                val file = File(song.path)
                if (file.exists()) {
                    val contentUri = FileProvider.getUriForFile(
                        context,
                        "com.demonlab.lune.fileprovider",
                        file
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/*"
                        putExtra(Intent.EXTRA_STREAM, contentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.option_share)))
                }
            } catch (_: Throwable) {}
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "CoverAnimation")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1.1f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Scale"
    )
    val orbitX by infiniteTransition.animateFloat(
        initialValue = -0.05f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(23000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OrbitX"
    )
    val orbitY by infiniteTransition.animateFloat(
        initialValue = -0.04f,
        targetValue = 0.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(29000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OrbitY"
    )

    val isSystemDark = isSystemInDarkTheme()
    val isDarkTheme = when (settingsManager.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemDark
    }
    val isAmoled = isDarkTheme && useAmoledPitchBlack

    val hasBlurBackground = settingsManager.isBlurEnabled &&
        (if (isCinematic) settingsManager.isBlurCinematicMode
        else if (isDarkTheme) settingsManager.isBlurDarkMode else settingsManager.isBlurLightMode)
    val useBlurControls = hasBlurBackground && settingsManager.isBlurControlsEnabled
    val isGradientEnabled = isPlayerGradientBackgroundEnabled || settingsManager.isPlayerGradientBackgroundEnabled
    val coverPalette = rememberCoverPalette(song = song, isDarkTheme = isDarkTheme)

    val blurContainerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.35f)
    val blurPlayContainerColor = if (isDarkTheme) Color.Black.copy(alpha = 0.70f) else Color.Black.copy(alpha = 0.50f)

    val infiniteSpinTransition = rememberInfiniteTransition(label = "PlayerCoverSpin")
    val spinRotation by infiniteSpinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinAnimation"
    )

    val coroutineScope = rememberCoroutineScope()
    val coverBounceScale = remember { Animatable(1f) }
    var lastSongId by remember { mutableStateOf<Long?>(null) }
    var lastBounceTime by remember { mutableLongStateOf(0L) }
    val favoriteGlowAnim = remember { Animatable(0f) }
    var glowJob by remember { mutableStateOf<Job?>(null) }

    val triggerFavoriteToggle: () -> Unit = {
        playbackManager.toggleFavorite { updatedSong ->
            onSyncFavorite?.invoke(updatedSong.id, updatedSong.isFavorite)
        }
        glowJob?.cancel()
        glowJob = coroutineScope.launch {
            favoriteGlowAnim.snapTo(0f)
            favoriteGlowAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
            favoriteGlowAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 1400, easing = LinearOutSlowInEasing)
            )
        }
    }

    val triggerLyricsAction: () -> Unit = {
        if (isLyricsOnCoverEnabled) {
            playbackManager.toggleCoverLyrics()
        } else {
            onShowLyrics()
        }
    }

    val triggerCoverBounce: () -> Unit = remember(coroutineScope) {
        {
            val now = System.currentTimeMillis()
            if (now - lastBounceTime > 150) {
                lastBounceTime = now
                coroutineScope.launch {
                    coverBounceScale.animateTo(
                        targetValue = 0.92f,
                        animationSpec = tween(durationMillis = 75, easing = FastOutSlowInEasing)
                    )
                    coverBounceScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
    }

    LaunchedEffect(song.id) {
        if (lastSongId == null) {
            lastSongId = song.id
            return@LaunchedEffect
        }
        if (lastSongId != song.id) {
            lastSongId = song.id
            triggerCoverBounce()
        }
    }

    val handleNext = remember(onNext, triggerCoverBounce) {
        {
            triggerCoverBounce()
            onNext()
        }
    }

    val handlePrevious = remember(onPrevious, triggerCoverBounce) {
        {
            triggerCoverBounce()
            onPrevious()
        }
    }

    var showAudioDetailsSheet by remember { mutableStateOf(false) }
    var runtimeSampleRate by remember(song.id) { mutableStateOf(song.sampleRate) }
    var runtimeBitDepth by remember(song.id) { mutableStateOf(song.bitDepth) }
    var runtimeBitrate by remember(song.id) { mutableStateOf(song.bitrate) }

    val playingFromContext = remember(song.id, playbackManager.activePlaylistId, playbackManager.activePlaylistName, playbackManager.activeCategory) {
        when {
            playbackManager.activePlaylistId == -300L -> context.getString(R.string.playing_from_search)
            !playbackManager.activePlaylistName.isNullOrBlank() -> playbackManager.activePlaylistName!!
            playbackManager.activeCategory == "ALL" -> context.getString(R.string.tab_all)
            playbackManager.activeCategory == "FAVORITES" -> context.getString(R.string.tab_favorites)
            playbackManager.activeCategory == "HOME" || playbackManager.activeCategory == "RESUME" -> context.getString(R.string.tab_home)
            playbackManager.activeCategory == "ALBUMS" -> song.album.ifBlank { context.getString(R.string.tab_albums_real) }
            playbackManager.activeCategory == "ARTISTS" -> song.artist.ifBlank { context.getString(R.string.tab_artists) }
            playbackManager.activeCategory == "FOLDERS" -> song.folderName.ifBlank { context.getString(R.string.tab_folders) }
            playbackManager.activeCategory == "PLAYLISTS" -> context.getString(R.string.playlists)
            playbackManager.activeCategory == "MIXES" -> context.getString(R.string.tab_mixes)
            playbackManager.activeCategory == "GENRES" -> song.genre ?: context.getString(R.string.tab_genres)
            song.album.isNotBlank() -> song.album
            else -> context.getString(R.string.tab_all)
        }
    }

    LaunchedEffect(song.id, song.path) {
        if ((runtimeSampleRate == null || runtimeBitDepth == null || runtimeBitrate == null) && song.path.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val file = File(song.path)
                    if (file.exists()) {
                        val audioFile = org.jaudiotagger.audio.AudioFileIO.read(file)
                        val header = audioFile.audioHeader
                        if (runtimeSampleRate == null) runtimeSampleRate = header.sampleRateAsNumber
                        if (runtimeBitDepth == null) runtimeBitDepth = header.bitsPerSample
                        if (runtimeBitrate == null) runtimeBitrate = (header.bitRateAsNumber * 1000).toInt()
                    }
                } catch (_: Throwable) {
                    try {
                        val extractor = android.media.MediaExtractor()
                        extractor.setDataSource(song.path)
                        for (i in 0 until extractor.trackCount) {
                            val format = extractor.getTrackFormat(i)
                            val mime = format.getString(android.media.MediaFormat.KEY_MIME)
                            if (mime?.startsWith("audio/") == true) {
                                if (runtimeSampleRate == null && format.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                                    runtimeSampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                                }
                                if (runtimeBitrate == null && format.containsKey(android.media.MediaFormat.KEY_BIT_RATE)) {
                                    runtimeBitrate = format.getInteger(android.media.MediaFormat.KEY_BIT_RATE)
                                }
                                break
                            }
                        }
                        extractor.release()
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val isMultiWindow = activity?.isInMultiWindowMode == true
        val isDeviceLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val isFloatingWindow = (isMultiWindow && (maxWidth < 560.dp || maxHeight < 620.dp)) ||
            (maxHeight < 560.dp && maxWidth < 380.dp)
        val isLandscape = if (isFloatingWindow) (maxWidth > maxHeight) else isDeviceLandscape

        val bgAlpha = expansionFraction.coerceIn(0f, 1f)
        val density = LocalDensity.current
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }

        val topBarProgress = ((expansionFraction - 0.50f) / 0.45f).coerceIn(0f, 1f)
        val topBarAlpha = topBarProgress
        val topBarOffsetY = (1f - topBarProgress) * with(density) { 16.dp.toPx() }

        val headerProgress = ((expansionFraction - 0.58f) / 0.38f).coerceIn(0f, 1f)
        val headerAlpha = headerProgress
        val headerOffsetY = (1f - headerProgress) * with(density) { 26.dp.toPx() }

        val sliderProgress = ((expansionFraction - 0.63f) / 0.34f).coerceIn(0f, 1f)
        val sliderAlpha = sliderProgress
        val sliderOffsetY = (1f - sliderProgress) * with(density) { 32.dp.toPx() }

        val playControlsProgress = ((expansionFraction - 0.67f) / 0.30f).coerceIn(0f, 1f)
        val playControlsAlpha = playControlsProgress
        val playControlsOffsetY = (1f - playControlsProgress) * with(density) { 36.dp.toPx() }

        val optionsProgress = ((expansionFraction - 0.70f) / 0.28f).coerceIn(0f, 1f)
        val optionsAlpha = optionsProgress
        val optionsOffsetY = (1f - optionsProgress) * with(density) { 40.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .graphicsLayer { alpha = bgAlpha }
        )

        if (!isCinematic && hasBlurBackground) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
            ) {
                Crossfade(
                    targetState = song.toArtwork(),
                    animationSpec = tween(durationMillis = 350, easing = LinearOutSlowInEasing),
                    label = "FullPlayerBlurCrossfade"
                ) { targetSong ->
                    val blurRequest = remember(targetSong.id, targetSong.coverUrl) {
                        ImageRequest.Builder(context)
                            .data(targetSong.coverUrl ?: targetSong.uri)
                            .size(200, 200)
                            .fallback(R.drawable.ic_artwork_fallback)
                            .error(R.drawable.ic_artwork_fallback)
                            .build()
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = blurRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(40.dp)
                                .alpha(if (isDarkTheme) 0.2f else 0.35f),
                            contentScale = ContentScale.Crop
                        )
                        if (!isDarkTheme) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.28f))
                            )
                        }
                    }
                }
            }
        }

        if (!isCinematic && isGradientEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
            ) {
                PlayerGradientBackground(
                    colors = coverPalette,
                    hasBlurBackground = hasBlurBackground,
                    isDarkTheme = isDarkTheme,
                    alpha = 1f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isCinematic) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
            ) {
                val cinematicTransform: @Composable (Modifier) -> Modifier = { mod ->
                    mod.clipToBounds().graphicsLayer {
                        val dim = size.width.coerceAtMost(size.height)
                        translationX = orbitX * dim
                        translationY = orbitY * dim
                        scaleX = scale
                        scaleY = scale
                    }
                }

                Crossfade(
                    targetState = song.toArtwork(),
                    animationSpec = tween(400, easing = FastOutSlowInEasing),
                    label = "CinematicArtCrossfade"
                ) { targetSong ->
                    val request = remember(targetSong.id, targetSong.coverUrl) {
                        ImageRequest.Builder(context)
                            .data(targetSong.coverUrl ?: targetSong.uri)
                            .crossfade(true)
                            .fallback(R.drawable.ic_artwork_fallback)
                            .error(R.drawable.ic_artwork_fallback)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        modifier = cinematicTransform(Modifier.fillMaxSize()),
                        contentScale = ContentScale.Crop
                    )
                }

                if (hasBlurBackground) {
                    val blurGradientBrush = if (isLandscape) {
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.35f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.3f),
                            0.55f to Color.Black.copy(alpha = 0.6f),
                            0.70f to Color.Black.copy(alpha = 0.85f),
                            1.00f to Color.Black.copy(alpha = 0.95f)
                        )
                    } else {
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.35f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.3f),
                            0.55f to Color.Black.copy(alpha = 0.6f),
                            0.70f to Color.Black.copy(alpha = 0.85f),
                            1.00f to Color.Black.copy(alpha = 0.95f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(brush = blurGradientBrush, blendMode = BlendMode.DstIn)
                            }
                    ) {
                        Crossfade(
                            targetState = song.toArtwork(),
                            animationSpec = tween(400, easing = LinearOutSlowInEasing),
                            label = "CinematicBlurCrossfade"
                        ) { targetSong ->
                            val request = remember(targetSong.id, targetSong.coverUrl) {
                                ImageRequest.Builder(context)
                                    .data(targetSong.coverUrl ?: targetSong.uri)
                                    .crossfade(true)
                                    .fallback(R.drawable.ic_artwork_fallback)
                                    .error(R.drawable.ic_artwork_fallback)
                                    .build()
                            }
                            AsyncImage(
                                model = request,
                                contentDescription = null,
                                modifier = cinematicTransform(
                                    Modifier
                                        .fillMaxSize()
                                        .blur(80.dp)
                                ),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                } else {
                    val surf = MaterialTheme.colorScheme.surface
                    val mAlpha = if (isDarkTheme) 0.6f else 0.3f
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (isLandscape) {
                                    Brush.horizontalGradient(
                                        0.00f to Color.Transparent,
                                        0.30f to Color.Transparent,
                                        0.45f to surf.copy(alpha = mAlpha * 0.3f),
                                        0.50f to surf.copy(alpha = mAlpha * 0.8f),
                                        0.55f to surf,
                                        1.00f to surf
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        0.00f to Color.Transparent,
                                        0.10f to Color.Transparent,
                                        0.25f to surf.copy(alpha = mAlpha * 0.2f),
                                        0.35f to surf.copy(alpha = mAlpha * 0.5f),
                                        0.42f to surf.copy(alpha = mAlpha * 0.85f),
                                        0.48f to surf.copy(alpha = mAlpha + (1f - mAlpha) * 0.4f),
                                        0.52f to surf.copy(alpha = mAlpha + (1f - mAlpha) * 0.75f),
                                        0.56f to surf.copy(alpha = mAlpha + (1f - mAlpha) * 0.9f),
                                        0.60f to surf,
                                        1.00f to surf
                                    )
                                }
                            )
                    )
                }
            }
        }

        val dynamicPrimaryColor = if (useCustomControlsColor && controlsColorPalette != 0) {
            when (controlsColorPalette) {
                1 -> if (isDarkTheme) Color(0xFFFFB4AA) else Color(0xFFB04B38)
                2 -> if (isDarkTheme) Color(0xFF9FD3B1) else Color(0xFF386B52)
                3 -> if (isDarkTheme) Color(0xFF99CCEA) else Color(0xFF2E6580)
                4 -> if (isDarkTheme) Color(0xFFE8B5D9) else Color(0xFF854B75)
                5 -> if (isDarkTheme) Color(0xFFFCBC43) else Color(0xFF825500)
                6 -> if (isDarkTheme) Color(0xFFE6E6E6) else Color(0xFF141316)
                else -> MaterialTheme.colorScheme.primary
            }
        } else {
            MaterialTheme.colorScheme.primary
        }

        val activePrimary = getControlsPrimaryColor(useCustomControlsColor, controlsColorPalette)
        val activeAccent = if (useBlurControls || hasBlurBackground) {
            Color.White
        } else if (useCustomControlsColor) {
            activePrimary
        } else {
            MaterialTheme.colorScheme.primary
        }

        val favoriteGlowColor = remember(dynamicPrimaryColor, isDarkTheme, controlsColorPalette) {
            if (useCustomControlsColor && controlsColorPalette == 6) {
                if (isDarkTheme) Color(0xFFE6E6E6) else Color(0xFF555555)
            } else {
                val hsl = FloatArray(3)
                ColorUtils.colorToHSL(dynamicPrimaryColor.toArgb(), hsl)
                if (isDarkTheme) {
                    hsl[1] = hsl[1].coerceAtLeast(0.85f)
                    hsl[2] = 0.55f
                } else {
                    hsl[1] = hsl[1].coerceAtLeast(0.75f)
                    hsl[2] = 0.62f
                }
                Color(ColorUtils.HSLToColor(hsl))
            }
        }

        val playingFromHeaderColor = if (hasBlurBackground) {
            Color.White.copy(alpha = 0.70f)
        } else {
            dynamicPrimaryColor.copy(alpha = 0.75f)
        }

        val playingFromTextColor = if (hasBlurBackground) {
            Color.White
        } else {
            dynamicPrimaryColor
        }

        val topBarBtnBg = if (useBlurControls || hasBlurBackground) {
            blurContainerColor
        } else if (useCustomControlsColor) {
            dynamicPrimaryColor.copy(alpha = 0.16f)
        } else if (isAmoled) {
            Color(0xFF222222)
        } else if (isDarkTheme) {
            Color.Black.copy(alpha = 0.40f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        }

        val topBarBtnTint = if (useBlurControls || hasBlurBackground) {
            Color.White
        } else if (useCustomControlsColor) {
            dynamicPrimaryColor
        } else {
            MaterialTheme.colorScheme.primary
        }

        val eqIconTint = if (playbackManager.isEqEnabled) {
            topBarBtnTint
        } else {
            if (useBlurControls || hasBlurBackground) {
                Color.White.copy(alpha = 0.5f)
            } else if (useCustomControlsColor) {
                dynamicPrimaryColor.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            }
        }

        // Barra superior fija (se mantiene anclada sin importar el orden de los bloques modulares)
        val topBarContent: @Composable () -> Unit = {
            var playingFromStep by remember(song.id, playingFromContext) { mutableIntStateOf(0) }

            LaunchedEffect(song.id, playingFromContext) {
                while (isActive) {
                    playingFromStep = 0
                    delay(2600)
                    playingFromStep = 1
                    delay(5500)
                }
            }

            val topBtnSize = if (isFloatingWindow) 36.dp else 46.dp
            val topIconSize = if (isFloatingWindow) 20.dp else 24.dp
            val playlistShape = RoundedCornerShape(if (isFloatingWindow) 10.dp else 14.dp)
            val eqShape = RoundedCornerShape(
                topStart = if (isFloatingWindow) 18.dp else 23.dp,
                bottomStart = if (isFloatingWindow) 18.dp else 23.dp,
                topEnd = if (isFloatingWindow) 4.dp else 5.dp,
                bottomEnd = if (isFloatingWindow) 4.dp else 5.dp
            )
            val ambientShape = RoundedCornerShape(if (isFloatingWindow) 4.dp else 5.dp)
            val optShape = RoundedCornerShape(
                topStart = if (isFloatingWindow) 4.dp else 5.dp,
                bottomStart = if (isFloatingWindow) 4.dp else 5.dp,
                topEnd = if (isFloatingWindow) 18.dp else 23.dp,
                bottomEnd = if (isFloatingWindow) 18.dp else 23.dp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isFloatingWindow) 4.dp else if (isLandscape) 8.dp else 10.dp)
                    .graphicsLayer {
                        alpha = topBarAlpha
                        translationY = -topBarOffsetY
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showAddToPlaylistInPlayer = true },
                    shape = playlistShape,
                    color = topBarBtnBg,
                    modifier = Modifier
                        .size(topBtnSize)
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = stringResource(R.string.add_to_playlist),
                            tint = topBarBtnTint,
                            modifier = Modifier.size(topIconSize)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (isFloatingWindow) 6.dp else 10.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = if (isFloatingWindow) 4.dp else 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    AnimatedContent(
                        targetState = playingFromStep,
                        transitionSpec = {
                            if (targetState == 1) {
                                (slideInVertically { height -> height / 2 } + fadeIn(tween(260)))
                                    .togetherWith(slideOutVertically { height -> -height / 2 } + fadeOut(tween(220)))
                            } else {
                                (slideInVertically { height -> -height / 2 } + fadeIn(tween(260)))
                                    .togetherWith(slideOutVertically { height -> height / 2 } + fadeOut(tween(220)))
                            }
                        },
                        label = "PlayingFromFlipTransition"
                    ) { step ->
                        if (step == 0) {
                            Text(
                                text = stringResource(R.string.playing_from_header),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = if (isFloatingWindow) 13.sp else 16.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = playingFromHeaderColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = playingFromContext,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = if (isFloatingWindow) 14.sp else 17.sp),
                                fontWeight = FontWeight.Bold,
                                color = playingFromTextColor,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            val eqIntent = Intent(context, EqualizerActivity::class.java)
                            context.startActivity(eqIntent)
                        },
                        shape = eqShape,
                        color = topBarBtnBg,
                        modifier = Modifier
                            .size(topBtnSize)
                            .bounceClick()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = stringResource(R.string.eq_title),
                                tint = eqIconTint,
                                modifier = Modifier.size(topIconSize)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val ambientIntent = Intent(context, AmbientStandbyActivity::class.java)
                            context.startActivity(ambientIntent)
                        },
                        shape = ambientShape,
                        color = topBarBtnBg,
                        modifier = Modifier
                            .size(topBtnSize)
                            .bounceClick()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "Modo Ambient",
                                tint = topBarBtnTint,
                                modifier = Modifier.size(if (isFloatingWindow) 18.dp else 22.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { showOptionsSheet = true },
                        shape = optShape,
                        color = topBarBtnBg,
                        modifier = Modifier
                            .size(topBtnSize)
                            .bounceClick()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = playbackManager.currentOutputIcon,
                                contentDescription = playbackManager.currentOutputName,
                                tint = topBarBtnTint,
                                modifier = Modifier.size(topIconSize)
                            )
                        }
                    }
                }
            }
        }

        // Bloque 1: Carátula (ARTWORK)
        var fullCoverBounds by remember { mutableStateOf<Rect?>(null) }

        val topInsetPx = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(density)
        val fallbackFullBounds = remember(screenWidthPx, screenHeightPx, isLandscape, topInsetPx) {
            if (isLandscape) {
                val fullDim = minOf(screenWidthPx / 2f, screenHeightPx - with(density) { 32.dp.toPx() })
                val fullLeft = with(density) { 48.dp.toPx() }
                val fullTop = (screenHeightPx - fullDim) / 2f
                Rect(fullLeft, fullTop, fullLeft + fullDim, fullTop + fullDim)
            } else {
                val fullW = screenWidthPx - with(density) { 48.dp.toPx() }
                val fullLeft = with(density) { 24.dp.toPx() }
                val fullTop = topInsetPx + with(density) { 70.dp.toPx() }
                Rect(fullLeft, fullTop, fullLeft + fullW, fullTop + fullW)
            }
        }

        val fallbackMiniBounds = remember(screenWidthPx, screenHeightPx, settingsManager.isMiniPlayerMinimized) {
            val miniW = with(density) { 70.dp.toPx() }
            val miniRight = screenWidthPx - with(density) { 14.dp.toPx() }
            val miniBottomOffset = if (settingsManager.isMiniPlayerMinimized) 86.dp else 142.dp
            val miniBottom = screenHeightPx - with(density) { miniBottomOffset.toPx() }
            Rect(miniRight - miniW, miniBottom - miniW, miniRight, miniBottom)
        }

        val activeMiniBounds = miniCoverBounds ?: fallbackMiniBounds
        val activeFullBounds = fullCoverBounds ?: fallbackFullBounds

        val isExpandingOrCollapsing = expansionFraction < 1f
        val currentCoverScale: Float
        val currentCoverTransX: Float
        val currentCoverTransY: Float

        if (isExpandingOrCollapsing && activeFullBounds.width > 0 && activeMiniBounds.width > 0) {
            val startScale = activeMiniBounds.width / activeFullBounds.width
            currentCoverScale = lerp(startScale, 1f, expansionFraction)

            val startCenterX = activeMiniBounds.center.x
            val startCenterY = activeMiniBounds.center.y
            val targetCenterX = activeFullBounds.center.x
            val targetCenterY = activeFullBounds.center.y

            val currentCenterX = lerp(startCenterX, targetCenterX, expansionFraction)
            val currentCenterY = lerp(startCenterY, targetCenterY, expansionFraction)

            currentCoverTransX = currentCenterX - targetCenterX
            currentCoverTransY = currentCenterY - targetCenterY
        } else {
            currentCoverScale = 1f
            currentCoverTransX = 0f
            currentCoverTransY = 0f
        }

        val coverContent: @Composable (Modifier) -> Unit = { mod ->
            if (isCinematic) {
                if (isExpandingOrCollapsing) {
                    Box(
                        modifier = mod
                            .zIndex(10f)
                            .onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                if (bounds.width > 0 && bounds.height > 0) {
                                    if (fullCoverBounds == null || expansionFraction >= 0.99f) {
                                        fullCoverBounds = bounds
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = currentCoverScale
                                    scaleY = currentCoverScale
                                    translationX = currentCoverTransX
                                    translationY = currentCoverTransY
                                    alpha = (1f - expansionFraction * 1.5f).coerceIn(0f, 1f)
                                    shape = CircleShape
                                    clip = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                tonalElevation = 4.dp
                            ) {
                                SongCoverImage(
                                    coverUrl = song.coverUrl ?: song.uri,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = CircleShape,
                                    iconScale = 0.68f
                                )
                            }
                        }
                    }
                } else {
                    if (isLyricsOnCoverEnabled && showCoverLyrics) {
                        CoverLyricsView(
                            song = song,
                            playbackManager = playbackManager,
                            isDarkTheme = true,
                            hasBlurBackground = true,
                            isGradientEnabled = isGradientEnabled,
                            isAmoled = isAmoled,
                            onOpenFullLyrics = onShowLyrics,
                            modifier = mod
                        )
                    } else {
                        Box(modifier = mod)
                    }
                }
            } else {
                val baseRadiusPx = when (physicalCoverStyle) {
                    SettingsManager.PHYSICAL_COVER_VINYL -> activeFullBounds.width / 2f
                    SettingsManager.PHYSICAL_COVER_JEWEL_CASE -> with(density) { 10.dp.toPx() }
                    SettingsManager.PHYSICAL_COVER_CASSETTE -> with(density) { 16.dp.toPx() }
                    else -> when (coverShape) {
                        1 -> 0f
                        2 -> activeFullBounds.width / 2f
                        else -> with(density) { (if (isFloatingWindow) 18.dp else 28.dp).toPx() }
                    }
                }
                val currentRadiusPx = if (isExpandingOrCollapsing) {
                    lerp(activeFullBounds.width / 2f, baseRadiusPx, expansionFraction)
                } else {
                    baseRadiusPx
                }
                val activeShape = remember(currentRadiusPx) {
                    RoundedCornerShape(with(density) { currentRadiusPx.toDp() })
                }
                val isCoverLyricsActive = isLyricsOnCoverEnabled && showCoverLyrics
                val glowProgress = favoriteGlowAnim.value

                Box(
                    modifier = mod
                        .zIndex(if (isExpandingOrCollapsing) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            val bounds = coords.boundsInRoot()
                            if (bounds.width > 0 && bounds.height > 0) {
                                if (fullCoverBounds == null || expansionFraction >= 0.99f) {
                                    fullCoverBounds = bounds
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = currentCoverScale
                                scaleY = currentCoverScale
                                translationX = currentCoverTransX
                                translationY = currentCoverTransY
                                shape = if (isCoverLyricsActive) RoundedCornerShape(0.dp) else activeShape
                                clip = isExpandingOrCollapsing && !isCoverLyricsActive
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = if (isCoverLyricsActive) 1f else coverBounceScale.value
                                    scaleY = if (isCoverLyricsActive) 1f else coverBounceScale.value
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (glowProgress > 0.001f && !isCoverLyricsActive) {
                                Canvas(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    val maxSpreadPx = (if (isFloatingWindow) 12.dp else 18.dp).toPx()
                                    val spreadPx = maxSpreadPx * glowProgress
                                    if (spreadPx <= 0.5f) return@Canvas

                                    val glowOrigin = if (physicalCoverStyle == SettingsManager.PHYSICAL_COVER_CASSETTE) {
                                        val cassetteH = size.width / 1.56f
                                        Offset(0f, (size.height - cassetteH) / 2f)
                                    } else {
                                        Offset.Zero
                                    }
                                    val glowSize = if (physicalCoverStyle == SettingsManager.PHYSICAL_COVER_CASSETTE) {
                                        Size(size.width, size.width / 1.56f)
                                    } else {
                                        size
                                    }

                                    val baseRadius = when (physicalCoverStyle) {
                                        SettingsManager.PHYSICAL_COVER_VINYL -> glowSize.minDimension / 2f
                                        SettingsManager.PHYSICAL_COVER_JEWEL_CASE -> 10.dp.toPx()
                                        SettingsManager.PHYSICAL_COVER_CASSETTE -> 16.dp.toPx()
                                        else -> when (coverShape) {
                                            1 -> 0f
                                            2 -> glowSize.minDimension / 2f
                                            else -> (if (isFloatingWindow) 18.dp else 28.dp).toPx()
                                        }
                                    }

                                    val maxAlpha = 0.85f * glowProgress

                                    drawRoundRect(
                                        color = favoriteGlowColor.copy(alpha = maxAlpha),
                                        topLeft = glowOrigin,
                                        size = glowSize,
                                        cornerRadius = CornerRadius(baseRadius, baseRadius)
                                    )

                                    val steps = 24
                                    val stepPx = spreadPx / steps
                                    val strokeWidth = stepPx * 1.75f

                                    for (i in 0 until steps) {
                                        val t = i.toFloat() / steps
                                        val d = t * spreadPx
                                        val falloff = (1.0f - t).toDouble().pow(2.0).toFloat()
                                        val alpha = (maxAlpha * falloff).coerceIn(0f, 1f)

                                        if (alpha > 0.002f) {
                                            val cornerRadius = if (baseRadius > 0f) baseRadius + d else 0f
                                            drawRoundRect(
                                                color = favoriteGlowColor.copy(alpha = alpha),
                                                topLeft = Offset(glowOrigin.x - d, glowOrigin.y - d),
                                                size = Size(glowSize.width + 2 * d, glowSize.height + 2 * d),
                                                cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                                                style = Stroke(width = strokeWidth)
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = isCoverLyricsActive,
                                transitionSpec = {
                                    fadeIn(tween(250, easing = LinearOutSlowInEasing)) togetherWith
                                        fadeOut(tween(200, easing = FastOutLinearInEasing))
                                },
                                label = "CoverOrLyricsCrossfade"
                            ) { lyricsShowing ->
                                if (lyricsShowing) {
                                    CoverLyricsView(
                                        song = song,
                                        playbackManager = playbackManager,
                                        isDarkTheme = isDarkTheme,
                                        hasBlurBackground = hasBlurBackground,
                                        isGradientEnabled = isGradientEnabled,
                                        isAmoled = isAmoled,
                                        onOpenFullLyrics = onShowLyrics,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    when (physicalCoverStyle) {
                                        SettingsManager.PHYSICAL_COVER_VINYL -> {
                                            InteractiveVinylCover(
                                                isPlaying = isPlaying,
                                                progress = progress,
                                                durationMs = song.duration,
                                                onScrubProgress = onProgressChange,
                                                spinEnabled = coverSpin,
                                                scrubEnabled = vinylScrubEnabled && expansionFraction >= 0.95f,
                                                showTonearm = !isFloatingWindow,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Crossfade(
                                                    targetState = song.toArtwork(),
                                                    animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                                                    label = "VinylLabelCrossfade"
                                                ) { targetSong ->
                                                    SongCoverImage(
                                                        coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                                        contentDescription = null,
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = CircleShape,
                                                        iconScale = 0.65f
                                                    )
                                                }
                                            }
                                        }

                                        SettingsManager.PHYSICAL_COVER_JEWEL_CASE -> {
                                            JewelCaseCover(
                                                gyroEnabled = jewelCaseGyroEnabled && expansionFraction >= 0.95f,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Crossfade(
                                                    targetState = song.toArtwork(),
                                                    animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                                                    label = "JewelCaseCrossfade"
                                                ) { targetSong ->
                                                    SongCoverImage(
                                                        coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                                        contentDescription = null,
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = RoundedCornerShape(0.dp),
                                                        iconScale = 0.68f
                                                    )
                                                }
                                            }
                                        }

                                        SettingsManager.PHYSICAL_COVER_CASSETTE -> {
                                            RetroCassetteCover(
                                                title = song.title,
                                                artist = song.artist,
                                                progress = progress,
                                                durationMs = song.duration,
                                                labelFontFamily = cassetteLabelFont,
                                                accentColor = dynamicPrimaryColor,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Crossfade(
                                                    targetState = song.toArtwork(),
                                                    animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                                                    label = "CassetteArtCrossfade"
                                                ) { targetSong ->
                                                    SongCoverImage(
                                                        coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                                        contentDescription = null,
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = RoundedCornerShape(4.dp),
                                                        iconScale = 0.65f
                                                    )
                                                }
                                            }
                                        }

                                        else -> {
                                            Crossfade(
                                                targetState = song.toArtwork(),
                                                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
                                                label = "FullPlayerCoverCrossfade"
                                            ) { targetSong ->
                                                if (coverShape == 2 && coverVinylEffect) {
                                                    VinylRecordAsyncCover(
                                                        model = targetSong.coverUrl ?: targetSong.uri,
                                                        rotation = if (coverSpin && isPlaying) spinRotation else 0f,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Surface(
                                                        shape = activeShape,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .rotate(if (coverShape == 2 && coverSpin && isPlaying) spinRotation else 0f),
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        tonalElevation = if (isExpandingOrCollapsing) 4.dp else 8.dp,
                                                        shadowElevation = if (isExpandingOrCollapsing) 0.dp else 6.dp
                                                    ) {
                                                        SongCoverImage(
                                                            coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                                            contentDescription = null,
                                                            modifier = Modifier.fillMaxSize(),
                                                            shape = activeShape,
                                                            iconScale = 0.68f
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
            }
        }

        val artworkBlock: @Composable (Modifier) -> Unit = { slotModifier ->
            val isCoverLyricsActive = isLyricsOnCoverEnabled && showCoverLyrics
            BoxWithConstraints(
                modifier = slotModifier,
                contentAlignment = Alignment.Center
            ) {
                val maxCoverDim = minOf(maxWidth, maxHeight)
                val coverModifier = Modifier
                    .size(maxCoverDim)
                    .scale(if (isCoverLyricsActive) 1f else coverScale)
                    .songSwipeGestures(
                        enabled = isGesturesEnabled && expansionFraction >= 0.95f && !isCoverLyricsActive && !isInteractiveVinylScrubbing,
                        onNext = handleNext,
                        onPrevious = handlePrevious
                    )
                coverContent(coverModifier)
            }
        }

        // Bloque 2: Título y artista (TRACK_INFO)
        val isQuickActionsVisible = layoutConfig.visibleBlocks.any { it.type == PlayerBlockType.QUICK_ACTIONS }
        val showLyricsShortcutInHeader = !isQuickActionsVisible || QuickActionSlot.LYRICS !in layoutConfig.quickActionSlots
        val showFavoriteShortcutInHeader = !isQuickActionsVisible || QuickActionSlot.FAVORITE !in layoutConfig.quickActionSlots

        val trackInfoBlock: @Composable () -> Unit = {
            val btnSize = if (isFloatingWindow) 38.dp else 48.dp
            val btnIconSize = if (isFloatingWindow) 20.dp else 24.dp
            val headerVertPadding = if (isFloatingWindow) 2.dp else 4.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = headerVertPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                key(song.id) {
                    UnifiedMarqueeHeader(
                        song = song,
                        useBlurControls = useBlurControls,
                        blurContainerColor = blurContainerColor,
                        isAmoled = isAmoled,
                        isDarkTheme = isDarkTheme,
                        settingsManager = settingsManager,
                        runtimeSampleRate = runtimeSampleRate,
                        runtimeBitDepth = runtimeBitDepth,
                        runtimeBitrate = runtimeBitrate,
                        onArtistClick = {
                            if (onAlbumClick != null) {
                                showArtistOrAlbumSheet = true
                            } else {
                                onArtistClick?.invoke(it)
                            }
                        },
                        onAudioBadgesClick = { showAudioDetailsSheet = true },
                        isCompact = isFloatingWindow,
                        modifier = Modifier
                            .weight(1f)
                            .padding(
                                end = if (showLyricsShortcutInHeader || showFavoriteShortcutInHeader) {
                                    if (isFloatingWindow) 6.dp else 12.dp
                                } else 0.dp
                            ),
                        customActiveColor = if (useCustomControlsColor) activePrimary else null,
                        isGradientEnabled = isGradientEnabled,
                        showInlineAudioBadges = false
                    )
                }

                if (showLyricsShortcutInHeader || showFavoriteShortcutInHeader) {
                    val pillBg = if (useBlurControls) blurContainerColor
                    else if (isAmoled) Color(0xFF222222)
                    else if (isDarkTheme) Color.Black.copy(alpha = 0.40f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)

                    val hasLyrics = playbackManager.currentLyrics != null
                    val isCoverLyricsActive = isLyricsOnCoverEnabled && showCoverLyrics
                    val lyricsIconColor = if (isCoverLyricsActive) {
                        if (useBlurControls) activePrimary else MaterialTheme.colorScheme.primary
                    } else if (hasLyrics) {
                        if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary
                    } else {
                        if (useBlurControls) Color.White.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    }
                    val lyricsBtnBg = if (isCoverLyricsActive) {
                        if (useBlurControls) activePrimary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primaryContainer
                    } else {
                        pillBg
                    }
                    val bothVisible = showLyricsShortcutInHeader && showFavoriteShortcutInHeader
                    val outerRadius = if (isFloatingWindow) 18.dp else 24.dp

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showLyricsShortcutInHeader) {
                            Surface(
                                onClick = triggerLyricsAction,
                                shape = if (bothVisible) {
                                    RoundedCornerShape(
                                        topStart = outerRadius,
                                        bottomStart = outerRadius,
                                        topEnd = 4.dp,
                                        bottomEnd = 4.dp
                                    )
                                } else CircleShape,
                                color = lyricsBtnBg,
                                modifier = Modifier
                                    .size(btnSize)
                                    .bounceClick()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Lyrics,
                                        contentDescription = stringResource(R.string.option_lyrics),
                                        tint = lyricsIconColor,
                                        modifier = Modifier.size(btnIconSize)
                                    )
                                }
                            }
                        }

                        if (showFavoriteShortcutInHeader) {
                            Surface(
                                onClick = triggerFavoriteToggle,
                                shape = if (bothVisible) {
                                    RoundedCornerShape(
                                        topStart = 4.dp,
                                        bottomStart = 4.dp,
                                        topEnd = outerRadius,
                                        bottomEnd = outerRadius
                                    )
                                } else CircleShape,
                                color = pillBg,
                                modifier = Modifier
                                    .size(btnSize)
                                    .bounceClick()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = stringResource(R.string.option_favorite),
                                        tint = if (song.isFavorite) {
                                            if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary
                                        } else {
                                            if (useBlurControls) Color.White.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                        },
                                        modifier = Modifier.size(btnIconSize)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bloque 3: Badges técnicos de códec / bitrate (AUDIO_BADGES)
        val audioBadgesBlock: @Composable () -> Unit = {
            AudioQualityBadges(
                song = song,
                runtimeSampleRate = runtimeSampleRate,
                runtimeBitDepth = runtimeBitDepth,
                runtimeBitrate = runtimeBitrate,
                useBlurControls = useBlurControls,
                isDarkTheme = isDarkTheme,
                onClick = { showAudioDetailsSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.Start,
                enableScroll = true,
                customActiveColor = if (useCustomControlsColor) activePrimary else null,
                isGradientEnabled = isGradientEnabled
            )
        }

        // Bloque 4: Letras en línea (INLINE_LYRICS)
        val inlineLyricsBlock: @Composable () -> Unit = {
            InlineLyricsCompactBlock(
                song = song,
                playbackManager = playbackManager,
                isDarkTheme = isDarkTheme,
                hasBlurBackground = hasBlurBackground,
                useBlurControls = useBlurControls,
                blurContainerColor = blurContainerColor,
                isGradientEnabled = isGradientEnabled,
                isAmoled = isAmoled,
                onOpenFullLyrics = onShowLyrics,
                isCompact = isFloatingWindow
            )
        }

        // Bloque 5: Barra de progreso (PROGRESS_BAR)
        val progressBarBlock: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (settingsManager.progressBarStyle == 1) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary,
                            trackColor = if (useBlurControls) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant,
                            drawStopIndicator = {}
                        )
                    } else {
                        val targetAmplitude = if (isPlaying) 1f else 0f
                        val amplitudeLambda: (Float) -> Float = remember(targetAmplitude) { { _: Float -> targetAmplitude } }

                        LinearWavyProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary,
                            trackColor = if (useBlurControls) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant,
                            amplitude = amplitudeLambda
                        )
                    }

                    val thumbTransition = rememberInfiniteTransition(label = "thumbRotation")
                    val rotation by thumbTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(2000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "thumbRotation"
                    )

                    val progressSliderState = remember { SliderState(progress.coerceIn(0f, 1f)) }
                    LaunchedEffect(progress) {
                        progressSliderState.value = progress.coerceIn(0f, 1f)
                    }

                    Slider(
                        state = progressSliderState,
                        onValueChange = onProgressChange,
                        modifier = Modifier.fillMaxWidth(),
                        thumb = { _ ->
                            Box(
                                modifier = Modifier
                                    .size(if (isFloatingWindow) 11.dp else 14.dp)
                                    .graphicsLayer {
                                        rotationZ = if (isPlaying) rotation else 0f
                                    }
                                    .background(
                                        color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(if (isFloatingWindow) 4.dp else 5.dp)
                                    )
                            )
                        },
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .padding(top = if (isFloatingWindow) 1.dp else 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (useBlurControls) blurContainerColor else if (isAmoled) Color(0xFF222222) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(percent = 50)
                    ) {
                        Text(
                            text = formatDuration((song.duration * progress).toLong()),
                            style = if (isFloatingWindow) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelSmall,
                            color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = if (isFloatingWindow) 6.dp else 8.dp, vertical = if (isFloatingWindow) 1.dp else 2.dp)
                        )
                    }

                    Surface(
                        color = if (useBlurControls) blurContainerColor else if (isAmoled) Color(0xFF222222) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(percent = 50)
                    ) {
                        Text(
                            text = formatDuration(song.duration),
                            style = if (isFloatingWindow) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp) else MaterialTheme.typography.labelSmall,
                            color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = if (isFloatingWindow) 6.dp else 8.dp, vertical = if (isFloatingWindow) 1.dp else 2.dp)
                        )
                    }
                }
            }
        }

        // Bloque 6: Controles principales (PRIMARY_CONTROLS)
        val primaryControlsBlock: @Composable () -> Unit = {
            val activeContainerColor = if (useBlurControls) {
                blurContainerColor
            } else if (useCustomControlsColor) {
                activePrimary.copy(alpha = 0.2f)
            } else if (isAmoled) {
                Color(0xFF222222)
            } else {
                if (isDarkTheme) Color.Black.copy(alpha = 0.40f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            }
            val activeIconTint = if (useBlurControls) {
                Color.White
            } else if (useCustomControlsColor) {
                activePrimary
            } else {
                MaterialTheme.colorScheme.primary
            }

            val playBgColor = if (useBlurControls) {
                blurPlayContainerColor
            } else if (useCustomControlsColor) {
                activePrimary
            } else {
                MaterialTheme.colorScheme.primary
            }

            val playIconTint = if (useBlurControls) {
                Color.White
            } else if (useCustomControlsColor) {
                if (activePrimary.luminance() > 0.45f) Color(0xFF141316) else Color.White
            } else {
                MaterialTheme.colorScheme.onPrimary
            }

            var showPlayStateLabel by remember { mutableStateOf(false) }
            var isFirstPlayComposition by remember { mutableStateOf(true) }
            var labelTrigger by remember { mutableIntStateOf(0) }

            LaunchedEffect(isPlaying, labelTrigger) {
                if (isFirstPlayComposition) {
                    isFirstPlayComposition = false
                    return@LaunchedEffect
                }
                showPlayStateLabel = true
                delay(1300L)
                showPlayStateLabel = false
            }

            val targetPlayWidth = if (showPlayStateLabel) {
                if (isFloatingWindow) 110.dp else 156.dp
            } else {
                if (isFloatingWindow) 70.dp else 96.dp
            }

            val playButtonWidth by animateDpAsState(
                targetValue = targetPlayWidth,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "PlayWidthAnim"
            )

            val playRowHeight = if (isFloatingWindow) 52.dp else 68.dp
            val skipButtonSize = if (isFloatingWindow) 52.dp else 68.dp
            val skipIconSize = if (isFloatingWindow) 24.dp else 34.dp
            val playIconSize = if (isFloatingWindow) 28.dp else 38.dp
            val skipCornerRadius = if (isFloatingWindow) 18.dp else 26.dp
            val playCornerRadius = if (isFloatingWindow) 22.dp else 30.dp
            val skipGap = if (isFloatingWindow) 8.dp else 14.dp

            val playShape = RoundedCornerShape(playCornerRadius)
            val skipShape = RoundedCornerShape(skipCornerRadius)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(playRowHeight),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = handlePrevious,
                    shape = skipShape,
                    color = activeContainerColor,
                    modifier = Modifier
                        .size(skipButtonSize)
                        .offset {
                            val halfPlay = playButtonWidth.toPx() / 2f
                            val gap = skipGap.toPx()
                            val halfSkip = skipButtonSize.toPx() / 2f
                            IntOffset(x = -(halfPlay + gap + halfSkip).roundToInt(), y = 0)
                        }
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ReusableSkipIcon(
                            isNext = false,
                            controlsIconStyle = controlsIconStyle,
                            isControlsFilled = isControlsFilled,
                            tint = activeIconTint,
                            modifier = Modifier.size(skipIconSize)
                        )
                    }
                }

                @OptIn(ExperimentalAnimationGraphicsApi::class)
                Surface(
                    onClick = {
                        labelTrigger++
                        onTogglePlay()
                    },
                    shape = playShape,
                    color = playBgColor,
                    modifier = Modifier
                        .height(playRowHeight)
                        .width(playButtonWidth)
                        .bounceClick()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = if (isFloatingWindow) 4.dp else 8.dp)
                        ) {
                            val avd = AnimatedImageVector.animatedVectorResource(R.drawable.avd_play_pause_morph)
                            Icon(
                                painter = rememberAnimatedVectorPainter(avd, atEnd = isPlaying),
                                contentDescription = stringResource(R.string.cd_play_pause),
                                modifier = Modifier.size(playIconSize),
                                tint = playIconTint
                            )

                            AnimatedVisibility(
                                visible = showPlayStateLabel,
                                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                    expandHorizontally(
                                        expandFrom = Alignment.CenterHorizontally,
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
                                        shrinkTowards = Alignment.CenterHorizontally,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = if (isFloatingWindow) 4.dp else 6.dp, end = if (isFloatingWindow) 2.dp else 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(if (isPlaying) R.string.play_state_play else R.string.play_state_pause),
                                        style = if (isFloatingWindow) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = playIconTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    onClick = handleNext,
                    shape = skipShape,
                    color = activeContainerColor,
                    modifier = Modifier
                        .size(skipButtonSize)
                        .offset {
                            val halfPlay = playButtonWidth.toPx() / 2f
                            val gap = skipGap.toPx()
                            val halfSkip = skipButtonSize.toPx() / 2f
                            IntOffset(x = (halfPlay + gap + halfSkip).roundToInt(), y = 0)
                        }
                        .bounceClick()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ReusableSkipIcon(
                            isNext = true,
                            controlsIconStyle = controlsIconStyle,
                            isControlsFilled = isControlsFilled,
                            tint = activeIconTint,
                            modifier = Modifier.size(skipIconSize)
                        )
                    }
                }
            }
        }

        // Estado y callbacks para Bloque 7: Accesos rápidos (4 slots)
        val quickActionState = QuickActionState(
            isFavorite = song.isFavorite,
            isLyricsVisible = isLyricsOnCoverEnabled && showCoverLyrics,
            isSleepTimerActive = isSleepTimerActive,
            playbackSpeed = currentPlaybackSpeed,
            isShuffleEnabled = playbackManager.isShuffle,
            repeatMode = playbackManager.repeatMode,
            isEqualizerEnabled = playbackManager.isEqEnabled,
            isQueueOpen = showQueueSheet
        )

        val quickActionCallbacks = QuickActionCallbacks(
            onFavoriteClick = triggerFavoriteToggle,
            onQueueClick = { showQueueSheet = true },
            onEqualizerClick = {
                val eqIntent = Intent(context, EqualizerActivity::class.java)
                context.startActivity(eqIntent)
            },
            onLyricsClick = triggerLyricsAction,
            onSleepTimerClick = {
                if (onSleepTimerClick != null) {
                    onSleepTimerClick()
                } else {
                    showOptionsSheet = true
                }
            },
            onPlaybackSpeedClick = {
                if (onPlaybackSpeedClick != null) {
                    onPlaybackSpeedClick()
                } else {
                    showOptionsSheet = true
                }
            },
            onOpenFolderClick = {
                if (onOpenFolderClick != null && song.folderName.isNotBlank()) {
                    onOpenFolderClick(song.folderName)
                } else {
                    showAudioDetailsSheet = true
                }
            },
            onAddToPlaylistClick = { showAddToPlaylistInPlayer = true },
            onShuffleClick = { playbackManager.toggleShuffle() },
            onRepeatClick = { playbackManager.toggleRepeatMode() },
            onRepeatLongClick = { showCustomRepeatDialog = true },
            onShareClick = { showShareCardSheet = true },
            onAudioOutputClick = {
                if (onAudioOutputClick != null) {
                    onAudioOutputClick()
                } else {
                    showOptionsSheet = true
                }
            }
        )

        val blockTransitionFor: (PlayerBlockType) -> Modifier = { blockType ->
            when (blockType) {
                PlayerBlockType.ARTWORK -> Modifier
                PlayerBlockType.TRACK_INFO,
                PlayerBlockType.AUDIO_BADGES -> Modifier.graphicsLayer {
                    alpha = headerAlpha
                    translationY = headerOffsetY
                }
                PlayerBlockType.INLINE_LYRICS,
                PlayerBlockType.PROGRESS_BAR -> Modifier.graphicsLayer {
                    alpha = sliderAlpha
                    translationY = sliderOffsetY
                }
                PlayerBlockType.PRIMARY_CONTROLS -> Modifier.graphicsLayer {
                    alpha = playControlsAlpha
                    translationY = playControlsOffsetY
                }
                PlayerBlockType.QUICK_ACTIONS -> Modifier.graphicsLayer {
                    alpha = optionsAlpha
                    translationY = optionsOffsetY
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(swipeUpAction, onMinimize, expansionFraction >= 0.95f) {
                    if (expansionFraction < 0.95f) return@pointerInput
                    val threshold = if (isFloatingWindow) 60.dp.toPx() else 110.dp.toPx()
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var gestureConsumed = false
                    detectDragGestures(
                        onDragStart = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureConsumed = false
                        },
                        onDragEnd = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureConsumed = false
                        },
                        onDragCancel = {
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureConsumed = false
                        },
                        onDrag = { _, dragAmount ->
                            if (!gestureConsumed) {
                                totalDragX += dragAmount.x
                                totalDragY += dragAmount.y
                                val absY = abs(totalDragY)
                                val absX = abs(totalDragX)
                                if (absY > threshold && absY > absX * 1.8f) {
                                    if (totalDragY > 0) {
                                        onMinimize()
                                    } else {
                                        when (swipeUpAction) {
                                            1 -> showQueueSheet = true
                                            2 -> {
                                                val eqIntent = Intent(context, EqualizerActivity::class.java)
                                                context.startActivity(eqIntent)
                                            }
                                            3 -> showAddToPlaylistInPlayer = true
                                            4 -> shareCurrentSong()
                                        }
                                    }
                                    gestureConsumed = true
                                }
                            }
                        }
                    )
                }
        ) {
            if (showWaveform) {
                WaveformVisualizer(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .height(if (isFloatingWindow) 48.dp else 80.dp)
                        .fillMaxWidth()
                        .alpha(0.6f * optionsAlpha),
                    magnitudes = effectiveVisualizerData,
                    color = if (useBlurControls) Color.White else MaterialTheme.colorScheme.primary
                )
            }

            if (isLandscape) {
                val isArtworkVisible = layoutConfig.visibleBlocks.any { it.type == PlayerBlockType.ARTWORK }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isFloatingWindow) 8.dp else 16.dp,
                            bottom = if (isFloatingWindow) 8.dp else 16.dp,
                            start = if (isFloatingWindow) 14.dp else 48.dp,
                            end = if (isFloatingWindow) 14.dp else 48.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(end = if (isFloatingWindow) 12.dp else 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        topBarContent()
                        if (isArtworkVisible) {
                            artworkBlock(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }

                    ModularPlayerBody(
                        config = layoutConfig,
                        isEditMode = false,
                        artworkContent = artworkBlock,
                        trackInfoContent = trackInfoBlock,
                        audioBadgesContent = audioBadgesBlock,
                        inlineLyricsContent = inlineLyricsBlock,
                        progressBarContent = progressBarBlock,
                        primaryControlsContent = primaryControlsBlock,
                        quickActionState = quickActionState,
                        quickActionCallbacks = quickActionCallbacks,
                        excludeBlocks = setOf(PlayerBlockType.ARTWORK),
                        useBlurControls = useBlurControls,
                        hasBlurBackground = hasBlurBackground,
                        blurContainerColor = blurContainerColor,
                        isAmoled = isAmoled,
                        isDarkTheme = isDarkTheme,
                        activeAccent = activeAccent,
                        outputIcon = playbackManager.currentOutputIcon,
                        isLandscape = true,
                        isCompact = isFloatingWindow,
                        blockTransitionModifier = blockTransitionFor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else if (isFloatingWindow) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp, bottom = 8.dp, start = 12.dp, end = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    topBarContent()
                    ModularPlayerBody(
                        config = layoutConfig,
                        isEditMode = false,
                        artworkContent = artworkBlock,
                        trackInfoContent = trackInfoBlock,
                        audioBadgesContent = audioBadgesBlock,
                        inlineLyricsContent = inlineLyricsBlock,
                        progressBarContent = progressBarBlock,
                        primaryControlsContent = primaryControlsBlock,
                        quickActionState = quickActionState,
                        quickActionCallbacks = quickActionCallbacks,
                        useBlurControls = useBlurControls,
                        hasBlurBackground = hasBlurBackground,
                        blurContainerColor = blurContainerColor,
                        isAmoled = isAmoled,
                        isDarkTheme = isDarkTheme,
                        activeAccent = activeAccent,
                        outputIcon = playbackManager.currentOutputIcon,
                        isLandscape = false,
                        isCompact = true,
                        blockTransitionModifier = blockTransitionFor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.statusBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top)
                        )
                        .navigationBarsPadding()
                        .padding(top = 8.dp, bottom = 12.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    topBarContent()
                    ModularPlayerBody(
                        config = layoutConfig,
                        isEditMode = false,
                        artworkContent = artworkBlock,
                        trackInfoContent = trackInfoBlock,
                        audioBadgesContent = audioBadgesBlock,
                        inlineLyricsContent = inlineLyricsBlock,
                        progressBarContent = progressBarBlock,
                        primaryControlsContent = primaryControlsBlock,
                        quickActionState = quickActionState,
                        quickActionCallbacks = quickActionCallbacks,
                        useBlurControls = useBlurControls,
                        hasBlurBackground = hasBlurBackground,
                        blurContainerColor = blurContainerColor,
                        isAmoled = isAmoled,
                        isDarkTheme = isDarkTheme,
                        activeAccent = activeAccent,
                        outputIcon = playbackManager.currentOutputIcon,
                        isLandscape = false,
                        isCompact = false,
                        blockTransitionModifier = blockTransitionFor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }

        if (showQueueSheet) {
            QueueBottomSheet(
                playbackManager = playbackManager,
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showOptionsSheet) {
            PlayerOptionsBottomSheet(
                playbackManager = playbackManager,
                showWaveform = showWaveform,
                onToggleWaveform = onToggleWaveform,
                onRefreshSongs = onRefreshSongs,
                onSyncFavorite = onSyncFavorite,
                onDismiss = {
                    showOptionsSheet = false
                    currentPlaybackSpeed = settingsManager.playbackSpeed
                },
                onAddToPlaylistClick = {
                    showOptionsSheet = false
                    showAddToPlaylistInPlayer = true
                },
                onShowVisualizerSettings = {
                    showOptionsSheet = false
                    showVisualizerSettings = true
                },
                onShowLyrics = {
                    showOptionsSheet = false
                    if (isLyricsOnCoverEnabled) {
                        playbackManager.setCoverLyricsShowing(true)
                    } else {
                        onShowLyrics()
                    }
                }
            )
        }

        if (showAddToPlaylistInPlayer) {
            val currentSongState = playbackManager.currentSong
            if (currentSongState != null) {
                val musicViewModel: MusicViewModel = viewModel()
                LaunchedEffect(Unit) {
                    musicViewModel.loadPlaylists()
                }
                AddToPlaylistDialog(
                    song = currentSongState,
                    viewModel = musicViewModel,
                    playbackManager = playbackManager,
                    onDismiss = {
                        showAddToPlaylistInPlayer = false
                        playbackManager.checkPlaylistStatus()
                        onRefreshSongs?.invoke()
                    }
                )
            }
        }

        if (showVisualizerSettings) {
            VisualizerSettingsBottomSheet(
                playbackManager = playbackManager,
                onClose = { showVisualizerSettings = false },
                onRequestPermission = onRequestAudioPermission
            )
        }

        if (showAudioDetailsSheet) {
            AudioDetailsBottomSheet(
                song = song,
                sampleRate = runtimeSampleRate,
                bitDepth = runtimeBitDepth,
                bitrate = runtimeBitrate,
                onDismiss = { showAudioDetailsSheet = false }
            )
        }

        if (showCustomRepeatDialog) {
            CustomRepeatDialog(
                playbackManager = playbackManager,
                currentSong = song,
                onDismiss = { showCustomRepeatDialog = false }
            )
        }

        if (showArtistOrAlbumSheet) {
            GoToArtistOrAlbumBottomSheet(
                song = song,
                onDismiss = { showArtistOrAlbumSheet = false },
                onGoToArtist = { artistName ->
                    showArtistOrAlbumSheet = false
                    onArtistClick?.invoke(artistName)
                },
                onGoToAlbum = { albumName ->
                    showArtistOrAlbumSheet = false
                    onAlbumClick?.invoke(albumName)
                }
            )
        }

        if (showShareCardSheet) {
            ShareCardEditorSheet(
                song = song,
                initialTemplate = ShareCardTemplate.MINIMAL_POSTER,
                runtimeSampleRate = runtimeSampleRate,
                runtimeBitDepth = runtimeBitDepth,
                runtimeBitrate = runtimeBitrate,
                onDismiss = { showShareCardSheet = false }
            )
        }
    }
}

@Composable
fun PlayerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    useBlurControls: Boolean = false,
    containerColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = modifier
            .size(36.dp)
            .bounceClick()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
                tint = if (useBlurControls) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScallopPlayPauseButtonWithProgress(
    isPlaying: Boolean,
    progress: Float,
    onClick: () -> Unit,
    hasBlurBackground: Boolean,
    useCustomControlsColor: Boolean,
    activePrimary: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "WavyProgress"
    )

    val trackColor = if (useCustomControlsColor) {
        activePrimary.copy(alpha = 0.25f)
    } else if (hasBlurBackground) {
        Color.White.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    }

    val progressColor = if (useCustomControlsColor) {
        activePrimary
    } else if (hasBlurBackground) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }

    val iconTint = if (useCustomControlsColor) {
        activePrimary
    } else if (hasBlurBackground) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }

    val scaleRatio = size.value / 48f
    val playIconSize = (24 * scaleRatio).dp
    val pauseBarHeight = (16 * scaleRatio).dp
    val pauseBarWidth = (4 * scaleRatio).dp

    Box(
        modifier = modifier
            .size(size)
            .bounceClick()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = progressColor,
            trackColor = trackColor,
            stroke = WavyProgressIndicatorDefaults.circularIndicatorStroke,
            trackStroke = WavyProgressIndicatorDefaults.circularTrackStroke,
            gapSize = 0.dp,
            amplitude = { if (isPlaying) 1f else 0f },
            waveSpeed = 20.dp
        )

        if (isPlaying) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((4 * scaleRatio).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(pauseBarWidth)
                        .height(pauseBarHeight)
                        .clip(CircleShape)
                        .background(iconTint)
                )
                Box(
                    modifier = Modifier
                        .width(pauseBarWidth)
                        .height(pauseBarHeight)
                        .clip(CircleShape)
                        .background(iconTint)
                )
            }
        } else {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.play_state_play),
                tint = iconTint,
                modifier = Modifier
                    .size(playIconSize)
                    .offset(x = (1.5 * scaleRatio).dp)
            )
        }
    }
}

@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progress: Float = 0f,
    showWaveform: Boolean,
    visualizerData: FloatArray = remember { FloatArray(0) },
    currentOutputIcon: ImageVector,
    coverShape: Int,
    coverScale: Float,
    coverSpin: Boolean,
    coverVinylEffect: Boolean,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    useCustomControlsColor: Boolean,
    controlsColorPalette: Int,
    shape: Shape = CircleShape,
    hasBlurBackground: Boolean = false,
    isDarkTheme: Boolean = false,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
    onScrollToCurrent: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    onCoverPositioned: ((Rect) -> Unit)? = null
) {
    val infiniteSpinTransition = rememberInfiniteTransition(label = "MiniPlayerSpin")
    val spinRotation by infiniteSpinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinAnimation"
    )

    val miniContext = LocalContext.current
    val blurContainerColorMini = if (isDarkTheme) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.4f)
    val activePrimary = getControlsPrimaryColor(useCustomControlsColor, controlsColorPalette)

    val pillMiniColor = if (useCustomControlsColor) {
        activePrimary.copy(alpha = 0.25f)
    } else if (hasBlurBackground) {
        blurContainerColorMini
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val pillMiniIconTint = if (useCustomControlsColor) {
        activePrimary
    } else if (hasBlurBackground) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val pillShape = CircleShape
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(pillShape)
                .songSwipeGestures(
                    enabled = true,
                    onNext = onNext,
                    onPrevious = onPrevious
                )
                .clickable { onExpand() },
            shape = pillShape,
            color = if (hasBlurBackground) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = if (hasBlurBackground) 0.dp else 6.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasBlurBackground) {
                    Crossfade(
                        targetState = song.toArtwork(),
                        animationSpec = tween(durationMillis = 350, easing = LinearOutSlowInEasing),
                        label = "MiniPlayerBlurCrossfade"
                    ) { targetSong ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(30.dp)
                                    .alpha(if (isDarkTheme) 0.2f else 0.35f)
                            ) {
                                val miniBlurRequest = remember(targetSong.id, targetSong.coverUrl) {
                                    ImageRequest.Builder(miniContext)
                                        .data(targetSong.coverUrl ?: targetSong.uri)
                                        .size(150, 150)
                                        .build()
                                }
                                AsyncImage(
                                    model = miniBlurRequest,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (!isDarkTheme) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                            }
                        }
                    }
                }

                if (showWaveform) {
                    MiniPlayerWaveform(
                        context = miniContext,
                        passedMagnitudes = visualizerData,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = song.title,
                            modifier = Modifier.basicMarquee(),
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = currentOutputIcon,
                                contentDescription = null,
                                tint = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = song.artist,
                                modifier = Modifier.basicMarquee(),
                                color = if (hasBlurBackground) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedVisibility(
                            visible = onScrollToCurrent != null,
                            enter = fadeIn(tween(200)) + expandHorizontally(tween(200)) + scaleIn(tween(200), initialScale = 0.8f),
                            exit = fadeOut(tween(150)) + shrinkHorizontally(tween(150)) + scaleOut(tween(150), targetScale = 0.8f)
                        ) {
                            val infiniteTransition = rememberInfiniteTransition(label = "ScrollPulse")
                            val pulseScale by infiniteTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.15f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(800, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "PulseAnim"
                            )
                            Surface(
                                onClick = { onScrollToCurrent?.invoke() },
                                shape = CircleShape,
                                color = pillMiniColor,
                                modifier = Modifier
                                    .size(42.dp)
                                    .bounceClick()
                                    .scale(pulseScale)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = "Scroll to current",
                                        tint = pillMiniIconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        ScallopPlayPauseButtonWithProgress(
                            isPlaying = isPlaying,
                            progress = progress,
                            onClick = onTogglePlay,
                            hasBlurBackground = hasBlurBackground,
                            useCustomControlsColor = useCustomControlsColor,
                            activePrimary = activePrimary,
                            size = 52.dp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(70.dp)
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInRoot()
                    if (bounds.width > 0 && bounds.height > 0) {
                        onCoverPositioned?.invoke(bounds)
                    }
                }
                .bounceClick(),
            contentAlignment = Alignment.Center
        ) {
            val isVinylActive = coverShape == 2 && coverVinylEffect
            val isSpinActive = coverShape == 2 && coverSpin && isPlaying

            Surface(
                onClick = { onMinimize?.invoke() },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(coverScale),
                color = MaterialTheme.colorScheme.secondaryContainer,
                tonalElevation = 4.dp,
                shadowElevation = 2.dp
            ) {
                Crossfade(
                    targetState = song.toArtwork(),
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "MiniCoverRightCrossfade"
                ) { targetSong ->
                    if (isVinylActive) {
                        VinylRecordAsyncCover(
                            model = targetSong.coverUrl ?: targetSong.uri,
                            rotation = if (isSpinActive) spinRotation else 0f,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .rotate(if (isSpinActive) spinRotation else 0f)
                        ) {
                            SongCoverImage(
                                coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                contentDescription = "Minimize player",
                                modifier = Modifier.fillMaxSize(),
                                shape = CircleShape,
                                iconScale = 0.68f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniPlayerMinimized(
    song: Song,
    coverShape: Int,
    coverScale: Float,
    coverSpin: Boolean,
    coverVinylEffect: Boolean,
    hasBlurBackground: Boolean = false,
    isDarkTheme: Boolean = false,
    isPlaying: Boolean = false,
    onRestore: () -> Unit,
    onExpandPlayer: (() -> Unit)? = null,
    onCoverPositioned: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vibrator = remember(context) { context.getSystemService(Vibrator::class.java) }
    val coroutineScope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    var hasVibrated by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(200L)
        offsetY.animateTo(
            targetValue = -24f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
        offsetY.animateTo(
            targetValue = -6f,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
        )
        offsetY.animateTo(
            targetValue = -20f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f)
        )
    }

    val dragModifier = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = {
                hasVibrated = false
            },
            onDragEnd = {
                coroutineScope.launch {
                    val reachedLimit = hasVibrated || offsetY.value <= -50f
                    if (reachedLimit) {
                        if (onExpandPlayer != null) {
                            onExpandPlayer()
                        } else {
                            onRestore()
                        }
                    }
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 350f)
                    )
                    hasVibrated = false
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    offsetY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 350f))
                    hasVibrated = false
                }
            },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                val rawOffset = offsetY.value + dragAmount
                val clampedOffset = if (rawOffset < -55f) {
                    -55f + (rawOffset + 55f) * 0.35f
                } else {
                    rawOffset
                }.coerceIn(-85f, 0f)

                if (clampedOffset <= -50f && !hasVibrated) {
                    hasVibrated = true
                    vibrator?.triggerLightVibration()
                }

                coroutineScope.launch {
                    offsetY.snapTo(clampedOffset)
                }
            }
        )
    }

    val infiniteSpinTransition = rememberInfiniteTransition(label = "MiniSpin")
    val spinRotation by infiniteSpinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinAnim"
    )

    Box(
        modifier = modifier.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            if (bounds.width > 0 && bounds.height > 0) {
                onCoverPositioned?.invoke(bounds)
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onRestore,
            shape = CircleShape,
            color = if (hasBlurBackground) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = if (hasBlurBackground) 0.dp else 8.dp,
            modifier = Modifier
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .then(dragModifier)
                .size(70.dp)
                .scale(coverScale)
                .shadow(6.dp, CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (hasBlurBackground) {
                    Crossfade(
                        targetState = song.toArtwork(),
                        animationSpec = tween(durationMillis = 350, easing = LinearOutSlowInEasing),
                        label = "MiniCoverBlurCrossfade"
                    ) { targetSong ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(25.dp)
                                    .alpha(if (isDarkTheme) 0.2f else 0.35f)
                            ) {
                                val miniCtx = LocalContext.current
                                val blurRequest = remember(targetSong.id, miniCtx) {
                                    ImageRequest.Builder(miniCtx)
                                        .data(targetSong.coverUrl ?: targetSong.uri)
                                        .size(150, 150)
                                        .build()
                                }
                                AsyncImage(
                                    model = blurRequest,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (!isDarkTheme) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                            }
                        }
                    }
                }
                Crossfade(
                    targetState = song.toArtwork(),
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "MiniPlayerCoverCrossfade"
                ) { targetSong ->
                    val isVinylActive = coverShape == 2 && coverVinylEffect
                    val isSpinActive = coverShape == 2 && coverSpin && isPlaying
                    if (isVinylActive) {
                        VinylRecordAsyncCover(
                            model = targetSong.coverUrl ?: targetSong.uri,
                            rotation = if (isSpinActive) spinRotation else 0f,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val activeShape = CircleShape
                        Surface(
                            shape = activeShape,
                            modifier = Modifier
                                .fillMaxSize()
                                .rotate(if (isSpinActive) spinRotation else 0f),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            SongCoverImage(
                                coverUrl = targetSong.coverUrl ?: targetSong.uri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                shape = activeShape,
                                iconScale = 0.68f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerWaveform(
    context: Context,
    passedMagnitudes: FloatArray,
    color: Color
) {
    val activeMagnitudes = if (passedMagnitudes.isNotEmpty()) {
        passedMagnitudes
    } else {
        val pm = remember(context) { PlaybackManager.getInstance(context) }
        val pmData by pm.visualizerData.collectAsState()
        pmData
    }
    WaveformVisualizer(
        modifier = Modifier
            .fillMaxSize()
            .alpha(0.3f)
            .blur(16.dp),
        magnitudes = activeMagnitudes,
        color = color
    )
}

@Composable
fun ReusableSkipIcon(
    isNext: Boolean,
    controlsIconStyle: Int,
    isControlsFilled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val visualOffset = if (controlsIconStyle > 0) {
        if (isNext) 2.dp else (-2).dp
    } else 0.dp
    val flipModifier = if (!isNext && controlsIconStyle > 0) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier
    val combinedModifier = modifier.offset(x = visualOffset).then(flipModifier)

    when (controlsIconStyle) {
        1 -> {
            val res = if (isControlsFilled) R.drawable.play_2_filled else R.drawable.play_2
            Icon(
                painter = painterResource(res),
                contentDescription = null,
                tint = tint,
                modifier = combinedModifier
            )
        }
        2 -> {
            val res = if (isControlsFilled) R.drawable.play_3_filled else R.drawable.play_3
            Icon(
                painter = painterResource(res),
                contentDescription = null,
                tint = tint,
                modifier = combinedModifier
            )
        }
        else -> {
            val vector = if (isControlsFilled) {
                if (isNext) Icons.Default.SkipNext else Icons.Default.SkipPrevious
            } else {
                if (isNext) Icons.Outlined.SkipNext else Icons.Outlined.SkipPrevious
            }
            Icon(
                imageVector = vector,
                contentDescription = null,
                tint = tint,
                modifier = modifier
            )
        }
    }
}

@Composable
fun CavaThreeDots(
    isPlaying: Boolean,
    visualizerData: FloatArray,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "CavaFallbackAnim")

    val fallbackH1 by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 430, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cavaBar1"
    )
    val fallbackH2 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 310, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cavaBar2"
    )
    val fallbackH3 by infiniteTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 510, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cavaBar3"
    )

    val hasVisualizerSignal = isPlaying && visualizerData.isNotEmpty() && visualizerData.any { it > 0.15f }

    val rawTarget1 = when {
        !isPlaying -> 0f
        hasVisualizerSignal -> ((visualizerData.getOrElse(4) { 0.1f } - 0.1f) / 0.8f).coerceIn(0f, 1f)
        else -> fallbackH1
    }

    val rawTarget2 = when {
        !isPlaying -> 0f
        hasVisualizerSignal -> ((visualizerData.getOrElse(14) { 0.1f } - 0.1f) / 0.8f).coerceIn(0f, 1f)
        else -> fallbackH2
    }

    val rawTarget3 = when {
        !isPlaying -> 0f
        hasVisualizerSignal -> ((visualizerData.getOrElse(24) { 0.1f } - 0.1f) / 0.8f).coerceIn(0f, 1f)
        else -> fallbackH3
    }

    val animSpec = if (hasVisualizerSignal) {
        spring<Dp>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    } else {
        spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }

    val h1 by animateDpAsState(
        targetValue = 3.5.dp + (11.5.dp * rawTarget1),
        animationSpec = animSpec,
        label = "cavaH1"
    )
    val h2 by animateDpAsState(
        targetValue = 3.5.dp + (15.5.dp * rawTarget2),
        animationSpec = animSpec,
        label = "cavaH2"
    )
    val h3 by animateDpAsState(
        targetValue = 3.5.dp + (9.5.dp * rawTarget3),
        animationSpec = animSpec,
        label = "cavaH3"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(h1)
                .background(tint, CircleShape)
        )
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(h2)
                .background(tint, CircleShape)
        )
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(h3)
                .background(tint, CircleShape)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerOptionPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    useBlurControls: Boolean = false,
    hasBlurBackground: Boolean = false,
    blurContainerColor: Color = Color.Black.copy(alpha = 0.5f),
    isAmoled: Boolean = false,
    isDarkTheme: Boolean = true,
    activeAccent: Color = MaterialTheme.colorScheme.primary,
    isLandscape: Boolean = false,
    isCompact: Boolean = false
) {
    val isBlur = useBlurControls || hasBlurBackground

    val cornerPercent by animateIntAsState(
        targetValue = if (isActive) 28 else 50,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillIconCornerMorph"
    )
    val iconBadgeShape = RoundedCornerShape(percent = cornerPercent)

    val pillCornerPercent by animateIntAsState(
        targetValue = if (isActive) 30 else 50,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillOuterCornerMorph"
    )
    val pillShape = RoundedCornerShape(percent = pillCornerPercent)

    val targetPillBg = if (isBlur) {
        if (isActive) Color.White.copy(alpha = 0.22f) else blurContainerColor
    } else {
        if (isActive) {
            activeAccent.copy(alpha = 0.16f)
        } else if (isAmoled) {
            Color(0xFF222222)
        } else if (isDarkTheme) {
            Color.Black.copy(alpha = 0.40f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.70f)
        }
    }
    val pillBg by animateColorAsState(targetValue = targetPillBg, animationSpec = tween(220), label = "pillBg")

    val targetIconBadgeBg = if (isBlur) {
        if (isActive) Color.White else Color.White.copy(alpha = 0.12f)
    } else {
        if (isActive) activeAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }
    val iconBadgeBg by animateColorAsState(targetValue = targetIconBadgeBg, animationSpec = tween(220), label = "iconBadgeBg")

    val targetIconTint = if (isBlur) {
        if (isActive) Color.Black else Color.White.copy(alpha = 0.85f)
    } else {
        if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconTint by animateColorAsState(targetValue = targetIconTint, animationSpec = tween(220), label = "iconTint")

    val targetTextColor = if (isBlur) {
        if (isActive) Color.White else Color.White.copy(alpha = 0.80f)
    } else {
        if (isActive) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
    }
    val textColor by animateColorAsState(targetValue = targetTextColor, animationSpec = tween(220), label = "textColor")

    val pillHeight = when {
        isCompact -> 32.dp
        isLandscape -> 36.dp
        else -> 40.dp
    }
    val badgeSize = when {
        isCompact -> 22.dp
        isLandscape -> 26.dp
        else -> 28.dp
    }
    val iconSize = when {
        isCompact -> 13.dp
        isLandscape -> 15.dp
        else -> 16.dp
    }
    val textSize = when {
        isCompact -> 9.5.sp
        isLandscape -> 11.sp
        else -> 11.5.sp
    }

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Box(
        modifier = modifier
            .height(pillHeight)
            .bounceClick(0.95f)
            .clip(pillShape)
            .background(pillBg, pillShape)
            .then(clickModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isCompact) 4.dp else if (isLandscape) 5.dp else 6.dp,
                    end = if (isCompact) 4.dp else if (isLandscape) 6.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .background(color = iconBadgeBg, shape = iconBadgeShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
            }

            Spacer(modifier = Modifier.width(if (isCompact) 3.dp else if (isLandscape) 5.dp else 6.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = textSize,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}
```[cite: 18]

---

### 2. `app/src/main/java/com/demonlab/lune/ui/activities/LyricsActivity.kt`

```kotlin
package com.demonlab.lune.ui.activities

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Edit
import com.demonlab.lune.R
import com.demonlab.lune.ui.lyrics.LyricsEditorSheet
import com.demonlab.lune.ui.sharecard.ShareCardEditorSheet
import com.demonlab.lune.ui.sharecard.ShareCardTemplate
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.ui.theme.LuneTheme
import androidx.compose.foundation.isSystemInDarkTheme
import com.demonlab.lune.tools.SettingsManager
import kotlinx.coroutines.delay
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import coil.request.ImageRequest
import android.os.Vibrator
import com.demonlab.lune.ui.player.MiniPlayer
import com.demonlab.lune.ui.player.MiniPlayerMinimized
import com.demonlab.lune.ui.utils.bounceClick
import com.demonlab.lune.ui.utils.fastSmoothScrollToItem
import com.demonlab.lune.ui.utils.triggerLightVibration
import com.demonlab.lune.ui.theme.getControlsPrimaryColor
import com.demonlab.lune.ui.lyrics.LyricWord
import com.demonlab.lune.ui.lyrics.LyricsLine
import com.demonlab.lune.ui.lyrics.parseLyrics
import com.demonlab.lune.ui.lyrics.TIME_TAG_PATTERN
import java.util.regex.Pattern

class LyricsActivity : ComponentActivity() {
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
            val useCustomColors = settingsManager.useCustomColors
            val customColorPalette = settingsManager.customColorPalette

            LuneTheme(
                darkTheme = targetDarkTheme,
                useCustomColors = useCustomColors,
                customColorPalette = customColorPalette
            ) {
                LyricsScreen(onBack = { finish() }, isDarkTheme = targetDarkTheme)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LyricsScreen(onBack: () -> Unit, isDarkTheme: Boolean = false) {
    val context = LocalContext.current
    val playbackManager = remember { PlaybackManager.getInstance(context) }
    val song = playbackManager.currentSong ?: return
    val rawLyrics = playbackManager.currentLyrics
    
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showShareCardSheet by remember { mutableStateOf(false) }
    
    val isPlaying = playbackManager.isPlaying
    
    var currentProgress by remember { mutableStateOf(playbackManager.getProgress()) }
    val currentPositionMs = (song.duration * currentProgress).toLong()
    
    var userOffsetMs by remember(song.id) { mutableLongStateOf(0L) }
    var showOffsetControl by remember { mutableStateOf(false) }

    val lyricsLines = remember(rawLyrics, userOffsetMs) { 
        val lines = parseLyrics(rawLyrics, userOffsetMs)
        Log.i("LyricsActivity", "Parsed ${lines.size} synced lines")
        lines
    }
    val lyricsSettings = remember { SettingsManager.getInstance(context) }
    val listState = rememberLazyListState()
    val vibrator = remember(context) { context.getSystemService(Vibrator::class.java) }
    var textAlignIndex by remember { mutableIntStateOf(lyricsSettings.lyricsTextAlignment) }
    var speedIndex by remember { mutableIntStateOf(lyricsSettings.lyricsSpeedIndex) }
    val alignments = listOf(TextAlign.Start, TextAlign.Center)
    val speedOptions = listOf("1", "2", "3", "5")
    var isLyricsMiniPlayerMinimized by remember { mutableStateOf(false) }
    val playNext: () -> Unit = { playbackManager.playNextFromService() }
    val playPrevious: () -> Unit = { playbackManager.playPreviousFromService() }
    var keepScreenOn by remember { mutableStateOf(lyricsSettings.keepScreenOn) }

    LaunchedEffect(keepScreenOn) {
        val window = (context as? androidx.activity.ComponentActivity)?.window
        if (keepScreenOn) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    
    // Sync progress periodically. This runs constantly to keep the playback position updated.
    LaunchedEffect(Unit) {
        while (true) {
            currentProgress = playbackManager.getProgress()
            delay(50)
        }
    }
    
    // Auto-scroll to current line
    val speedMultiplier = speedOptions[speedIndex].toFloat()
    val adjustedPositionMs = (currentPositionMs * speedMultiplier).toLong().coerceAtMost(song.duration)
    val activeIndex = remember(adjustedPositionMs, lyricsLines) {
        lyricsLines.indexOfLast { it.timeMs <= adjustedPositionMs }.coerceAtLeast(0)
    }
    
    LaunchedEffect(activeIndex) {
        if (lyricsLines.isNotEmpty()) {
            listState.fastSmoothScrollToItem(
                (activeIndex - 2).coerceAtLeast(0)
            )
        }
    }

    val isBlurActive = lyricsSettings.isBlurEnabled && if (isDarkTheme) lyricsSettings.isBlurDarkMode else lyricsSettings.isBlurLightMode
    val lyricsTextColor = if (isBlurActive) (if (isDarkTheme) Color.White else Color(0xFF1C1C1E)) else MaterialTheme.colorScheme.onSurface
    val lyricsMutedColor = if (isBlurActive) (if (isDarkTheme) Color.White.copy(alpha = 0.3f) else Color(0xFF1C1C1E).copy(alpha = 0.35f)) else MaterialTheme.colorScheme.onSurfaceVariant
    val lyricsMuted2Color = if (isBlurActive) (if (isDarkTheme) Color.White.copy(alpha = 0.7f) else Color(0xFF1C1C1E).copy(alpha = 0.65f)) else MaterialTheme.colorScheme.onSurfaceVariant
    val lyricsMuted08Color = if (isBlurActive) (if (isDarkTheme) Color.White.copy(alpha = 0.8f) else Color(0xFF1C1C1E).copy(alpha = 0.8f)) else MaterialTheme.colorScheme.onSurface

    Box(modifier = Modifier.fillMaxSize()) {
        if (isBlurActive) {
            // Blurred Background
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = song.coverUrl ?: song.uri,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(50.dp)
                        .alpha(0.5f),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (isDarkTheme) {
                                    listOf(
                                        Color.Black.copy(alpha = 0.6f),
                                        Color.Black.copy(alpha = 0.8f)
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.65f),
                                        Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            )
                        )
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
            )
        }

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Surface(
                        shape = CircleShape,
                        color = if (isBlurActive) (if (isDarkTheme) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.1f)) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = if (isBlurActive) (if (isDarkTheme) Color.White else Color(0xFF1C1C1E)) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = lyricsTextColor,
                        maxLines = 1
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = lyricsMuted2Color,
                        maxLines = 1
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val pillBg = if (isBlurActive) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.08f)
                    } else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

                    val pillBorder = if (isBlurActive) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
                    } else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

                    val pillDivider = if (isBlurActive) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.15f)
                    } else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

                    val itemColor = lyricsTextColor

                    // Divided Pill Container (Material 3 Expressive Floating Toolbar)
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, pillBorder),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            // 1. Alignment toggle
                            Box(
                                modifier = Modifier
                                    .bounceClick(0.92f)
                                    .clip(CircleShape)
                                    .clickable {
                                        val next = (textAlignIndex + 1) % alignments.size
                                        textAlignIndex = next
                                        lyricsSettings.lyricsTextAlignment = next
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (alignments[textAlignIndex] == TextAlign.Start) Icons.AutoMirrored.Filled.FormatAlignLeft else Icons.Default.FormatAlignCenter,
                                    contentDescription = "Alineación",
                                    tint = itemColor,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            // Divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(pillDivider)
                            )

                            // 2. Playback speed toggle
                            Box(
                                modifier = Modifier
                                    .bounceClick(0.92f)
                                    .clip(CircleShape)
                                    .clickable {
                                        val next = (speedIndex + 1) % speedOptions.size
                                        speedIndex = next
                                        lyricsSettings.lyricsSpeedIndex = next
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${speedOptions[speedIndex]}x",
                                    color = itemColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(pillDivider)
                            )

                            // 3. Timing offset adjustment
                            val isOffsetActive = showOffsetControl || userOffsetMs != 0L
                            Box(
                                modifier = Modifier
                                    .bounceClick(0.92f)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOffsetActive) {
                                            if (isBlurActive) {
                                                if (isDarkTheme) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.15f)
                                            } else MaterialTheme.colorScheme.primaryContainer
                                        } else Color.Transparent
                                    )
                                    .clickable { showOffsetControl = !showOffsetControl }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Ajustar sincronización",
                                    tint = if (isOffsetActive && !isBlurActive) MaterialTheme.colorScheme.onPrimaryContainer else itemColor,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    // Adjacent Squircle Button: Edit lyrics
                    val squircleBg = if (showLyricsEditor) {
                        if (isBlurActive) {
                            if (isDarkTheme) Color.White.copy(alpha = 0.32f) else Color.Black.copy(alpha = 0.22f)
                        } else MaterialTheme.colorScheme.primaryContainer
                    } else if (isBlurActive) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = squircleBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .bounceClick(0.92f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showLyricsEditor = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit_lyrics),
                                tint = if (showLyricsEditor && !isBlurActive) MaterialTheme.colorScheme.onPrimaryContainer else itemColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Adjacent Squircle Button: Share lyric card
                    val shareSquircleBg = if (showShareCardSheet) {
                        if (isBlurActive) {
                            if (isDarkTheme) Color.White.copy(alpha = 0.32f) else Color.Black.copy(alpha = 0.22f)
                        } else MaterialTheme.colorScheme.primaryContainer
                    } else if (isBlurActive) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = shareSquircleBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .bounceClick(0.92f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showShareCardSheet = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.option_share),
                                tint = if (showShareCardSheet && !isBlurActive) MaterialTheme.colorScheme.onPrimaryContainer else itemColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showOffsetControl,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isBlurActive) Color.Black.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Offset: ${if (userOffsetMs > 0) "+$userOffsetMs" else "$userOffsetMs"} ms",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBlurActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            if (userOffsetMs != 0L) {
                                TextButton(onClick = { userOffsetMs = 0L }) {
                                    Text("Reset", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { userOffsetMs -= 500L },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("-0.5s", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { userOffsetMs -= 100L },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("-0.1s", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { userOffsetMs += 100L },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+0.1s", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { userOffsetMs += 500L },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+0.5s", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                val isTransitioning = playbackManager.isTransitioning
                
                androidx.compose.animation.AnimatedVisibility(
                    visible = isTransitioning,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val infiniteTransition = rememberInfiniteTransition(label = "MixingAnimation")
                            val rotation by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(2000, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "LogoRotation"
                            )
                            val bounceOffset by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = -20f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1000, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "TextBounce"
                            )
                            
                            Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = com.demonlab.lune.R.drawable.ic_logo_diamonds),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                    modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = rotation }
                                )
                                Icon(
                                    painter = painterResource(id = com.demonlab.lune.R.drawable.ic_logo_note),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxSize(0.6f)
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            val transitionText = if (playbackManager.isAutomix) {
                                stringResource(com.demonlab.lune.R.string.transition_mixing)
                            } else {
                                stringResource(com.demonlab.lune.R.string.transition_crossfade)
                            }
                            
                            Text(
                                text = transitionText,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.graphicsLayer {
                                    translationY = bounceOffset
                                }
                            )
                        }
                    }
                }
                
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isTransitioning,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {

            if (lyricsLines.size < 2 && !rawLyrics.isNullOrBlank()) {
                // If we found 0 or only 1 synced line, but we have a raw string, show it.
                val displayLines = rawLyrics.lines()
                    .map { TIME_TAG_PATTERN.matcher(it).replaceAll("").trim() }
                    .filter { it.isNotBlank() }
                
                Box(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        displayLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 28.sp,
                                    textAlign = alignments[textAlignIndex]
                                ),
                                color = lyricsMuted08Color,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            } else if (lyricsLines.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isBlurActive) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Lyrics,
                                    contentDescription = null,
                                    tint = if (isBlurActive) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.no_lyrics_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = lyricsTextColor,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.no_lyrics_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = lyricsMuted2Color,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { showLyricsEditor = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isBlurActive) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.add_lyrics),
                                fontWeight = FontWeight.SemiBold,
                                color = if (isBlurActive) Color.White else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 100.dp, bottom = 300.dp, start = 24.dp, end = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    itemsIndexed(lyricsLines) { index, line ->
                        val isActive = index == activeIndex
                        val color by animateColorAsState(
                            targetValue = if (isActive) lyricsTextColor else lyricsMutedColor,
                            animationSpec = tween(300),
                            label = "LyricColor"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1.1f else 1.0f,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy),
                            label = "LyricScale"
                        )

                        val onLineSeek = {
                            playbackManager.seekToTimeMs(line.timeMs)
                            if (song.duration > 0) {
                                currentProgress = (line.timeMs.toFloat() / song.duration.toFloat()).coerceIn(0f, 1f)
                            }
                            vibrator?.triggerLightVibration()
                            Unit
                        }

                        if (line.text.isBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp)
                                    .bounceClick(0.95f)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) { onLineSeek() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(32.dp).graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                )
                            }
                        } else if (isActive && line.words.isNotEmpty()) {
                            val annotatedText = buildAnnotatedString {
                                for (word in line.words) {
                                    val isPassed = word.timeMs <= adjustedPositionMs
                                    withStyle(
                                        SpanStyle(
                                            color = if (isPassed) lyricsTextColor else lyricsMuted2Color,
                                            fontWeight = if (isPassed) FontWeight.Bold else FontWeight.Medium
                                        )
                                    ) {
                                        append(word.text)
                                    }
                                }
                            }
                            Text(
                                text = annotatedText,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 24.sp,
                                    textAlign = alignments[textAlignIndex]
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .bounceClick(0.95f)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) { onLineSeek() }
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .bounceClick(0.95f)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) { onLineSeek() },
                                horizontalAlignment = if (alignments[textAlignIndex] == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start
                            ) {
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 24.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = alignments[textAlignIndex]
                                    ),
                                    color = color,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!line.translation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = line.translation,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Normal,
                                            textAlign = alignments[textAlignIndex]
                                        ),
                                        color = color.copy(alpha = if (isActive) 0.85f else 0.5f),
                                        modifier = Modifier.fillMaxWidth()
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

        // Mini Player
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedContent(
                targetState = isLyricsMiniPlayerMinimized,
                transitionSpec = {
                    (fadeIn(tween(250)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )) togetherWith (
                        fadeOut(tween(180)) + scaleOut(
                            targetScale = 0.88f,
                            animationSpec = tween(200)
                        )
                    ) using SizeTransform(clip = false) { _, _ ->
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "lyricsMiniPlayerTransition"
            ) { minimized ->
                if (minimized) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 16.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        MiniPlayerMinimized(
                            song = song,
                            coverShape = lyricsSettings.coverShape,
                            coverScale = lyricsSettings.coverScale,
                            coverSpin = lyricsSettings.coverSpin,
                            coverVinylEffect = lyricsSettings.coverVinylEffect,
                            hasBlurBackground = isBlurActive,
                            isDarkTheme = isDarkTheme,
                            isPlaying = isPlaying,
                            onRestore = { isLyricsMiniPlayerMinimized = false },
                            onExpandPlayer = { isLyricsMiniPlayerMinimized = false }
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        MiniPlayer(
                            song = song,
                            isPlaying = isPlaying,
                            progress = currentProgress,
                            showWaveform = false,
                            visualizerData = FloatArray(0),
                            currentOutputIcon = playbackManager.currentOutputIcon,
                            coverShape = lyricsSettings.coverShape,
                            coverScale = lyricsSettings.coverScale,
                            coverSpin = lyricsSettings.coverSpin,
                            coverVinylEffect = lyricsSettings.coverVinylEffect,
                            controlsIconStyle = lyricsSettings.controlsIconStyle,
                            isControlsFilled = lyricsSettings.isControlsFilled,
                            useCustomControlsColor = lyricsSettings.useCustomControlsColor,
                            controlsColorPalette = lyricsSettings.controlsColorPalette,
                            shape = CircleShape,
                            hasBlurBackground = isBlurActive,
                            isDarkTheme = isDarkTheme,
                            onTogglePlay = {
                                if (lyricsSettings.isHapticVibrationEnabled) {
                                    vibrator?.triggerLightVibration()
                                }
                                if (isPlaying) playbackManager.pause() else playbackManager.resume()
                            },
                            onExpand = { /* already viewing lyrics */ },
                            onPrevious = playPrevious,
                            onNext = playNext,
                            onMinimize = { isLyricsMiniPlayerMinimized = true }
                        )
                    }
                }
            }
        }

        if (showLyricsEditor) {
            LyricsEditorSheet(
                song = song,
                initialLyrics = rawLyrics,
                onDismiss = { showLyricsEditor = false },
                onLyricsSaved = {
                    showLyricsEditor = false
                }
            )
        }

        if (showShareCardSheet) {
            val quote = remember(lyricsLines, activeIndex, rawLyrics) {
                if (lyricsLines.isNotEmpty()) {
                    lyricsLines.drop(activeIndex.coerceAtLeast(0))
                        .take(3)
                        .map { it.text.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString("\n")
                } else {
                    rawLyrics.orEmpty()
                        .lines()
                        .map { TIME_TAG_PATTERN.matcher(it).replaceAll("").trim() }
                        .filter { it.isNotBlank() }
                        .take(3)
                        .joinToString("\n")
                }
            }
            ShareCardEditorSheet(
                song = song,
                initialTemplate = ShareCardTemplate.LYRIC_QUOTE,
                initialLyricQuote = quote,
                onDismiss = { showShareCardSheet = false }
            )
        }
    }
}
```[cite: 19]
