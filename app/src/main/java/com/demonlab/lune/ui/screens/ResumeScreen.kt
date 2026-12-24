package com.demonlab.lune.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.demonlab.lune.R
import com.demonlab.lune.data.Playlist
import com.demonlab.lune.tools.SettingsManager
import com.demonlab.lune.tools.Song
import com.demonlab.lune.ui.data.Album
import com.demonlab.lune.ui.screens.resume.ArtistAlbumsSection
import com.demonlab.lune.ui.screens.resume.ArtistAlbumsSectionData
import com.demonlab.lune.ui.screens.resume.ArtistItem
import com.demonlab.lune.ui.screens.resume.GenreItem
import com.demonlab.lune.ui.screens.resume.HeroSection
import com.demonlab.lune.ui.screens.resume.PlaylistGridSection
import com.demonlab.lune.ui.screens.resume.RecentlyAddedSection
import com.demonlab.lune.ui.screens.resume.RecommendationSection
import com.demonlab.lune.ui.screens.resume.TopArtistsSection
import com.demonlab.lune.ui.screens.resume.TopGenresSection
import com.demonlab.lune.ui.utils.bounceClick
import com.demonlab.lune.ui.viewmodels.MusicViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class LocalFolderEntry(
    val path: String,
    val name: String,
    val songs: List<Song>
)

private data class LocalAiMixEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val songs: List<Song>
)

@Composable
fun HomeScreen(
    viewModel: MusicViewModel,
    allSongs: List<Song>,
    allPlaylists: List<Playlist>,
    bottomPadding: Dp,
    currentSong: Song?,
    isPlaying: Boolean,
    playbackProgress: Float = 0f,
    hasBlurBackground: Boolean = false,
    isDarkTheme: Boolean = false,
    useCustomControlsColor: Boolean = false,
    controlsColorPalette: Int = 0,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit = {},
    onGenreClick: (String) -> Unit,
    onExpandPlayer: () -> Unit,
    onPlayToggle: () -> Unit,
    onFolderClick: ((String, List<Song>) -> Unit)? = null
) {
    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val homeLayoutConfig by settingsManager.homeLayoutConfig.collectAsState()

    val scrollState = rememberScrollState()
    var showWrapped by remember { mutableStateOf(false) }
    var showHomeEditor by remember { mutableStateOf(false) }
    val sUnknownArtist = stringResource(R.string.unknown_artist)

    val fallbackTopArtistName = remember(allSongs) {
        allSongs.filter { it.artist.isNotBlank() && !it.artist.equals("<unknown>", ignoreCase = true) }
            .groupingBy { it.artist.trim() }
            .eachCount()
            .maxByOrNull { it.value }?.key
    }

    val top3Songs = remember(viewModel.topSongStats, allSongs) {
        viewModel.topSongStats.mapNotNull { stat ->
            val idStr = stat.id.replace("SONG_", "")
            val id = idStr.toLongOrNull()
            allSongs.find { it.id == id }
        }.take(3)
    }

    val topSong = top3Songs.firstOrNull()

    val realTopArtistName = remember(viewModel.topArtistStats, viewModel.topSongStats, allSongs, fallbackTopArtistName) {
        val artistPlaysMap = mutableMapOf<String, Long>()

        for (stat in viewModel.topSongStats) {
            val sId = stat.id.removePrefix("SONG_").toLongOrNull()
            if (sId != null && stat.playCount > 0) {
                val s = allSongs.find { it.id == sId }
                val art = s?.artist?.trim()
                if (!art.isNullOrBlank() && !art.equals("<unknown>", ignoreCase = true)) {
                    artistPlaysMap[art] = (artistPlaysMap[art] ?: 0L) + stat.playCount
                }
            }
        }

        for (stat in viewModel.topArtistStats) {
            val art = stat.id.removePrefix("ARTIST_").trim()
            if (art.isNotBlank() && !art.equals("<unknown>", ignoreCase = true) && stat.playCount > 0) {
                val existing = artistPlaysMap[art] ?: 0L
                artistPlaysMap[art] = maxOf(existing, stat.playCount)
            }
        }

        val bestByPlays = artistPlaysMap.filter { it.value > 0 }.maxByOrNull { it.value }?.key

        bestByPlays
            ?: viewModel.topArtistStats.firstOrNull { it.playCount > 0 }?.id?.removePrefix("ARTIST_")?.trim()
            ?: fallbackTopArtistName
            ?: sUnknownArtist
    }

    val recommendations = remember(allSongs) {
        val topArtists = allSongs.groupingBy { it.artist.trim() }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }
            .take(5)
            .map { it.first }
        allSongs.filter { topArtists.contains(it.artist.trim()) }
            .distinctBy { it.id }
            .shuffled()
            .take(20)
    }

    val topPlaylists = remember(allPlaylists) {
        allPlaylists.take(10)
    }

    val topArtistsList = remember(allSongs, viewModel.topArtistStats, viewModel.topSongStats) {
        val artistPlaysMap = mutableMapOf<String, Long>()
        for (stat in viewModel.topSongStats) {
            val sId = stat.id.removePrefix("SONG_").toLongOrNull()
            if (sId != null && stat.playCount > 0) {
                val s = allSongs.find { it.id == sId }
                val art = s?.artist?.trim()
                if (!art.isNullOrBlank() && !art.equals("<unknown>", ignoreCase = true)) {
                    artistPlaysMap[art] = (artistPlaysMap[art] ?: 0L) + stat.playCount
                }
            }
        }
        for (stat in viewModel.topArtistStats) {
            val art = stat.id.removePrefix("ARTIST_").trim()
            if (art.isNotBlank() && !art.equals("<unknown>", ignoreCase = true) && stat.playCount > 0) {
                val existing = artistPlaysMap[art] ?: 0L
                artistPlaysMap[art] = maxOf(existing, stat.playCount)
            }
        }

        allSongs.filter { it.artist.isNotBlank() && !it.artist.equals("<unknown>", ignoreCase = true) }
            .groupBy { it.artist.trim() }
            .entries
            .map { (artistName, songs) ->
                val playCount: Int = (artistPlaysMap[artistName] ?: songs.size.toLong()).toInt()
                val coverSong = songs.firstOrNull { !it.coverUrl.isNullOrEmpty() || it.albumArtUri != null } ?: songs.firstOrNull()
                val coverStr: String? = coverSong?.coverUrl ?: coverSong?.albumArtUri?.toString()
                ArtistItem(
                    name = artistName,
                    playCount = playCount,
                    coverUrl = coverStr,
                    songs = songs
                )
            }
            .sortedByDescending { it.playCount }
    }

    val topGenresList = remember(allSongs) {
        allSongs.groupBy { song ->
            val g = song.genre?.trim()
            if (g.isNullOrEmpty() || g.equals("<unknown>", ignoreCase = true) || g.equals("unknown", ignoreCase = true)) {
                "Desconocido"
            } else {
                g
            }
        }.entries.map { (genreName, songs) ->
            val coverSong = songs.firstOrNull { !it.coverUrl.isNullOrEmpty() || it.albumArtUri != null } ?: songs.firstOrNull()
            val coverStr: String? = coverSong?.coverUrl ?: coverSong?.albumArtUri?.toString()
            GenreItem(
                name = genreName,
                songCount = songs.size,
                coverUrl = coverStr,
                songs = songs
            )
        }.sortedByDescending { it.songCount }
    }

    val recentlyAdded = remember(allSongs) {
        allSongs.sortedByDescending { it.dateAdded }.take(10)
    }

    val topArtistSongs = remember(allSongs, realTopArtistName) {
        allSongs.filter { it.artist.trim().equals(realTopArtistName.trim(), ignoreCase = true) }
    }

    val topGenreStat = viewModel.topGenreStats.firstOrNull()
    val realTopGenreName = remember(topGenreStat, topGenresList) {
        topGenreStat?.id?.replace("GENRE_", "") ?: (topGenresList.firstOrNull()?.name ?: "")
    }

    val topSongStat = viewModel.topSongStats.firstOrNull()
    val totalPlays = remember(viewModel.topSongStats) {
        viewModel.topSongStats.sumOf { it.playCount }
    }

    LaunchedEffect(allSongs) {
        if (allSongs.isNotEmpty() && viewModel.randomResumeArtistNames.isEmpty()) {
            viewModel.updateRandomResumeArtists(allSongs)
        }
    }

    val randomArtistSections = remember(viewModel.randomResumeArtistNames, allSongs) {
        viewModel.randomResumeArtistNames.mapNotNull { artistName ->
            val songs = allSongs.filter { it.artist.trim().equals(artistName.trim(), ignoreCase = true) }
            val albums = songs
                .filter { it.album.isNotBlank() && !it.album.equals("<unknown>", ignoreCase = true) && !it.album.equals("unknown", ignoreCase = true) }
                .groupBy { it.album.trim() }
                .map { (albumName, albumSongs) ->
                    Album(
                        id = albumName.hashCode().toLong(),
                        name = albumName,
                        artist = artistName,
                        albumArtUri = albumSongs.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                        coverUrl = albumSongs.firstOrNull { !it.coverUrl.isNullOrEmpty() }?.coverUrl,
                        songs = albumSongs.sortedBy { it.title }
                    )
                }
                .sortedBy { it.name.lowercase(Locale.getDefault()) }
            if (albums.size > 3) {
                val coverSong = songs.firstOrNull { !it.coverUrl.isNullOrEmpty() || it.albumArtUri != null } ?: songs.firstOrNull()
                val coverUrl = coverSong?.coverUrl ?: coverSong?.albumArtUri?.toString()
                ArtistAlbumsSectionData(
                    artistName = artistName,
                    coverUrl = coverUrl,
                    albums = albums
                )
            } else null
        }.take(3)
    }

    // --- Datos locales para Accesos Directos Fijados (Carpetas, Álbumes, AI Mixes) ---
    val localFolders = remember(allSongs) {
        allSongs.filter { it.path.isNotBlank() }
            .groupBy { File(it.path).parent ?: "" }
            .filterKeys { it.isNotBlank() }
            .map { (parentPath, songs) ->
                val folderName = File(parentPath).name.ifBlank { parentPath }
                LocalFolderEntry(
                    path = parentPath,
                    name = folderName,
                    songs = songs.sortedBy { it.title.lowercase(Locale.getDefault()) }
                )
            }
            .sortedByDescending { it.songs.size }
    }

    val localAlbums = remember(allSongs) {
        allSongs
            .filter {
                it.album.isNotBlank() &&
                    !it.album.equals("<unknown>", ignoreCase = true) &&
                    !it.album.equals("unknown", ignoreCase = true)
            }
            .groupBy { "${it.album.trim()}|||${it.artist.trim()}" }
            .map { (key, albumSongs) ->
                val first = albumSongs.first()
                key to Album(
                    id = key.hashCode().toLong(),
                    name = first.album.trim(),
                    artist = first.artist.trim().ifBlank { sUnknownArtist },
                    albumArtUri = albumSongs.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                    coverUrl = albumSongs.firstOrNull { !it.coverUrl.isNullOrEmpty() }?.coverUrl,
                    songs = albumSongs.sortedBy { it.title.lowercase(Locale.getDefault()) }
                )
            }
            .sortedByDescending { it.second.songs.size }
    }

    val localAiMixes = remember(allSongs, recommendations, recentlyAdded, viewModel.topSongStats, realTopGenreName) {
        buildList {
            if (recommendations.isNotEmpty()) {
                add(
                    LocalAiMixEntry(
                        id = "ai_daily_mix",
                        title = "Mix Diario",
                        subtitle = "Tus artistas top",
                        songs = recommendations
                    )
                )
            }
            val topPlayedSongs = viewModel.topSongStats.mapNotNull { stat ->
                val id = stat.id.removePrefix("SONG_").toLongOrNull()
                allSongs.find { it.id == id }
            }.take(25)
            if (topPlayedSongs.isNotEmpty()) {
                add(
                    LocalAiMixEntry(
                        id = "ai_most_played",
                        title = "Más Escuchadas",
                        subtitle = "En repetición",
                        songs = topPlayedSongs
                    )
                )
            }
            if (realTopGenreName.isNotBlank() && !realTopGenreName.equals("Desconocido", ignoreCase = true)) {
                val genreSongs = allSongs.filter {
                    it.genre?.trim().equals(realTopGenreName, ignoreCase = true)
                }.shuffled().take(25)
                if (genreSongs.isNotEmpty()) {
                    add(
                        LocalAiMixEntry(
                            id = "ai_genre_vibe",
                            title = "Vibe $realTopGenreName",
                            subtitle = "Mix por género",
                            songs = genreSongs
                        )
                    )
                }
            }
            if (recentlyAdded.isNotEmpty()) {
                add(
                    LocalAiMixEntry(
                        id = "ai_fresh_finds",
                        title = "Recién Llegadas",
                        subtitle = "Últimas pistas",
                        songs = recentlyAdded
                    )
                )
            }
            if (allSongs.size >= 5) {
                val playedIds = viewModel.topSongStats.mapNotNull {
                    it.id.removePrefix("SONG_").toLongOrNull()
                }.toSet()
                val rediscover = allSongs.filterNot { it.id in playedIds }.shuffled().take(20)
                    .ifEmpty { allSongs.shuffled().take(20) }
                add(
                    LocalAiMixEntry(
                        id = "ai_rediscover",
                        title = "Redescubrir",
                        subtitle = "Joyas ocultas",
                        songs = rediscover
                    )
                )
            }
        }
    }

    val shortcutCandidates = remember(localFolders, localAlbums, localAiMixes, settingsManager.showAiSection) {
        buildList {
            if (settingsManager.showAiSection) {
                localAiMixes.forEach { mix ->
                    add(
                        HomeShortcutCandidate(
                            shortcut = PinnedShortcut(
                                id = "aimix:${mix.id}",
                                type = PinnedShortcutType.AI_MIX,
                                title = mix.title,
                                subtitle = mix.subtitle,
                                targetKey = mix.id
                            ),
                            songCount = mix.songs.size
                        )
                    )
                }
            }
            localFolders.forEach { folder ->
                add(
                    HomeShortcutCandidate(
                        shortcut = PinnedShortcut(
                            id = "folder:${folder.path}",
                            type = PinnedShortcutType.FOLDER,
                            title = folder.name,
                            subtitle = "Carpeta local",
                            targetKey = folder.path
                        ),
                        songCount = folder.songs.size
                    )
                )
            }
            localAlbums.forEach { (albumKey, album) ->
                add(
                    HomeShortcutCandidate(
                        shortcut = PinnedShortcut(
                            id = "album:$albumKey",
                            type = PinnedShortcutType.ALBUM,
                            title = album.name,
                            subtitle = album.artist,
                            targetKey = albumKey
                        ),
                        songCount = album.songs.size
                    )
                )
            }
        }
    }

    val foldersByPath = remember(localFolders) { localFolders.associateBy { it.path } }
    val albumsByKey = remember(localAlbums) { localAlbums.toMap() }
    val aiMixesById = remember(localAiMixes) { localAiMixes.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 8.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Barra compacta superior: botón "Editar inicio" + fila de accesos fijados
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (homeLayoutConfig.showPinnedRow && homeLayoutConfig.pinnedShortcuts.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Accesos fijados",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Surface(
                    onClick = { showHomeEditor = true },
                    shape = RoundedCornerShape(percent = 50),
                    color = if (hasBlurBackground) {
                        if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.24f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasBlurBackground) Color.White.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier.bounceClick(0.95f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Editar inicio",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (homeLayoutConfig.showPinnedRow && homeLayoutConfig.pinnedShortcuts.isNotEmpty()) {
                PinnedShortcutsRow(
                    shortcuts = homeLayoutConfig.pinnedShortcuts,
                    foldersByPath = foldersByPath,
                    albumsByKey = albumsByKey,
                    aiMixesById = aiMixesById,
                    hasBlurBackground = hasBlurBackground,
                    isDarkTheme = isDarkTheme,
                    onShortcutClick = { pin ->
                        when (pin.type) {
                            PinnedShortcutType.FOLDER -> {
                                val folder = foldersByPath[pin.targetKey]
                                if (folder != null && folder.songs.isNotEmpty()) {
                                    if (onFolderClick != null) {
                                        onFolderClick(folder.path, folder.songs)
                                    } else {
                                        onSongClick(folder.songs.first(), folder.songs)
                                    }
                                }
                            }
                            PinnedShortcutType.ALBUM -> {
                                val album = albumsByKey[pin.targetKey]
                                if (album != null) {
                                    onAlbumClick(album)
                                }
                            }
                            PinnedShortcutType.AI_MIX -> {
                                val mix = aiMixesById[pin.targetKey]
                                if (mix != null && mix.songs.isNotEmpty()) {
                                    onSongClick(mix.songs.first(), mix.songs)
                                }
                            }
                        }
                    },
                    onLongPressEdit = { showHomeEditor = true }
                )
            }
        }

        // Renderizado dinámico y ordenado según HomeLayoutConfig
        homeLayoutConfig.visibleSections.forEach { sectionItem ->
            when (sectionItem.type) {
                HomeSectionType.HERO -> {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + slideInVertically { it / 2 }
                    ) {
                        HeroSection(
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            topArtist = realTopArtistName,
                            topArtistSongs = topArtistSongs,
                            topSong = topSong,
                            topSongPlayCount = topSongStat?.playCount ?: 0L,
                            topGenre = realTopGenreName,
                            totalPlays = totalPlays,
                            onArtistClick = onArtistClick,
                            onSongClick = { song -> onSongClick(song, allSongs) },
                            hasBlurBackground = hasBlurBackground,
                            isDarkTheme = isDarkTheme,
                            useCustomControlsColor = useCustomControlsColor,
                            controlsColorPalette = controlsColorPalette,
                            playbackProgress = playbackProgress,
                            onContinueListening = onExpandPlayer,
                            onPlayToggle = onPlayToggle
                        )
                    }
                }

                HomeSectionType.WRAPPED_BANNER -> {
                    FilledTonalButton(
                        onClick = { showWrapped = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text("Ver mi Wrapped")
                    }
                }

                HomeSectionType.RECOMMENDATIONS -> {
                    if (recommendations.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 2 }
                        ) {
                            if (sectionItem.layoutMode == HomeSectionLayoutMode.GRID) {
                                HomeSongsGridSection(
                                    title = stringResource(R.string.resume_recommendations),
                                    songs = recommendations.take(6),
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    onSongClick = { song -> onSongClick(song, allSongs) }
                                )
                            } else {
                                RecommendationSection(
                                    title = stringResource(R.string.resume_recommendations),
                                    songs = recommendations,
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    useCustomControlsColor = useCustomControlsColor,
                                    controlsColorPalette = controlsColorPalette,
                                    onSongClick = { song -> onSongClick(song, allSongs) }
                                )
                            }
                        }
                    }
                }

                HomeSectionType.ARTIST_ALBUMS -> {
                    if (randomArtistSections.isNotEmpty()) {
                        randomArtistSections.forEach { section ->
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn() + slideInVertically { it / 2 }
                            ) {
                                if (sectionItem.layoutMode == HomeSectionLayoutMode.GRID) {
                                    HomeArtistAlbumsGridSection(
                                        section = section,
                                        hasBlurBackground = hasBlurBackground,
                                        isDarkTheme = isDarkTheme,
                                        onArtistClick = onArtistClick,
                                        onAlbumClick = onAlbumClick
                                    )
                                } else {
                                    ArtistAlbumsSection(
                                        section = section,
                                        currentSong = currentSong,
                                        hasBlurBackground = hasBlurBackground,
                                        onArtistClick = onArtistClick,
                                        onAlbumClick = onAlbumClick
                                    )
                                }
                            }
                        }
                    }
                }

                HomeSectionType.PLAYLISTS -> {
                    if (topPlaylists.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 2 }
                        ) {
                            PlaylistGridSection(
                                viewModel = viewModel,
                                playlists = topPlaylists,
                                hasBlurBackground = hasBlurBackground,
                                onPlaylistClick = onPlaylistClick
                            )
                        }
                    }
                }

                HomeSectionType.TOP_ARTISTS -> {
                    if (topArtistsList.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 2 }
                        ) {
                            if (sectionItem.layoutMode == HomeSectionLayoutMode.GRID) {
                                HomeArtistsGridSection(
                                    artists = topArtistsList.take(6),
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    onArtistClick = onArtistClick
                                )
                            } else {
                                TopArtistsSection(
                                    artists = topArtistsList,
                                    hasBlurBackground = hasBlurBackground,
                                    onArtistClick = onArtistClick
                                )
                            }
                        }
                    }
                }

                HomeSectionType.TOP_GENRES -> {
                    if (topGenresList.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 2 }
                        ) {
                            if (sectionItem.layoutMode == HomeSectionLayoutMode.GRID) {
                                HomeGenresGridSection(
                                    genres = topGenresList.take(6),
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    onGenreClick = onGenreClick
                                )
                            } else {
                                TopGenresSection(
                                    genres = topGenresList,
                                    hasBlurBackground = hasBlurBackground,
                                    onGenreClick = onGenreClick
                                )
                            }
                        }
                    }
                }

                HomeSectionType.RECENTLY_ADDED -> {
                    if (recentlyAdded.isNotEmpty()) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 2 }
                        ) {
                            if (sectionItem.layoutMode == HomeSectionLayoutMode.GRID) {
                                HomeSongsGridSection(
                                    title = "Añadido recientemente",
                                    songs = recentlyAdded.take(6),
                                    hasBlurBackground = hasBlurBackground,
                                    isDarkTheme = isDarkTheme,
                                    onSongClick = { song -> onSongClick(song, allSongs) }
                                )
                            } else {
                                RecentlyAddedSection(
                                    songs = recentlyAdded,
                                    hasBlurBackground = hasBlurBackground,
                                    onSongClick = { song -> onSongClick(song, allSongs) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    com.demonlab.lune.stats.WrappedSheetHost(
        visible = showWrapped,
        onDismiss = { showWrapped = false }
    )

    HomeEditorSheet(
        visible = showHomeEditor,
        config = homeLayoutConfig,
        shortcutCandidates = shortcutCandidates,
        currentSong = currentSong,
        hasBlurBackground = hasBlurBackground,
        isDarkTheme = isDarkTheme,
        onDismiss = { showHomeEditor = false },
        onMoveSection = { from, to -> settingsManager.moveHomeSection(from, to) },
        onToggleSectionVisibility = { type -> settingsManager.toggleHomeSectionVisibility(type) },
        onChangeSectionLayoutMode = { type, mode -> settingsManager.setHomeSectionLayoutMode(type, mode) },
        onToggleShowPinnedRow = { show ->
            settingsManager.saveHomeLayoutConfig(homeLayoutConfig.copy(showPinnedRow = show))
        },
        onTogglePinnedShortcut = { shortcut -> settingsManager.togglePinnedShortcut(shortcut) },
        onRemovePinnedShortcut = { id -> settingsManager.removePinnedShortcut(id) },
        onReset = { settingsManager.resetHomeLayoutConfig() }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedShortcutsRow(
    shortcuts: List<PinnedShortcut>,
    foldersByPath: Map<String, LocalFolderEntry>,
    albumsByKey: Map<String, Album>,
    aiMixesById: Map<String, LocalAiMixEntry>,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onShortcutClick: (PinnedShortcut) -> Unit,
    onLongPressEdit: () -> Unit
) {
    val cardColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val textColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(items = shortcuts, key = { it.id }) { pin ->
            val coverUri = remember(pin, foldersByPath, albumsByKey, aiMixesById) {
                when (pin.type) {
                    PinnedShortcutType.ALBUM -> {
                        val album = albumsByKey[pin.targetKey]
                        album?.albumArtUri?.toString() ?: album?.coverUrl
                    }
                    PinnedShortcutType.FOLDER -> {
                        val song = foldersByPath[pin.targetKey]?.songs?.firstOrNull {
                            it.albumArtUri != null || !it.coverUrl.isNullOrEmpty()
                        }
                        song?.albumArtUri?.toString() ?: song?.coverUrl
                    }
                    PinnedShortcutType.AI_MIX -> {
                        val song = aiMixesById[pin.targetKey]?.songs?.firstOrNull {
                            it.albumArtUri != null || !it.coverUrl.isNullOrEmpty()
                        }
                        song?.albumArtUri?.toString() ?: song?.coverUrl
                    }
                }
            }
            val coverBitmap = rememberLocalCoverBitmap(coverUri)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardColor,
                border = BorderStroke(
                    1.dp,
                    if (hasBlurBackground) Color.White.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .widthIn(min = 152.dp, max = 210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .combinedClickable(
                        onClick = { onShortcutClick(pin) },
                        onLongClick = onLongPressEdit
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasBlurBackground) Color.White.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        if (coverBitmap != null) {
                            Image(
                                bitmap = coverBitmap,
                                contentDescription = pin.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = pin.type.toIcon(),
                                    contentDescription = null,
                                    tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pin.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pin.subtitle.ifBlank { pin.type.displayName },
                            style = MaterialTheme.typography.labelSmall,
                            color = subColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGridHeader(
    title: String,
    hasBlurBackground: Boolean,
    trailingActionLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingActionLabel != null && onTrailingClick != null) {
            TextButton(
                onClick = onTrailingClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = trailingActionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HomeSongsGridSection(
    title: String,
    songs: List<Song>,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onSongClick: (Song) -> Unit
) {
    val cardColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeGridHeader(title = title, hasBlurBackground = hasBlurBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            songs.chunked(2).forEach { rowSongs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowSongs.forEach { song ->
                        val bitmap = rememberLocalCoverBitmap(song.albumArtUri?.toString() ?: song.coverUrl)
                        Surface(
                            onClick = { onSongClick(song) },
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(0.97f)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = song.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (rowSongs.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeArtistAlbumsGridSection(
    section: ArtistAlbumsSectionData,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit
) {
    val cardColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeGridHeader(
            title = section.artistName,
            hasBlurBackground = hasBlurBackground,
            trailingActionLabel = "Ver artista",
            onTrailingClick = { onArtistClick(section.artistName) }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            section.albums.take(4).chunked(2).forEach { rowAlbums ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowAlbums.forEach { album ->
                        val bitmap = rememberLocalCoverBitmap(album.albumArtUri?.toString() ?: album.coverUrl)
                        Surface(
                            onClick = { onAlbumClick(album) },
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(0.97f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                ) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = album.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Album,
                                                contentDescription = null,
                                                tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${album.songs.size} pistas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (rowAlbums.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeArtistsGridSection(
    artists: List<ArtistItem>,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onArtistClick: (String) -> Unit
) {
    val cardColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeGridHeader(title = "Artistas destacados", hasBlurBackground = hasBlurBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            artists.chunked(3).forEach { rowArtists ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowArtists.forEach { artist ->
                        val bitmap = rememberLocalCoverBitmap(artist.coverUrl)
                        Surface(
                            onClick = { onArtistClick(artist.name) },
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(0.96f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(58.dp)
                                ) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = artist.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${artist.songs.size} pistas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    repeat(3 - rowArtists.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGenresGridSection(
    genres: List<GenreItem>,
    hasBlurBackground: Boolean,
    isDarkTheme: Boolean,
    onGenreClick: (String) -> Unit
) {
    val cardColor = if (hasBlurBackground) {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val textColor = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (hasBlurBackground) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeGridHeader(title = "Géneros destacados", hasBlurBackground = hasBlurBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            genres.chunked(2).forEach { rowGenres ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowGenres.forEach { genre ->
                        Surface(
                            onClick = { onGenreClick(genre.name) },
                            shape = RoundedCornerShape(18.dp),
                            color = cardColor,
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(0.97f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (hasBlurBackground) Color.White.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Category,
                                            contentDescription = null,
                                            tint = if (hasBlurBackground) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = genre.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${genre.songCount} pistas",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    if (rowGenres.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLocalCoverBitmap(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = if (uriString.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(uriString)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    var sample = 1
                    while (maxDim / sample > 256) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    return state
}

@Composable
@Deprecated(
    "Use HomeScreen instead",
    ReplaceWith("HomeScreen(viewModel, allSongs, allPlaylists, bottomPadding, currentSong, isPlaying, playbackProgress, hasBlurBackground, isDarkTheme, useCustomControlsColor, controlsColorPalette, onSongClick, onPlaylistClick, onArtistClick, onAlbumClick, onGenreClick, onExpandPlayer, onPlayToggle)")
)
fun ResumeScreen(
    viewModel: MusicViewModel,
    allSongs: List<Song>,
    allPlaylists: List<Playlist>,
    bottomPadding: Dp,
    currentSong: Song?,
    isPlaying: Boolean,
    playbackProgress: Float = 0f,
    hasBlurBackground: Boolean = false,
    isDarkTheme: Boolean = false,
    useCustomControlsColor: Boolean = false,
    controlsColorPalette: Int = 0,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (Album) -> Unit = {},
    onGenreClick: (String) -> Unit,
    onExpandPlayer: () -> Unit,
    onPlayToggle: () -> Unit,
) = HomeScreen(
    viewModel = viewModel,
    allSongs = allSongs,
    allPlaylists = allPlaylists,
    bottomPadding = bottomPadding,
    currentSong = currentSong,
    isPlaying = isPlaying,
    playbackProgress = playbackProgress,
    hasBlurBackground = hasBlurBackground,
    isDarkTheme = isDarkTheme,
    useCustomControlsColor = useCustomControlsColor,
    controlsColorPalette = controlsColorPalette,
    onSongClick = onSongClick,
    onPlaylistClick = onPlaylistClick,
    onArtistClick = onArtistClick,
    onAlbumClick = onAlbumClick,
    onGenreClick = onGenreClick,
    onExpandPlayer = onExpandPlayer,
    onPlayToggle = onPlayToggle
)
