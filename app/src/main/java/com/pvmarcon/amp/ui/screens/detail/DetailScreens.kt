package com.pvmarcon.amp.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.components.AudioQualityBadge
import com.pvmarcon.amp.ui.components.TrackRow
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular
import kotlinx.coroutines.launch

@Composable
fun AlbumDetailScreen(
    albumId: String,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: AlbumDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(albumId) {
        viewModel.load(albumId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    var songForPlaylistPicker by remember { mutableStateOf<Song?>(null) }

    val showMessage: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = AmpColors.Canvas,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = contentBottomPadding)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary,
                    shape = AmpRadii.MediumShape
                )
            }
        }
    ) { innerPadding ->
        val album = uiState.album
        when {
            uiState.isLoading -> {
                DetailLoadingState(
                    onBack = onBack,
                    backTestTag = "album_detail_back",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            uiState.errorMessage != null || album == null -> {
                DetailErrorState(
                    message = uiState.errorMessage ?: stringResource(R.string.cat_detail_album_not_found),
                    onBack = onBack,
                    onRetry = { viewModel.load(albumId, forceRefresh = true) },
                    backTestTag = "album_detail_back",
                    retryTestTag = "album_detail_retry",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                val heroAmbientTop = remember(album.coverArtId, dynamicColors.ambientTop) {
                    if (album.coverArtId?.startsWith("demo-cover-") == true) {
                        DynamicAlbumThemeExtractor.paletteForDemoCover(album.coverArtId).ambientTop
                    } else {
                        dynamicColors.ambientTop
                    }
                }
                val primaryQuality = album.songs.firstOrNull()?.quality
                val totalMinutes = (album.durationSeconds / 60).coerceAtLeast(1)
                val count = album.songs.size.takeIf { it > 0 } ?: album.songCount
                val trackCountLabel = if (count == 1) {
                    stringResource(R.string.cat_count_track_one)
                } else {
                    stringResource(R.string.cat_count_track_many, count)
                }
                val durationLabel = stringResource(R.string.cat_duration_minutes, totalMinutes)
                val metadataLine = buildList {
                    album.year?.takeIf { it > 0 }?.let { add(it.toString()) }
                    album.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                    add(trackCountLabel)
                    add(durationLabel)
                }.joinToString(" · ")

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AmpColors.Canvas)
                        .testTag("album_detail_list"),
                    contentPadding = PaddingValues(bottom = contentBottomPadding + AmpSpacing.Xl)
                ) {
                    item(key = "album_hero", contentType = "album_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                heroAmbientTop,
                                                AmpColors.Canvas
                                            )
                                        )
                                    )
                                }
                                .statusBarsPadding()
                                .padding(horizontal = AmpSpacing.Md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DetailTopBar(
                                onBack = onBack,
                                backTestTag = "album_detail_back"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

                            ArtworkImage(
                                coverArtId = album.coverArtId,
                                coverArtUrl = viewModel.buildCoverArtUrl(album.coverArtId, sizePx = 1000),
                                contentDescription = stringResource(R.string.cat_a11y_album_cover, album.title),
                                cornerRadius = AmpRadii.Medium,
                                modifier = Modifier
                                    .size(228.dp)
                                    .shadow(elevation = 20.dp, shape = AmpRadii.MediumShape)
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Lg))

                            Text(
                                text = album.title,
                                style = AmpTextStyles.Title1,
                                color = AmpColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xxs))

                            val artistId = album.artistId
                            val openArtistLabel = stringResource(R.string.cat_a11y_open_artist, album.artist)
                            Text(
                                text = album.artist,
                                style = AmpTextStyles.Callout.copy(fontWeight = FontWeight.Medium),
                                color = dynamicColors.accent,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(AmpRadii.SmallShape)
                                    .then(
                                        if (!artistId.isNullOrBlank()) {
                                            Modifier.clickable(
                                                role = Role.Button,
                                                onClickLabel = openArtistLabel,
                                                onClick = { onArtistClick(artistId) }
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = AmpSpacing.Xs, vertical = AmpSpacing.Xxs)
                                    .testTag("album_detail_artist")
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xxs))

                            Text(
                                text = metadataLine,
                                style = AmpTextStyles.Footnote.tabular(),
                                color = AmpColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )

                            if (primaryQuality != null) {
                                Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                                AudioQualityBadge(
                                    quality = primaryQuality,
                                    compact = false
                                )
                            }

                            Spacer(modifier = Modifier.height(AmpSpacing.Lg))

                            DetailActionBar(
                                onPlay = viewModel::playAll,
                                onShuffle = viewModel::shufflePlay,
                                onDownloadClick = { viewModel.downloadOrRemoveAlbum(showMessage) },
                                playEnabled = album.songs.isNotEmpty(),
                                isDownloaded = uiState.allDownloaded,
                                isDownloading = uiState.isDownloading,
                                downloadDescription = stringResource(
                                    if (uiState.allDownloaded) {
                                        R.string.cat_detail_remove_album_download
                                    } else {
                                        R.string.cat_detail_download_album
                                    }
                                ),
                                testTagPrefix = "album_detail"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Md))
                        }
                    }

                    itemsIndexed(
                        items = album.songs,
                        key = { _, song -> song.id },
                        contentType = { _, _ -> "track_row" }
                    ) { index, song ->
                        val isCurrent = playbackState.currentSong?.id == song.id
                        val showArtistSubtitle = !song.artist.equals(album.artist, ignoreCase = true)

                        TrackRow(
                            song = song,
                            onClick = { viewModel.playTrack(index) },
                            isCurrentTrack = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            showArtwork = false,
                            showTrackNumber = true,
                            showSubtitle = showArtistSubtitle,
                            accentColor = dynamicColors.accent,
                            onToggleStar = { viewModel.toggleTrackStar(song) },
                            onMoreClick = { selectedSongForMenu = song },
                            testTagPrefix = "album_track"
                        )
                        if (index < album.songs.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 56.dp, end = AmpSpacing.Md),
                                thickness = 0.5.dp,
                                color = AmpColors.Hairline
                            )
                        }
                    }
                }
            }
        }
    }

    selectedSongForMenu?.let { song ->
        val isDownloaded = song.id in uiState.downloadedSongIds ||
            song.downloadStatus == DownloadStatus.DOWNLOADED
        val stationCreatedMsg = stringResource(R.string.cat_detail_station_created, song.title)
        TrackActionSheet(
            song = song,
            isDownloaded = isDownloaded,
            onDismiss = { selectedSongForMenu = null },
            onPlayNext = {
                viewModel.playNext(song)
                selectedSongForMenu = null
            },
            onAddToQueue = {
                viewModel.addToQueue(song)
                selectedSongForMenu = null
            },
            onStartInstantMix = {
                viewModel.startInstantMix(song)
                selectedSongForMenu = null
                showMessage(stationCreatedMsg)
            },
            onAddToPlaylist = {
                selectedSongForMenu = null
                songForPlaylistPicker = song
            },
            onToggleDownload = {
                selectedSongForMenu = null
                viewModel.toggleSongDownload(song, showMessage)
            }
        )
    }

    songForPlaylistPicker?.let { song ->
        PlaylistPickerSheet(
            song = song,
            playlists = uiState.availablePlaylists,
            onDismiss = { songForPlaylistPicker = null },
            onSelectPlaylist = { playlist ->
                songForPlaylistPicker = null
                viewModel.addSongToPlaylist(playlist, song, showMessage)
            }
        )
    }
}

@Composable
fun ArtistDetailScreen(
    artistId: String,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: ArtistDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(artistId) {
        viewModel.load(artistId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
    ) {
        val artist = uiState.artist
        when {
            uiState.isLoading -> {
                DetailLoadingState(
                    onBack = onBack,
                    backTestTag = "artist_detail_back"
                )
            }

            uiState.errorMessage != null || artist == null -> {
                DetailErrorState(
                    message = uiState.errorMessage ?: stringResource(R.string.cat_detail_artist_not_found),
                    onBack = onBack,
                    onRetry = { viewModel.load(artistId, forceRefresh = true) },
                    backTestTag = "artist_detail_back",
                    retryTestTag = "artist_detail_retry"
                )
            }

            else -> {
                val heroAmbientTop = remember(artist.coverArtId, dynamicColors.ambientTop) {
                    if (artist.coverArtId?.startsWith("demo-cover-") == true) {
                        DynamicAlbumThemeExtractor.paletteForDemoCover(artist.coverArtId).ambientTop
                    } else {
                        dynamicColors.ambientTop
                    }
                }
                val albumCount = artist.albums.size.takeIf { it > 0 } ?: artist.albumCount
                val albumCountLabel = if (albumCount == 1) {
                    stringResource(R.string.cat_count_album_one)
                } else {
                    stringResource(R.string.cat_count_album_many, albumCount)
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("artist_detail_grid"),
                    contentPadding = PaddingValues(
                        start = AmpSpacing.Md,
                        end = AmpSpacing.Md,
                        bottom = contentBottomPadding + AmpSpacing.Xl
                    ),
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
                ) {
                    item(
                        key = "artist_hero",
                        contentType = "artist_hero",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(heroAmbientTop, AmpColors.Canvas)
                                        )
                                    )
                                }
                                .statusBarsPadding(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DetailTopBar(
                                onBack = onBack,
                                backTestTag = "artist_detail_back"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

                            ArtworkImage(
                                coverArtId = artist.coverArtId,
                                coverArtUrl = viewModel.buildCoverArtUrl(artist.coverArtId, sizePx = 600),
                                contentDescription = stringResource(R.string.cat_a11y_artist_photo, artist.name),
                                isCircular = true,
                                modifier = Modifier.size(144.dp)
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Md))

                            Text(
                                text = artist.name,
                                style = AmpTextStyles.Title1,
                                color = AmpColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xxs))

                            Text(
                                text = albumCountLabel,
                                style = AmpTextStyles.Footnote.tabular(),
                                color = AmpColors.TextSecondary
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xl))

                            Text(
                                text = stringResource(R.string.cat_detail_artist_albums_section),
                                style = AmpTextStyles.Title2,
                                color = AmpColors.TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = AmpSpacing.Xs)
                            )
                        }
                    }

                    if (artist.albums.isEmpty()) {
                        item(
                            key = "artist_empty_albums",
                            contentType = "empty_state",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = stringResource(R.string.cat_detail_artist_no_albums),
                                style = AmpTextStyles.Subhead,
                                color = AmpColors.TextSecondary,
                                modifier = Modifier.padding(vertical = AmpSpacing.Lg)
                            )
                        }
                    } else {
                        items(
                            items = artist.albums,
                            key = { it.id },
                            contentType = { "album_card" }
                        ) { album ->
                            AlbumCard(
                                album = album,
                                onClick = { onAlbumClick(album.id) },
                                coverArtUrl = viewModel.buildCoverArtUrl(album.coverArtId, sizePx = 400),
                                artworkSize = null,
                                showYear = true,
                                testTagPrefix = "artist_album"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    onAlbumClick: (String) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(playlistId) {
        viewModel.load(playlistId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var selectedSongForMenu by remember { mutableStateOf<Pair<Int, Song>?>(null) }
    var songForPlaylistPicker by remember { mutableStateOf<Song?>(null) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val showMessage: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = AmpColors.Canvas,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = contentBottomPadding)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary,
                    shape = AmpRadii.MediumShape
                )
            }
        }
    ) { innerPadding ->
        val playlist = uiState.playlist
        when {
            uiState.isLoading -> {
                DetailLoadingState(
                    onBack = onBack,
                    backTestTag = "playlist_detail_back",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            uiState.errorMessage != null || playlist == null -> {
                DetailErrorState(
                    message = uiState.errorMessage ?: stringResource(R.string.cat_detail_playlist_not_found),
                    onBack = onBack,
                    onRetry = { viewModel.load(playlistId, forceRefresh = true) },
                    backTestTag = "playlist_detail_back",
                    retryTestTag = "playlist_detail_retry",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                val heroCoverId = playlist.coverArtId ?: playlist.songs.firstOrNull()?.coverArtId
                val heroAmbientTop = remember(heroCoverId, dynamicColors.ambientTop) {
                    if (heroCoverId?.startsWith("demo-cover-") == true) {
                        DynamicAlbumThemeExtractor.paletteForDemoCover(heroCoverId).ambientTop
                    } else {
                        dynamicColors.ambientTop
                    }
                }
                val totalMinutes = (playlist.durationSeconds / 60).coerceAtLeast(1)
                val count = playlist.songs.size.takeIf { it > 0 } ?: playlist.songCount
                val trackCountLabel = if (count == 1) {
                    stringResource(R.string.cat_count_track_one)
                } else {
                    stringResource(R.string.cat_count_track_many, count)
                }
                val durationLabel = stringResource(R.string.cat_duration_minutes, totalMinutes)
                val metadataLine = "$trackCountLabel · $durationLabel"

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AmpColors.Canvas)
                        .testTag("playlist_detail_list"),
                    contentPadding = PaddingValues(bottom = contentBottomPadding + AmpSpacing.Xl)
                ) {
                    item(key = "playlist_hero", contentType = "playlist_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(heroAmbientTop, AmpColors.Canvas)
                                        )
                                    )
                                }
                                .statusBarsPadding()
                                .padding(horizontal = AmpSpacing.Md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DetailTopBar(
                                onBack = onBack,
                                backTestTag = "playlist_detail_back",
                                trailingContent = if (!playlist.isSmart) {
                                    {
                                        Box {
                                            IconButton(
                                                onClick = { showPlaylistMenu = true },
                                                modifier = Modifier
                                                    .size(AmpSpacing.TouchTargetMin)
                                                    .testTag("playlist_detail_more")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = stringResource(R.string.cat_detail_playlist_more_cd),
                                                    tint = AmpColors.TextPrimary
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showPlaylistMenu,
                                                onDismissRequest = { showPlaylistMenu = false },
                                                containerColor = AmpColors.Surface2
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = stringResource(R.string.cat_library_rename_playlist),
                                                            style = AmpTextStyles.Body,
                                                            color = AmpColors.TextPrimary
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Edit,
                                                            contentDescription = null,
                                                            tint = AmpColors.TextPrimary
                                                        )
                                                    },
                                                    onClick = {
                                                        showPlaylistMenu = false
                                                        showRenameDialog = true
                                                    },
                                                    modifier = Modifier.testTag("playlist_detail_rename_action")
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = stringResource(R.string.cat_library_delete_playlist),
                                                            style = AmpTextStyles.Body,
                                                            color = AmpColors.Error
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = AmpColors.Error
                                                        )
                                                    },
                                                    onClick = {
                                                        showPlaylistMenu = false
                                                        showDeleteDialog = true
                                                    },
                                                    modifier = Modifier.testTag("playlist_detail_delete_action")
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    null
                                }
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

                            ArtworkImage(
                                coverArtId = heroCoverId,
                                coverArtUrl = viewModel.buildCoverArtUrl(heroCoverId, sizePx = 1000),
                                contentDescription = stringResource(R.string.cat_a11y_playlist_cover, playlist.name),
                                cornerRadius = AmpRadii.Medium,
                                modifier = Modifier
                                    .size(216.dp)
                                    .shadow(elevation = 18.dp, shape = AmpRadii.MediumShape)
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Lg))

                            if (playlist.isSmart) {
                                Row(
                                    modifier = Modifier
                                        .clip(AmpRadii.PillShape)
                                        .background(dynamicColors.accent.copy(alpha = 0.16f))
                                        .border(
                                            width = 1.dp,
                                            color = dynamicColors.accent.copy(alpha = 0.32f),
                                            shape = AmpRadii.PillShape
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("playlist_smart_badge"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = dynamicColors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.cat_detail_playlist_smart_badge),
                                        style = AmpTextStyles.Caption2,
                                        color = dynamicColors.accent
                                    )
                                }
                                Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                            }

                            Text(
                                text = playlist.name,
                                style = AmpTextStyles.Title1,
                                color = AmpColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!playlist.comment.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(AmpSpacing.Xxs))
                                Text(
                                    text = playlist.comment,
                                    style = AmpTextStyles.Subhead,
                                    color = AmpColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(AmpSpacing.Xxs))

                            Text(
                                text = metadataLine,
                                style = AmpTextStyles.Footnote.tabular(),
                                color = AmpColors.TextSecondary
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Lg))

                            DetailActionBar(
                                onPlay = viewModel::playAll,
                                onShuffle = viewModel::shufflePlay,
                                onDownloadClick = { viewModel.downloadOrRemovePlaylist(showMessage) },
                                playEnabled = playlist.songs.isNotEmpty(),
                                isDownloaded = uiState.allDownloaded,
                                isDownloading = uiState.isDownloading,
                                downloadDescription = stringResource(
                                    if (uiState.allDownloaded) {
                                        R.string.cat_detail_remove_playlist_download
                                    } else {
                                        R.string.cat_detail_download_playlist
                                    }
                                ),
                                testTagPrefix = "playlist_detail"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Md))
                        }
                    }

                    if (playlist.songs.isEmpty()) {
                        item(key = "playlist_empty", contentType = "empty_state") {
                            Text(
                                text = stringResource(R.string.cat_detail_playlist_empty),
                                style = AmpTextStyles.Subhead,
                                color = AmpColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AmpSpacing.Xl)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = playlist.songs,
                            key = { index, song -> "${song.id}_$index" },
                            contentType = { _, _ -> "track_row" }
                        ) { index, song ->
                            val isCurrent = playbackState.currentSong?.id == song.id
                            TrackRow(
                                song = song,
                                onClick = { viewModel.playTrack(index) },
                                isCurrentTrack = isCurrent,
                                isPlaying = isCurrent && playbackState.isPlaying,
                                showArtwork = true,
                                showTrackNumber = false,
                                showSubtitle = true,
                                coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 200),
                                accentColor = dynamicColors.accent,
                                onToggleStar = { viewModel.toggleTrackStar(song) },
                                onMoreClick = { selectedSongForMenu = index to song },
                                testTagPrefix = "playlist_track"
                            )
                            if (index < playlist.songs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 72.dp, end = AmpSpacing.Md),
                                    thickness = 0.5.dp,
                                    color = AmpColors.Hairline
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentPlaylist = uiState.playlist
    selectedSongForMenu?.let { (index, song) ->
        val isDownloaded = song.id in uiState.downloadedSongIds ||
            song.downloadStatus == DownloadStatus.DOWNLOADED
        val canRemoveFromPlaylist = currentPlaylist != null && !currentPlaylist.isSmart
        val stationCreatedMsg = stringResource(R.string.cat_detail_station_created, song.title)
        TrackActionSheet(
            song = song,
            isDownloaded = isDownloaded,
            onDismiss = { selectedSongForMenu = null },
            onPlayNext = {
                viewModel.playNext(song)
                selectedSongForMenu = null
            },
            onAddToQueue = {
                viewModel.addToQueue(song)
                selectedSongForMenu = null
            },
            onStartInstantMix = {
                viewModel.startInstantMix(song)
                selectedSongForMenu = null
                showMessage(stationCreatedMsg)
            },
            onAddToPlaylist = {
                selectedSongForMenu = null
                songForPlaylistPicker = song
            },
            onGoToAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { albumId ->
                {
                    selectedSongForMenu = null
                    onAlbumClick(albumId)
                }
            },
            onGoToArtist = song.artistId?.takeIf { it.isNotBlank() }?.let { artistId ->
                {
                    selectedSongForMenu = null
                    onArtistClick(artistId)
                }
            },
            onToggleDownload = {
                selectedSongForMenu = null
                viewModel.toggleSongDownload(song, showMessage)
            },
            onRemoveFromPlaylist = if (canRemoveFromPlaylist) {
                {
                    selectedSongForMenu = null
                    viewModel.removeSongFromPlaylist(index, showMessage)
                }
            } else {
                null
            }
        )
    }

    songForPlaylistPicker?.let { song ->
        PlaylistPickerSheet(
            song = song,
            playlists = uiState.availablePlaylists.filter { it.id != playlistId },
            onDismiss = { songForPlaylistPicker = null },
            onSelectPlaylist = { targetPlaylist ->
                songForPlaylistPicker = null
                viewModel.addSongToPlaylist(targetPlaylist, song, showMessage)
            }
        )
    }

    if (showRenameDialog && currentPlaylist != null) {
        RenamePlaylistDialog(
            currentName = currentPlaylist.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false
                viewModel.renamePlaylist(newName, showMessage)
            }
        )
    }

    if (showDeleteDialog && currentPlaylist != null) {
        DeletePlaylistDialog(
            playlistName = currentPlaylist.name,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                viewModel.deletePlaylist(onDeleted = onBack, onMessage = showMessage)
            }
        )
    }
}

@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    backTestTag: String,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AmpSpacing.Xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(AmpSpacing.TouchTargetMin)
                .testTag(backTestTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cat_action_back),
                tint = AmpColors.TextPrimary
            )
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
private fun DetailActionBar(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadClick: () -> Unit,
    playEnabled: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    downloadDescription: String,
    testTagPrefix: String
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onPlay,
            enabled = playEnabled,
            shape = AmpRadii.MediumShape,
            contentPadding = PaddingValues(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs),
            colors = ButtonDefaults.buttonColors(
                containerColor = dynamicColors.accent,
                contentColor = dynamicColors.onAccent,
                disabledContainerColor = AmpColors.Surface2,
                disabledContentColor = AmpColors.TextTertiary
            ),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .testTag("${testTagPrefix}_play")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.cat_action_play),
                style = AmpTextStyles.Headline,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onShuffle,
            enabled = playEnabled,
            shape = AmpRadii.MediumShape,
            contentPadding = PaddingValues(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                disabledContainerColor = AmpColors.Surface1,
                disabledContentColor = AmpColors.TextTertiary
            ),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .testTag("${testTagPrefix}_shuffle")
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.cat_action_shuffle),
                style = AmpTextStyles.Headline,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onDownloadClick,
            enabled = playEnabled && !isDownloading,
            modifier = Modifier
                .size(AmpSpacing.TouchTargetMin)
                .clip(AmpRadii.MediumShape)
                .background(if (isDownloaded) dynamicColors.accent.copy(alpha = 0.16f) else AmpColors.Surface2)
                .testTag("${testTagPrefix}_download_button")
        ) {
            when {
                isDownloading -> {
                    CircularProgressIndicator(
                        color = dynamicColors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }

                isDownloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = downloadDescription,
                        tint = dynamicColors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = downloadDescription,
                        tint = if (playEnabled) AmpColors.TextPrimary else AmpColors.TextTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailLoadingState(
    onBack: () -> Unit,
    backTestTag: String,
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .padding(horizontal = AmpSpacing.Md)
    ) {
        DetailTopBar(onBack = onBack, backTestTag = backTestTag)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = dynamicColors.accent)
        }
    }
}

@Composable
private fun DetailErrorState(
    message: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    backTestTag: String,
    retryTestTag: String,
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .padding(horizontal = AmpSpacing.Md)
    ) {
        DetailTopBar(onBack = onBack, backTestTag = backTestTag)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = AmpSpacing.Lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = message,
                style = AmpTextStyles.Body,
                color = AmpColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AmpSpacing.Md))
            Button(
                onClick = onRetry,
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = dynamicColors.accent,
                    contentColor = dynamicColors.onAccent
                ),
                modifier = Modifier
                    .height(AmpSpacing.TouchTargetMin)
                    .testTag(retryTestTag)
            ) {
                Text(
                    text = stringResource(R.string.cat_action_retry),
                    style = AmpTextStyles.Headline
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackActionSheet(
    song: Song,
    isDownloaded: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartInstantMix: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Lg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
            ) {
                Text(
                    text = song.title,
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${song.artist} · ${song.album}",
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                thickness = 0.5.dp,
                color = AmpColors.Hairline
            )

            TrackSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.cat_action_play_next),
                onClick = onPlayNext,
                testTag = "track_sheet_play_next"
            )
            TrackSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.cat_action_add_to_queue),
                onClick = onAddToQueue,
                testTag = "track_sheet_add_queue"
            )
            TrackSheetActionRow(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.cat_action_start_station),
                onClick = onStartInstantMix,
                testTag = "track_sheet_instant_mix"
            )
            TrackSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.cat_action_add_to_playlist),
                onClick = onAddToPlaylist,
                testTag = "track_sheet_add_playlist"
            )
            if (onGoToAlbum != null) {
                TrackSheetActionRow(
                    icon = Icons.Rounded.Album,
                    label = stringResource(R.string.cat_action_go_to_album),
                    onClick = onGoToAlbum,
                    testTag = "track_sheet_go_to_album"
                )
            }
            if (onGoToArtist != null) {
                TrackSheetActionRow(
                    icon = Icons.Rounded.Person,
                    label = stringResource(R.string.cat_action_go_to_artist),
                    onClick = onGoToArtist,
                    testTag = "track_sheet_go_to_artist"
                )
            }
            TrackSheetActionRow(
                icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                label = stringResource(
                    if (isDownloaded) R.string.cat_action_remove_download else R.string.cat_action_download_track
                ),
                onClick = onToggleDownload,
                testTag = "track_sheet_download"
            )
            if (onRemoveFromPlaylist != null) {
                TrackSheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.cat_action_remove_from_playlist),
                    onClick = onRemoveFromPlaylist,
                    tint = AmpColors.Error,
                    testTag = "track_sheet_remove_from_playlist"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPickerSheet(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Lg)
                .testTag("playlist_picker_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
            ) {
                Text(
                    text = stringResource(R.string.cat_action_add_to_playlist),
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary
                )
                Text(
                    text = "${song.title} · ${song.artist}",
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                thickness = 0.5.dp,
                color = AmpColors.Hairline
            )

            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.cat_detail_no_playlists_available),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Md)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = AmpSpacing.Xxs)
                ) {
                    items(
                        items = playlists,
                        key = { it.id },
                        contentType = { "playlist_picker_item" }
                    ) { playlist ->
                        val trackCountLabel = if (playlist.songCount == 1) {
                            stringResource(R.string.cat_count_track_one)
                        } else {
                            stringResource(R.string.cat_count_track_many, playlist.songCount)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                                .semantics(mergeDescendants = true) {}
                                .clickable(role = Role.Button) { onSelectPlaylist(playlist) }
                                .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
                                .testTag("playlist_picker_item_${playlist.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = AmpColors.TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = AmpTextStyles.Body,
                                    color = AmpColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = trackCountLabel,
                                    style = AmpTextStyles.Footnote.tabular(),
                                    color = AmpColors.TextSecondary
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
private fun RenamePlaylistDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    val dynamicColors = LocalDynamicAlbumColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        titleContentColor = AmpColors.TextPrimary,
        textContentColor = AmpColors.TextPrimary,
        modifier = Modifier.testTag("playlist_rename_dialog"),
        title = {
            Text(
                text = stringResource(R.string.cat_library_rename_playlist),
                style = AmpTextStyles.Headline
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.cat_library_playlist_name_placeholder),
                        color = AmpColors.TextSecondary
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AmpColors.TextPrimary,
                    unfocusedTextColor = AmpColors.TextPrimary,
                    focusedBorderColor = dynamicColors.accent,
                    unfocusedBorderColor = AmpColors.Hairline,
                    cursorColor = dynamicColors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_rename_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank() && name.trim() != currentName,
                modifier = Modifier.testTag("playlist_rename_confirm")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_save),
                    color = if (name.isNotBlank() && name.trim() != currentName) {
                        dynamicColors.accent
                    } else {
                        AmpColors.TextTertiary
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.cat_action_cancel),
                    color = AmpColors.TextSecondary
                )
            }
        }
    )
}

@Composable
private fun DeletePlaylistDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        titleContentColor = AmpColors.TextPrimary,
        textContentColor = AmpColors.TextSecondary,
        modifier = Modifier.testTag("playlist_delete_dialog"),
        title = {
            Text(
                text = stringResource(R.string.cat_library_delete_playlist),
                style = AmpTextStyles.Headline
            )
        },
        text = {
            Text(
                text = stringResource(R.string.cat_library_delete_playlist_confirm_message, playlistName),
                style = AmpTextStyles.Body
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("playlist_delete_confirm")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_delete),
                    color = AmpColors.Error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.cat_action_cancel),
                    color = AmpColors.TextSecondary
                )
            }
        }
    )
}

@Composable
private fun TrackSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = AmpColors.TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Body,
            color = tint
        )
    }
}
