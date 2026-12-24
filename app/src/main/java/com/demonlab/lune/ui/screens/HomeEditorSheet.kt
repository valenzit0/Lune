package com.demonlab.lune.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.demonlab.lune.tools.Song
import com.demonlab.lune.ui.components.AppBlurBackdrop
import com.demonlab.lune.ui.components.BouncySwitch
import com.demonlab.lune.ui.utils.bounceClick
import com.demonlab.lune.ui.utils.rememberReorderableState
import com.demonlab.lune.ui.utils.reorderable
import com.demonlab.lune.ui.utils.reorderableItem

data class HomeShortcutCandidate(
    val shortcut: PinnedShortcut,
    val songCount: Int
)

private fun HomeSectionType.toIcon(): ImageVector = when (this) {
    HomeSectionType.HERO -> Icons.Default.Home
    HomeSectionType.WRAPPED_BANNER -> Icons.Default.AutoAwesome
    HomeSectionType.RECOMMENDATIONS -> Icons.Default.Recommend
    HomeSectionType.ARTIST_ALBUMS -> Icons.Default.Album
    HomeSectionType.PLAYLISTS -> Icons.Default.QueueMusic
    HomeSectionType.TOP_ARTISTS -> Icons.Default.Person
    HomeSectionType.TOP_GENRES -> Icons.Default.Category
    HomeSectionType.RECENTLY_ADDED -> Icons.Default.Schedule
}

internal fun PinnedShortcutType.toIcon(): ImageVector = when (this) {
    PinnedShortcutType.FOLDER -> Icons.Default.Folder
    PinnedShortcutType.ALBUM -> Icons.Default.Album
    PinnedShortcutType.AI_MIX -> Icons.Default.AutoAwesome
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeEditorSheet(
    visible: Boolean,
    config: HomeLayoutConfig,
    shortcutCandidates: List<HomeShortcutCandidate>,
    currentSong: Song?,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onMoveSection: (Int, Int) -> Unit,
    onToggleSectionVisibility: (HomeSectionType) -> Unit,
    onChangeSectionLayoutMode: (HomeSectionType, HomeSectionLayoutMode) -> Unit,
    onToggleShowPinnedRow: (Boolean) -> Unit,
    onTogglePinnedShortcut: (PinnedShortcut) -> Unit,
    onRemovePinnedShortcut: (String) -> Unit,
    onReset: () -> Unit
) {
    if (!visible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Secciones, 1 = Fijados
    var selectedShortcutFilter by remember { mutableStateOf<PinnedShortcutType?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val primaryTextColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val cardBgColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val accentColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                    .padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BottomSheetDefaults.DragHandle(
                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Cabecera
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editar inicio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = primaryTextColor
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                "Mantené presionado para arrastrar o usá las flechas"
                            } else {
                                "Fijá carpetas, álbumes o AI Mixes arriba (${config.pinnedShortcuts.size}/${HomeLayoutConfig.MAX_PINNED_SHORTCUTS})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextColor
                        )
                    }

                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Restablecer",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Restablecer",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Selector de pestañas: Secciones / Accesos fijados
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        0 to "Secciones (${config.visibleSections.size}/${config.sections.size})",
                        1 to "Fijados (${config.pinnedShortcuts.size})"
                    )
                    tabs.forEach { (tabIdx, label) ->
                        val isSelected = selectedTab == tabIdx
                        Surface(
                            onClick = { selectedTab = tabIdx },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.primary
                            } else {
                                cardBgColor
                            },
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(0.96f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) {
                                        if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        primaryTextColor
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 0) {
                    // Pestaña 0: Orden, visibilidad y modo Carrusel/Grilla
                    val listState = rememberLazyListState()
                    val latestOnMove by rememberUpdatedState(onMoveSection)
                    val reorderableState = rememberReorderableState(
                        listState = listState,
                        onMove = { from, to -> latestOnMove(from, to) }
                    )

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 460.dp)
                            .padding(horizontal = 16.dp)
                            .reorderable(reorderableState),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(
                            items = config.sections,
                            key = { _, item -> item.type.name }
                        ) { index, item ->
                            val isDragged = reorderableState.draggedIndex == index
                            val isLastVisible = item.isVisible && config.visibleSections.size <= 1

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isDragged) {
                                    if (hasBlurBackground) Color.White.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                } else {
                                    cardBgColor
                                },
                                border = if (isDragged) {
                                    BorderStroke(1.5.dp, accentColor)
                                } else {
                                    BorderStroke(
                                        1.dp,
                                        if (hasBlurBackground) Color.White.copy(alpha = 0.12f)
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .reorderableItem(reorderableState, index)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DragHandle,
                                            contentDescription = "Arrastrar",
                                            tint = secondaryTextColor,
                                            modifier = Modifier.size(20.dp)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Surface(
                                            shape = CircleShape,
                                            color = if (hasBlurBackground) Color.White.copy(alpha = 0.14f)
                                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = item.type.toIcon(),
                                                    contentDescription = null,
                                                    tint = accentColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.type.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (item.isVisible) primaryTextColor else secondaryTextColor.copy(alpha = 0.6f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.type.supportsLayoutToggle && item.isVisible) {
                                                Text(
                                                    text = "Vista: ${item.layoutMode.displayName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = secondaryTextColor
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { onMoveSection(index, index - 1) },
                                            enabled = index > 0,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowUpward,
                                                contentDescription = "Subir sección",
                                                tint = if (index > 0) accentColor else secondaryTextColor.copy(alpha = 0.25f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { onMoveSection(index, index + 1) },
                                            enabled = index < config.sections.lastIndex,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDownward,
                                                contentDescription = "Bajar sección",
                                                tint = if (index < config.sections.lastIndex) accentColor else secondaryTextColor.copy(alpha = 0.25f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        BouncySwitch(
                                            checked = item.isVisible,
                                            onCheckedChange = {
                                                if (!isLastVisible) {
                                                    onToggleSectionVisibility(item.type)
                                                }
                                            },
                                            thumbContent = {
                                                Icon(
                                                    imageVector = if (item.isVisible) Icons.Default.Check else Icons.Default.Close,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(SwitchDefaults.IconSize)
                                                )
                                            }
                                        )
                                    }

                                    // Selector Carrusel / Grilla por sección compatible
                                    AnimatedVisibility(
                                        visible = item.isVisible && item.type.supportsLayoutToggle,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp, start = 28.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            HomeSectionLayoutMode.entries.forEach { mode ->
                                                val isModeSelected = item.layoutMode == mode
                                                Surface(
                                                    onClick = { onChangeSectionLayoutMode(item.type, mode) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isModeSelected) {
                                                        if (hasBlurBackground) Color.White.copy(alpha = 0.25f)
                                                        else MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isModeSelected) accentColor
                                                        else secondaryTextColor.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = if (mode == HomeSectionLayoutMode.CAROUSEL) {
                                                                Icons.Default.ViewCarousel
                                                            } else {
                                                                Icons.Default.GridView
                                                            },
                                                            contentDescription = null,
                                                            tint = if (isModeSelected) accentColor else secondaryTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = mode.displayName,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (isModeSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isModeSelected) accentColor else secondaryTextColor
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
                } else {
                    // Pestaña 1: Accesos directos fijados (Carpetas, Álbumes, AI Mixes)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp, max = 460.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        // Switch para mostrar/ocultar la barra superior de fijados
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBgColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mostrar barra de accesos fijados",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryTextColor
                                    )
                                    Text(
                                        text = "Aparecen en la parte superior del Inicio",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryTextColor
                                    )
                                }
                                BouncySwitch(
                                    checked = config.showPinnedRow,
                                    onCheckedChange = onToggleShowPinnedRow,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (config.showPinnedRow) Icons.Default.Check else Icons.Default.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize)
                                        )
                                    }
                                )
                            }
                        }

                        // Chips de accesos fijados actualmente
                        if (config.pinnedShortcuts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = config.pinnedShortcuts,
                                    key = { it.id }
                                ) { pin ->
                                    InputChip(
                                        selected = true,
                                        onClick = { onRemovePinnedShortcut(pin.id) },
                                        label = {
                                            Text(
                                                text = pin.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = pin.type.toIcon(),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Quitar",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Buscador + filtros de categoría
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar carpeta, álbum o AI Mix...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = selectedShortcutFilter == null,
                                onClick = { selectedShortcutFilter = null },
                                label = { Text("Todos") }
                            )
                            PinnedShortcutType.entries.forEach { type ->
                                FilterChip(
                                    selected = selectedShortcutFilter == type,
                                    onClick = {
                                        selectedShortcutFilter = if (selectedShortcutFilter == type) null else type
                                    },
                                    label = { Text(type.displayName) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val filteredCandidates = remember(shortcutCandidates, selectedShortcutFilter, searchQuery) {
                            val q = searchQuery.trim().lowercase()
                            shortcutCandidates.filter { candidate ->
                                val matchesType = selectedShortcutFilter == null || candidate.shortcut.type == selectedShortcutFilter
                                val matchesQuery = q.isEmpty() ||
                                    candidate.shortcut.title.lowercase().contains(q) ||
                                    candidate.shortcut.subtitle.lowercase().contains(q)
                                matchesType && matchesQuery
                            }
                        }

                        val pinnedIds = remember(config.pinnedShortcuts) {
                            config.pinnedShortcuts.map { it.id }.toSet()
                        }

                        if (filteredCandidates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No se encontraron elementos para fijar",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryTextColor
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(
                                    items = filteredCandidates,
                                    key = { it.shortcut.id }
                                ) { candidate ->
                                    val isPinned = candidate.shortcut.id in pinnedIds
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isPinned) {
                                            if (hasBlurBackground) Color.White.copy(alpha = 0.20f)
                                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            cardBgColor
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onTogglePinnedShortcut(candidate.shortcut) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isPinned) accentColor else secondaryTextColor.copy(alpha = 0.16f),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = candidate.shortcut.type.toIcon(),
                                                        contentDescription = null,
                                                        tint = if (isPinned) {
                                                            if (hasBlurBackground) Color.Black else MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            primaryTextColor
                                                        },
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(12.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = candidate.shortcut.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = primaryTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(candidate.shortcut.type.displayName)
                                                        if (candidate.shortcut.subtitle.isNotBlank()) {
                                                            append(" · ")
                                                            append(candidate.shortcut.subtitle)
                                                        }
                                                        if (candidate.songCount > 0) {
                                                            append(" · ")
                                                            append("${candidate.songCount} pistas")
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = secondaryTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Icon(
                                                imageVector = if (isPinned) Icons.Default.CheckCircle else Icons.Default.PushPin,
                                                contentDescription = if (isPinned) "Fijado" else "Fijar",
                                                tint = if (isPinned) accentColor else secondaryTextColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Botón de cierre
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(48.dp)
                ) {
                    Text(
                        text = "Listo",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
