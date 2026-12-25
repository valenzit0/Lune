package com.demonlab.lune.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.demonlab.lune.R
import com.demonlab.lune.tools.PlaybackManager
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.ui.components.AppBlurBackdrop
import com.demonlab.lune.ui.customization.BlurCustomizationSection
import com.demonlab.lune.ui.customization.CustomizationSearchItem
import com.demonlab.lune.ui.customization.CustomizationTab
import com.demonlab.lune.ui.customization.FontCustomizationSection
import com.demonlab.lune.ui.customization.GeneralCustomizationSection
import com.demonlab.lune.ui.customization.PlayerCustomizationSection
import com.demonlab.lune.ui.customization.ThemeCustomizationSection
import com.demonlab.lune.ui.customization.WidgetCustomizationSection
import com.demonlab.lune.ui.theme.LuneTheme
import com.demonlab.lune.ui.utils.bounceClick
import kotlinx.coroutines.launch

class CustomizationActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsManager = SettingsManager.getInstance(this)
        val initialTab = CustomizationTab.fromId(intent.getStringExtra(EXTRA_INITIAL_TAB))
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableIntStateOf(settingsManager.themeMode) }
            var useCustomColors by remember { mutableStateOf(settingsManager.useCustomColors) }
            var customColorPalette by remember { mutableIntStateOf(settingsManager.customColorPalette) }
            var useAmoledPitchBlack by remember { mutableStateOf(settingsManager.useAmoledPitchBlack) }
            var isHapticVibrationEnabled by remember { mutableStateOf(settingsManager.isHapticVibrationEnabled) }
            var isCinematicEnabled by remember { mutableStateOf(settingsManager.isCinematicPlayerEnabled) }

            val systemInDarkTheme = isSystemInDarkTheme()
            val targetDarkTheme = when (themeMode) {
                1 -> false
                2 -> true
                else -> systemInDarkTheme
            }

            LuneTheme(
                darkTheme = targetDarkTheme,
                dynamicColor = true,
                useCustomColors = useCustomColors,
                customColorPalette = customColorPalette,
                useAmoledPitchBlack = useAmoledPitchBlack
            ) {
                UnifiedCustomizationScreen(
                    initialTab = initialTab,
                    onBack = { finish() },
                    settingsManager = settingsManager,
                    themeMode = themeMode,
                    useCustomColors = useCustomColors,
                    customColorPalette = customColorPalette,
                    useAmoledPitchBlack = useAmoledPitchBlack,
                    isHapticVibrationEnabled = isHapticVibrationEnabled,
                    isCinematicEnabled = isCinematicEnabled,
                    onThemeModeChanged = {
                        themeMode = it
                        settingsManager.themeMode = it
                    },
                    onCustomColorsChanged = {
                        useCustomColors = it
                        settingsManager.useCustomColors = it
                    },
                    onPaletteChanged = {
                        customColorPalette = it
                        settingsManager.customColorPalette = it
                    },
                    onAmoledChanged = {
                        useAmoledPitchBlack = it
                        settingsManager.useAmoledPitchBlack = it
                    },
                    onHapticChanged = {
                        isHapticVibrationEnabled = it
                        settingsManager.isHapticVibrationEnabled = it
                    },
                    onCinematicChanged = {
                        isCinematicEnabled = it
                        settingsManager.isCinematicPlayerEnabled = it
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"

        fun createIntent(context: Context, tab: CustomizationTab = CustomizationTab.GENERAL): Intent {
            return Intent(context, CustomizationActivity::class.java).apply {
                putExtra(EXTRA_INITIAL_TAB, tab.id)
            }
        }
    }
}

@Composable
fun AppIconDialog(
    currentIcon: String,
    currentSong: Song? = null,
    onDismiss: () -> Unit,
    onSelectIcon: (String) -> Unit
) {
    com.demonlab.lune.ui.customization.AppIconDialog(
        currentIcon = currentIcon,
        currentSong = currentSong,
        onDismiss = onDismiss,
        onSelectIcon = onSelectIcon
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun UnifiedCustomizationScreen(
    initialTab: CustomizationTab,
    onBack: () -> Unit,
    settingsManager: SettingsManager,
    themeMode: Int,
    useCustomColors: Boolean,
    customColorPalette: Int,
    useAmoledPitchBlack: Boolean,
    isHapticVibrationEnabled: Boolean,
    isCinematicEnabled: Boolean,
    onThemeModeChanged: (Int) -> Unit,
    onCustomColorsChanged: (Boolean) -> Unit,
    onPaletteChanged: (Int) -> Unit,
    onAmoledChanged: (Boolean) -> Unit,
    onHapticChanged: (Boolean) -> Unit,
    onCinematicChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackManager = remember { PlaybackManager.getInstance(context) }
    val currentSong = playbackManager.currentSong

    val isDarkTheme = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val hasBlurBackground = settingsManager.isBlurEnabled &&
        ((isDarkTheme && settingsManager.isBlurDarkMode) || (!isDarkTheme && settingsManager.isBlurLightMode))
    val hasActiveBlur = hasBlurBackground && currentSong != null

    val tabs = remember { CustomizationTab.entries }
    val pagerState = rememberPagerState(
        initialPage = initialTab.ordinal,
        pageCount = { tabs.size }
    )
    val tabRowState = rememberLazyListState()

    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(pagerState.currentPage) {
        tabRowState.animateScrollToItem(pagerState.currentPage)
    }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchQuery = ""
    }

    val searchIndex = buildCustomizationSearchIndex(context)

    val filteredResults = remember(searchQuery, searchIndex) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else searchIndex.filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.keywords.lowercase().contains(q)
        }
    }

    AppBlurBackdrop(
        hasBlurBackground = hasBlurBackground,
        isDarkTheme = isDarkTheme,
        currentSong = currentSong
    ) {
        Scaffold(
            containerColor = if (hasActiveBlur) Color.Transparent else MaterialTheme.colorScheme.surface,
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        title = {
                            if (isSearchActive) {
                                TextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            text = "Buscar ajuste visual...",
                                            color = if (hasActiveBlur) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                        focusedTextColor = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.onSurface,
                                        cursorColor = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                )
                            } else {
                                Text(
                                    text = "Personalización visual",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (isSearchActive) {
                                        isSearchActive = false
                                        searchQuery = ""
                                    } else {
                                        onBack()
                                    }
                                },
                                modifier = Modifier.bounceClick()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasActiveBlur) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_back),
                                            tint = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    if (isSearchActive) {
                                        if (searchQuery.isNotEmpty()) {
                                            searchQuery = ""
                                        } else {
                                            isSearchActive = false
                                        }
                                    } else {
                                        isSearchActive = true
                                    }
                                },
                                modifier = Modifier.bounceClick()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasActiveBlur) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = null,
                                            tint = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        )
                    )

                    if (!isSearchActive || searchQuery.isBlank()) {
                        LazyRow(
                            state = tabRowState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(tabs) { index, tab ->
                                val isSelected = pagerState.currentPage == index
                                val pillBg = when {
                                    isSelected && hasActiveBlur -> Color.White
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    hasActiveBlur -> Color.White.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                }
                                val pillContent = when {
                                    isSelected && hasActiveBlur -> Color.Black
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    hasActiveBlur -> Color.White.copy(alpha = 0.9f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Surface(
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = pillBg,
                                    border = if (!isSelected && hasActiveBlur) {
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                                    } else null,
                                    modifier = Modifier.bounceClick()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = null,
                                            tint = pillContent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = tab.shortLabel ?: stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = pillContent,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                AnimatedContent(
                    targetState = isSearchActive && searchQuery.isNotBlank(),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "customizationSearchSwap"
                ) { showingSearchResults ->
                    if (showingSearchResults) {
                        if (filteredResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No se encontraron ajustes para \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (hasActiveBlur) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredResults) { result ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .bounceClick()
                                            .clickable {
                                                isSearchActive = false
                                                searchQuery = ""
                                                if (result.externalAction != null) {
                                                    result.externalAction.invoke()
                                                } else if (result.targetTab != null) {
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(result.targetTab.ordinal)
                                                    }
                                                }
                                            },
                                        shape = RoundedCornerShape(22.dp),
                                        color = if (hasActiveBlur) {
                                            if (isDarkTheme) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.24f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (hasActiveBlur) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = result.icon,
                                                        contentDescription = null,
                                                        tint = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = result.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasActiveBlur) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = result.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (hasActiveBlur) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = if (hasActiveBlur) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            when (tabs[page]) {
                                CustomizationTab.GENERAL -> GeneralCustomizationSection(
                                    settingsManager = settingsManager,
                                    currentSong = currentSong,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    isHapticVibrationEnabled = isHapticVibrationEnabled,
                                    isCinematicEnabled = isCinematicEnabled,
                                    onHapticChanged = onHapticChanged,
                                    onCinematicChanged = onCinematicChanged
                                )
                                CustomizationTab.THEME -> ThemeCustomizationSection(
                                    settingsManager = settingsManager,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    themeMode = themeMode,
                                    useCustomColors = useCustomColors,
                                    customColorPalette = customColorPalette,
                                    useAmoledPitchBlack = useAmoledPitchBlack,
                                    onThemeModeChanged = onThemeModeChanged,
                                    onCustomColorsChanged = onCustomColorsChanged,
                                    onColorPaletteChanged = onPaletteChanged,
                                    onAmoledChanged = onAmoledChanged
                                )
                                CustomizationTab.PLAYER -> PlayerCustomizationSection(
                                    settingsManager = settingsManager,
                                    currentSong = currentSong,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    onNavigateToTab = { target ->
                                        scope.launch {
                                            pagerState.animateScrollToPage(target.ordinal)
                                        }
                                    }
                                )
                                CustomizationTab.BLUR -> BlurCustomizationSection(
                                    settingsManager = settingsManager,
                                    currentSong = currentSong,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme
                                )
                                CustomizationTab.FONT -> FontCustomizationSection(
                                    settingsManager = settingsManager,
                                    currentSong = currentSong,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme
                                )
                                CustomizationTab.WIDGETS -> WidgetCustomizationSection(
                                    settingsManager = settingsManager,
                                    currentSong = currentSong,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun buildCustomizationSearchIndex(context: Context): List<CustomizationSearchItem> {
    val generalLabel = stringResource(R.string.general)
    val themeLabel = stringResource(R.string.theme)
    val playerLabel = "Reproductor"
    val blurLabel = stringResource(R.string.blur)
    val fontLabel = stringResource(R.string.font_customization)
    val widgetLabel = "Widgets"

    val appIconTitle = stringResource(R.string.app_icon_title)
    val customTitle = stringResource(R.string.custom_title)
    val sectionTitle = stringResource(R.string.section_customization)
    val aiTitle = stringResource(R.string.show_ai_section)
    val hapticTitle = stringResource(R.string.haptic_vibration)
    val songInfoTitle = stringResource(R.string.song_info)
    val cinematicTitle = stringResource(R.string.cinematic_player)
    val quickPlayerTitle = stringResource(R.string.quick_player)
    val crossfadeTitle = stringResource(R.string.crossfade_time)
    val loopingTitle = stringResource(R.string.seamless_looping)
    val scrollTopTitle = stringResource(R.string.scroll_to_top_button)

    val themeModeTitle = stringResource(R.string.theme_mode_title)
    val amoledTitle = stringResource(R.string.amoled_pitch_black)
    val colorsTitle = stringResource(R.string.use_custom_colors)

    val enableBlurTitle = stringResource(R.string.enable_blur)
    val fontSizeTitle = stringResource(R.string.font_size)
    val importFontTitle = stringResource(R.string.font_import_button)

    val progressBarTitle = stringResource(R.string.progress_bar_style_title)
    val controlsStyleTitle = stringResource(R.string.controls_style_title)
    val lyricsOnCoverTitle = stringResource(R.string.lyrics_on_cover_title)
    val gestureTitle = stringResource(R.string.gesture)
    val widgetSolidBgTitle = stringResource(R.string.widget_solid_bg)
    val widgetCircularTitle = stringResource(R.string.widget_circular_cover)

    return remember(context, generalLabel, themeLabel, blurLabel, fontLabel) {
        listOf(
            // General
            CustomizationSearchItem(appIconTitle, generalLabel, "icono icon app launcher", Icons.Default.Apps, CustomizationTab.GENERAL),
            CustomizationSearchItem(customTitle, generalLabel, "titulo nombre lune header", Icons.Default.Edit, CustomizationTab.GENERAL),
            CustomizationSearchItem(sectionTitle, generalLabel, "secciones pestañas tabs biblioteca", Icons.Default.ViewAgenda, CustomizationTab.GENERAL),
            CustomizationSearchItem(aiTitle, generalLabel, "ia ai mixes recomendaciones", Icons.Default.AutoAwesome, CustomizationTab.GENERAL),
            CustomizationSearchItem(hapticTitle, generalLabel, "vibracion haptica feedback", Icons.Default.PhoneAndroid, CustomizationTab.GENERAL),
            CustomizationSearchItem(songInfoTitle, generalLabel, "bitrate flac calidad info cancion", Icons.Default.MusicNote, CustomizationTab.GENERAL),
            CustomizationSearchItem(cinematicTitle, generalLabel, "cinematico reproductor", Icons.Default.AutoAwesome, CustomizationTab.GENERAL),
            CustomizationSearchItem(quickPlayerTitle, generalLabel, "reproductor rapido quick player", Icons.Default.Speed, CustomizationTab.GENERAL),
            CustomizationSearchItem(crossfadeTitle, generalLabel, "crossfade fundido segundos transicion", Icons.Default.Tune, CustomizationTab.GENERAL),
            CustomizationSearchItem(loopingTitle, generalLabel, "bucle loop repeticion", Icons.Default.AllInclusive, CustomizationTab.GENERAL),
            CustomizationSearchItem(scrollTopTitle, generalLabel, "subir arriba boton scroll", Icons.Default.KeyboardArrowUp, CustomizationTab.GENERAL),

            // Tema
            CustomizationSearchItem(themeModeTitle, themeLabel, "tema claro oscuro sistema dark light auto", Icons.Default.DarkMode, CustomizationTab.THEME),
            CustomizationSearchItem(amoledTitle, themeLabel, "amoled oled negro puro pitch black", Icons.Default.DarkMode, CustomizationTab.THEME),
            CustomizationSearchItem(colorsTitle, themeLabel, "colores paleta acento material custom", Icons.Default.Palette, CustomizationTab.THEME),

            // Reproductor
            CustomizationSearchItem("Diseño modular y slots", playerLabel, "bloques layout editor accesos rapidos plantillas audiofilo minimalista", Icons.Default.DashboardCustomize, CustomizationTab.PLAYER),
            CustomizationSearchItem("Carátula física interactiva", playerLabel, "vinilo cd jewel case casete retro giroscopio scrub", Icons.Default.Album, CustomizationTab.PLAYER),
            CustomizationSearchItem("Fondo degradado y AGSL", playerLabel, "shader agsl mesh aurora vidrio grano grain reactivo audio", Icons.Default.Gradient, CustomizationTab.PLAYER),
            CustomizationSearchItem(progressBarTitle, playerLabel, "barra progreso onda recta wavy linear", Icons.Default.LinearScale, CustomizationTab.PLAYER),
            CustomizationSearchItem(controlsStyleTitle, playerLabel, "controles botones play iconos relleno color", Icons.Default.PlayArrow, CustomizationTab.PLAYER),
            CustomizationSearchItem(lyricsOnCoverTitle, playerLabel, "letras lyrics portada cover", Icons.Default.Lyrics, CustomizationTab.PLAYER),
            CustomizationSearchItem(gestureTitle, playerLabel, "gestos swipe deslizar reproductor", Icons.Default.Gesture, CustomizationTab.PLAYER),

            // Blur
            CustomizationSearchItem(enableBlurTitle, blurLabel, "blur desenfoque vidrio glass", Icons.Default.BlurOn, CustomizationTab.BLUR),
            CustomizationSearchItem("Fondos generativos (AGSL)", blurLabel, "shader agsl mesh gradient aurora grano grain velocidad", Icons.Default.AutoAwesome, CustomizationTab.BLUR),

            // Fuentes
            CustomizationSearchItem(fontSizeTitle, fontLabel, "tamaño fuente escala texto letra", Icons.Default.TextFields, CustomizationTab.FONT),
            CustomizationSearchItem(importFontTitle, fontLabel, "importar ttf otf tipografia casete quicksand", Icons.Default.FontDownload, CustomizationTab.FONT),

            // Widgets
            CustomizationSearchItem(widgetSolidBgTitle, widgetLabel, "widget fondo solido blur oscuridad escritorio inicio", Icons.Default.Widgets, CustomizationTab.WIDGETS),
            CustomizationSearchItem(widgetCircularTitle, widgetLabel, "widget caratula circular vinilo disco", Icons.Default.Circle, CustomizationTab.WIDGETS)
        )
    }
}
