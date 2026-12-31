package com.pvmarcon.amp.ui.screens.library

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.LibraryDiagnosticSeverity
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.AlbumQuickActionsSheet
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.components.TrackRow
import com.pvmarcon.amp.ui.components.formatDurationSeconds
import com.pvmarcon.amp.ui.navigation.LocalTabReselectSignal
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicAlbumColors.current
    val tabReselect = LocalTabReselectSignal.current

    val albumsGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()
    val songsListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
    val downloadedListState = rememberLazyListState()
    val playlistsListState = rememberLazyListState()
    val genresListState = rememberLazyListState()

    LaunchedEffect(tabReselect.tick) {
        if (tabReselect.tick > 0 && tabReselect.route == "library") {
            when (uiState.selectedTab) {
                LibraryTab.ALBUMS -> albumsGridState.animateScrollToItem(0)
                LibraryTab.ARTISTS -> artistsListState.animateScrollToItem(0)
                LibraryTab.SONGS -> songsListState.animateScrollToItem(0)
                LibraryTab.FAVORITES -> favoritesListState.animateScrollToItem(0)
                LibraryTab.DOWNLOADED -> downloadedListState.animateScrollToItem(0)
                LibraryTab.PLAYLISTS -> playlistsListState.animateScrollToItem(0)
                LibraryTab.GENRES -> genresListState.animateScrollToItem(0)
            }
        }
    }

    var selectedSongForSheet by remember { mutableStateOf<Song?>(null) }
    var selectedAlbumForSheet by remember { mutableStateOf<Album?>(null) }
    var songForPlaylistPicker by remember { mutableStateOf<Song?>(null) }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var selectedPlaylistForSheet by remember { mutableStateOf<Playlist?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("library_screen")
    ) {
        // Large Title header + Settings action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AmpSpacing.Md,
                    end = AmpSpacing.Xs,
                    top = AmpSpacing.Sm,
                    bottom = AmpSpacing.Xs
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.cat_library_title),
                style = AmpTextStyles.LargeTitle,
                color = AmpColors.TextPrimary
            )

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("library_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cat_action_settings),
                    tint = AmpColors.TextPrimary
                )
            }
        }

        // Segmented filter chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = AmpSpacing.Sm),
            contentPadding = PaddingValues(horizontal = AmpSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            items(
                items = LibraryTab.entries,
                key = { it.name },
                contentType = { "library_tab_chip" }
            ) { tab ->
                val isSelected = tab == uiState.selectedTab
                LibraryTabChip(
                    label = stringResource(tab.labelRes),
                    isSelected = isSelected,
                    accentColor = palette.accent,
                    onAccentColor = palette.onAccent,
                    onClick = { viewModel.selectTab(tab) },
                    modifier = Modifier.testTag("library_tab_${tab.tagSuffix}")
                )
            }
        }

        val currentTabHasItems = when (uiState.selectedTab) {
            LibraryTab.ALBUMS -> uiState.albums.isNotEmpty()
            LibraryTab.ARTISTS -> uiState.artists.isNotEmpty()
            LibraryTab.SONGS -> uiState.displayedSongs.isNotEmpty()
            LibraryTab.FAVORITES -> uiState.favorites.isNotEmpty()
            LibraryTab.DOWNLOADED -> uiState.downloadedSongs.isNotEmpty()
            LibraryTab.PLAYLISTS -> uiState.playlists.isNotEmpty()
            LibraryTab.GENRES -> uiState.genres.isNotEmpty()
        }

        if (uiState.syncDiagnostic != null && currentTabHasItems) {
            LibraryDiagnosticBanner(
                diagnostic = uiState.syncDiagnostic!!,
                isSyncing = uiState.isSyncing,
                onRetry = viewModel::syncLibrary,
                onDismiss = viewModel::dismissDiagnostic
            )
        }

        when (uiState.selectedTab) {
            LibraryTab.ALBUMS -> AlbumsGridTab(
                albums = uiState.albums,
                gridState = albumsGridState,
                syncDiagnostic = uiState.syncDiagnostic,
                isSyncing = uiState.isSyncing,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onAlbumClick = onAlbumClick,
                onAlbumLongClick = { selectedAlbumForSheet = it },
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.ARTISTS -> ArtistsListTab(
                artists = uiState.artists,
                listState = artistsListState,
                syncDiagnostic = uiState.syncDiagnostic,
                isSyncing = uiState.isSyncing,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onArtistClick = onArtistClick,
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.SONGS -> SongsListTab(
                songs = uiState.displayedSongs,
                listState = songsListState,
                selectedGenre = uiState.selectedGenre,
                syncDiagnostic = uiState.syncDiagnostic,
                isSyncing = uiState.isSyncing,
                currentSongId = uiState.currentSongId,
                isPlaying = uiState.isPlaying,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlayAll = { viewModel.playAllSongs(shuffled = false) },
                onShuffleAll = { viewModel.playAllSongs(shuffled = true) },
                onSongClick = viewModel::playSongAt,
                onToggleStar = viewModel::toggleStar,
                onSwipePlayNext = viewModel::playNext,
                onSwipeAddToQueue = viewModel::addToQueue,
                onMoreClick = { selectedSongForSheet = it },
                onClearGenre = viewModel::clearGenreFilter,
                onSyncClick = viewModel::syncLibrary,
                emptyTitle = stringResource(R.string.cat_library_empty_songs_title),
                emptySubtitle = stringResource(R.string.cat_library_empty_songs_subtitle),
                listTestTag = "library_songs_list",
                rowTestTagPrefix = "library_song",
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.FAVORITES -> SongsListTab(
                songs = uiState.favorites,
                listState = favoritesListState,
                selectedGenre = null,
                syncDiagnostic = null,
                isSyncing = uiState.isSyncing,
                currentSongId = uiState.currentSongId,
                isPlaying = uiState.isPlaying,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlayAll = { viewModel.playSongList(uiState.favorites, shuffled = false) },
                onShuffleAll = { viewModel.playSongList(uiState.favorites, shuffled = true) },
                onSongClick = { index -> viewModel.playSongList(uiState.favorites, startIndex = index) },
                onToggleStar = viewModel::toggleStar,
                onSwipePlayNext = viewModel::playNext,
                onSwipeAddToQueue = viewModel::addToQueue,
                onMoreClick = { selectedSongForSheet = it },
                onClearGenre = {},
                onSyncClick = null,
                emptyTitle = stringResource(R.string.cat_library_empty_favorites_title),
                emptySubtitle = stringResource(R.string.cat_library_empty_favorites_subtitle),
                listTestTag = "library_favorites_list",
                rowTestTagPrefix = "library_favorite",
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.DOWNLOADED -> SongsListTab(
                songs = uiState.downloadedSongs,
                listState = downloadedListState,
                selectedGenre = null,
                syncDiagnostic = null,
                isSyncing = uiState.isSyncing,
                currentSongId = uiState.currentSongId,
                isPlaying = uiState.isPlaying,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlayAll = { viewModel.playSongList(uiState.downloadedSongs, shuffled = false) },
                onShuffleAll = { viewModel.playSongList(uiState.downloadedSongs, shuffled = true) },
                onSongClick = { index -> viewModel.playSongList(uiState.downloadedSongs, startIndex = index) },
                onToggleStar = viewModel::toggleStar,
                onSwipePlayNext = viewModel::playNext,
                onSwipeAddToQueue = viewModel::addToQueue,
                onMoreClick = { selectedSongForSheet = it },
                onClearGenre = {},
                onSyncClick = null,
                emptyTitle = stringResource(R.string.cat_library_empty_downloaded_title),
                emptySubtitle = stringResource(R.string.cat_library_empty_downloaded_subtitle),
                listTestTag = "library_downloaded_list",
                rowTestTagPrefix = "library_downloaded",
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.PLAYLISTS -> PlaylistsListTab(
                playlists = uiState.playlists,
                listState = playlistsListState,
                syncDiagnostic = uiState.syncDiagnostic,
                isSyncing = uiState.isSyncing,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlaylistClick = onPlaylistClick,
                onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                onPlaylistMoreClick = { selectedPlaylistForSheet = it },
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.GENRES -> GenresListTab(
                genres = uiState.genres,
                listState = genresListState,
                syncDiagnostic = uiState.syncDiagnostic,
                isSyncing = uiState.isSyncing,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                onGenreClick = viewModel::filterByGenre,
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )
        }
    }

    // Album quick actions bottom sheet (on AlbumCard long-press)
    selectedAlbumForSheet?.let { album ->
        AlbumQuickActionsSheet(
            album = album,
            coverArtUrl = viewModel.coverArtUrl(album.coverArtId),
            onDismiss = { selectedAlbumForSheet = null },
            onPlay = {
                viewModel.playAlbum(album.id, shuffle = false)
                selectedAlbumForSheet = null
            },
            onShuffle = {
                viewModel.playAlbum(album.id, shuffle = true)
                selectedAlbumForSheet = null
            },
            onAddToQueue = {
                viewModel.addAlbumToQueue(album.id)
                selectedAlbumForSheet = null
            },
            onDownload = {
                viewModel.downloadAlbum(album.id)
                selectedAlbumForSheet = null
            },
            onOpenAlbum = {
                selectedAlbumForSheet = null
                onAlbumClick(album.id)
            }
        )
    }

    // Song actions bottom sheet
    selectedSongForSheet?.let { song ->
        SongActionsBottomSheet(
            song = song,
            coverArtUrl = viewModel.coverArtUrl(song.coverArtId),
            onDismiss = { selectedSongForSheet = null },
            onPlayNext = {
                viewModel.playNext(song)
                selectedSongForSheet = null
            },
            onAddToQueue = {
                viewModel.addToQueue(song)
                selectedSongForSheet = null
            },
            onStartInstantMix = {
                viewModel.startInstantMix(song)
                selectedSongForSheet = null
            },
            onAddToPlaylist = {
                selectedSongForSheet = null
                songForPlaylistPicker = song
            },
            onGoToAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { albumId ->
                {
                    selectedSongForSheet = null
                    onAlbumClick(albumId)
                }
            },
            onGoToArtist = song.artistId?.takeIf { it.isNotBlank() }?.let { artistId ->
                {
                    selectedSongForSheet = null
                    onArtistClick(artistId)
                }
            },
            onToggleDownload = {
                val isOfflineOrPending = song.downloadStatus == DownloadStatus.DOWNLOADED ||
                    song.downloadStatus == DownloadStatus.DOWNLOADING ||
                    song.downloadStatus == DownloadStatus.QUEUED
                if (isOfflineOrPending) {
                    viewModel.removeDownload(song)
                } else {
                    viewModel.downloadSong(song)
                }
                selectedSongForSheet = null
            }
        )
    }

    // Playlist picker modal sheet for "Adicionar à playlist"
    songForPlaylistPicker?.let { song ->
        val editablePlaylists = remember(uiState.playlists) {
            uiState.playlists.filter { !it.isSmart }
        }
        PlaylistPickerBottomSheet(
            song = song,
            playlists = editablePlaylists,
            coverArtUrlProvider = viewModel::coverArtUrl,
            onDismiss = { songForPlaylistPicker = null },
            onSelectPlaylist = { playlist ->
                viewModel.addSongToPlaylist(playlist.id, song.id)
                songForPlaylistPicker = null
            },
            onCreatePlaylist = {
                songForPlaylistPicker = null
                showCreatePlaylistDialog = true
            }
        )
    }

    // Create playlist dialog
    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.cat_library_new_playlist),
            initialName = "",
            confirmLabel = stringResource(R.string.cat_action_create),
            inputTestTag = "library_create_playlist_input",
            confirmTestTag = "library_create_playlist_confirm",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    // Playlist options sheet (Rename / Delete)
    selectedPlaylistForSheet?.let { playlist ->
        ModalBottomSheet(
            onDismissRequest = { selectedPlaylistForSheet = null },
            containerColor = AmpColors.Surface1,
            contentColor = AmpColors.TextPrimary,
            shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = AmpSpacing.Md)
            ) {
                Text(
                    text = playlist.name,
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
                )
                HorizontalDivider(color = AmpColors.Hairline)

                SheetActionRow(
                    icon = Icons.Rounded.Edit,
                    label = stringResource(R.string.cat_action_rename),
                    onClick = {
                        selectedPlaylistForSheet = null
                        playlistToRename = playlist
                    },
                    testTag = "library_playlist_action_rename"
                )
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.cat_action_delete),
                    tint = AmpColors.Error,
                    onClick = {
                        selectedPlaylistForSheet = null
                        playlistToDelete = playlist
                    },
                    testTag = "library_playlist_action_delete"
                )
            }
        }
    }

    // Rename playlist dialog
    playlistToRename?.let { playlist ->
        PlaylistNameDialog(
            title = stringResource(R.string.cat_library_rename_playlist),
            initialName = playlist.name,
            confirmLabel = stringResource(R.string.cat_action_save),
            inputTestTag = "library_rename_playlist_input",
            confirmTestTag = "library_rename_playlist_confirm",
            onDismiss = { playlistToRename = null },
            onConfirm = { newName ->
                viewModel.renamePlaylist(playlist.id, newName)
                playlistToRename = null
            }
        )
    }

    // Delete playlist confirmation dialog
    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = AmpColors.Surface1,
            titleContentColor = AmpColors.TextPrimary,
            textContentColor = AmpColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.cat_library_delete_playlist),
                    style = AmpTextStyles.Headline
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.cat_library_delete_playlist_confirm_message, playlist.name),
                    style = AmpTextStyles.Subhead
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlaylist(playlist.id)
                        playlistToDelete = null
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .testTag("library_delete_playlist_confirm")
                ) {
                    Text(
                        text = stringResource(R.string.cat_action_delete),
                        style = AmpTextStyles.Headline,
                        color = AmpColors.Error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { playlistToDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                ) {
                    Text(
                        text = stringResource(R.string.cat_action_cancel),
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongActionsBottomSheet(
    song: Song,
    coverArtUrl: String?,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartInstantMix: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null
) {
    val isOfflineOrPending = song.downloadStatus == DownloadStatus.DOWNLOADED ||
        song.downloadStatus == DownloadStatus.DOWNLOADING ||
        song.downloadStatus == DownloadStatus.QUEUED

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Md)
                .testTag("library_song_actions_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                ArtworkImage(
                    coverArtId = song.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = null,
                    cornerRadius = AmpRadii.Small,
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = AmpTextStyles.Headline,
                        color = AmpColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = AmpColors.Hairline)

            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = stringResource(R.string.cat_action_play_next),
                onClick = onPlayNext,
                testTag = "library_song_action_play_next"
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.cat_action_add_to_queue),
                onClick = onAddToQueue,
                testTag = "library_song_action_add_queue"
            )
            SheetActionRow(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.cat_action_start_station),
                onClick = onStartInstantMix,
                testTag = "library_song_action_instant_mix"
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.cat_action_add_to_playlist),
                onClick = onAddToPlaylist,
                testTag = "library_song_action_add_playlist"
            )
            if (onGoToAlbum != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Album,
                    label = stringResource(R.string.cat_action_go_to_album),
                    onClick = onGoToAlbum,
                    testTag = "library_song_action_go_to_album"
                )
            }
            if (onGoToArtist != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Person,
                    label = stringResource(R.string.cat_action_go_to_artist),
                    onClick = onGoToArtist,
                    testTag = "library_song_action_go_to_artist"
                )
            }
            SheetActionRow(
                icon = if (isOfflineOrPending) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                label = stringResource(
                    if (isOfflineOrPending) R.string.cat_action_remove_download else R.string.cat_action_download_track
                ),
                tint = if (isOfflineOrPending) AmpColors.Error else AmpColors.TextPrimary,
                onClick = onToggleDownload,
                testTag = "library_song_action_download"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistPickerBottomSheet(
    song: Song,
    playlists: List<Playlist>,
    coverArtUrlProvider: (String?) -> String?,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Md)
                .testTag("library_playlist_picker_sheet")
        ) {
            Text(
                text = stringResource(R.string.cat_action_add_to_playlist),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
            )
            Text(
                text = song.title,
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = 2.dp)
            )
            Spacer(modifier = Modifier.height(AmpSpacing.Xs))
            HorizontalDivider(color = AmpColors.Hairline)

            if (playlists.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AmpSpacing.Lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    Text(
                        text = stringResource(R.string.cat_library_no_editable_playlists),
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onCreatePlaylist,
                        shape = AmpRadii.MediumShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmpColors.Surface2,
                            contentColor = AmpColors.TextPrimary
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.cat_library_new_playlist),
                            style = AmpTextStyles.Headline
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = AmpSpacing.Xs)
                ) {
                    items(
                        items = playlists,
                        key = { it.id },
                        contentType = { "playlist_picker_row" }
                    ) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                                .clickable(role = Role.Button) { onSelectPlaylist(playlist) }
                                .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
                                .testTag("library_playlist_picker_${playlist.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                        ) {
                            ArtworkImage(
                                coverArtId = playlist.coverArtId,
                                coverArtUrl = coverArtUrlProvider(playlist.coverArtId),
                                contentDescription = null,
                                cornerRadius = AmpRadii.Small,
                                modifier = Modifier.size(40.dp)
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
                                    text = if (playlist.songCount == 1) {
                                        stringResource(R.string.cat_count_track_one)
                                    } else {
                                        stringResource(R.string.cat_count_track_many, playlist.songCount)
                                    },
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
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = AmpColors.TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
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

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    inputTestTag: String,
    confirmTestTag: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AmpColors.TextPrimary,
        unfocusedTextColor = AmpColors.TextPrimary,
        focusedContainerColor = AmpColors.Canvas.copy(alpha = 0.4f),
        unfocusedContainerColor = AmpColors.Canvas.copy(alpha = 0.4f),
        cursorColor = AmpColors.TextPrimary,
        focusedBorderColor = AmpColors.TextSecondary,
        unfocusedBorderColor = AmpColors.Hairline,
        focusedPlaceholderColor = AmpColors.TextTertiary,
        unfocusedPlaceholderColor = AmpColors.TextTertiary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        titleContentColor = AmpColors.TextPrimary,
        textContentColor = AmpColors.TextPrimary,
        title = {
            Text(text = title, style = AmpTextStyles.Headline)
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = AmpTextStyles.Body,
                placeholder = {
                    Text(
                        text = stringResource(R.string.cat_library_playlist_name_placeholder),
                        style = AmpTextStyles.Body
                    )
                },
                shape = AmpRadii.SmallShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTestTag)
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag(confirmTestTag)
            ) {
                Text(
                    text = confirmLabel,
                    style = AmpTextStyles.Headline,
                    color = if (name.isNotBlank()) AmpColors.TextPrimary else AmpColors.TextTertiary
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            ) {
                Text(
                    text = stringResource(R.string.cat_action_cancel),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    )
}

@Composable
private fun LibraryTabChip(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.PillShape)
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(AmpRadii.PillShape)
                .background(if (isSelected) accentColor else AmpColors.Surface1)
                .border(
                    width = 1.dp,
                    color = if (isSelected) Color.Transparent else AmpColors.Hairline,
                    shape = AmpRadii.PillShape
                )
                .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = AmpTextStyles.Subhead.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isSelected) onAccentColor else AmpColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AlbumsGridTab(
    albums: List<Album>,
    gridState: LazyGridState,
    syncDiagnostic: LibrarySyncDiagnostic?,
    isSyncing: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    coverArtUrlProvider: (String?) -> String?,
    onAlbumClick: (String) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    if (albums.isEmpty()) {
        LibraryEmptyState(
            title = syncDiagnostic?.title ?: stringResource(R.string.cat_library_empty_albums_title),
            subtitle = syncDiagnostic?.message
                ?: stringResource(R.string.cat_library_empty_albums_subtitle),
            contentBottomPadding = contentBottomPadding,
            actionLabel = stringResource(R.string.cat_action_refresh),
            onActionClick = onSyncClick,
            actionEnabled = !isSyncing,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            severity = syncDiagnostic?.severity
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_albums_grid"),
        contentPadding = PaddingValues(
            start = AmpSpacing.Md,
            end = AmpSpacing.Md,
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        ),
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Lg)
    ) {
        items(
            items = albums,
            key = { it.id },
            contentType = { "album_card" }
        ) { album ->
            AlbumCard(
                album = album,
                coverArtUrl = coverArtUrlProvider(album.coverArtId),
                onClick = { onAlbumClick(album.id) },
                onLongClick = { onAlbumLongClick(album) },
                artworkSize = null,
                showYear = true,
                testTagPrefix = "library_album"
            )
        }
    }
}

@Composable
private fun ArtistsListTab(
    artists: List<Artist>,
    listState: LazyListState,
    syncDiagnostic: LibrarySyncDiagnostic?,
    isSyncing: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    coverArtUrlProvider: (String?) -> String?,
    onArtistClick: (String) -> Unit,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    if (artists.isEmpty()) {
        LibraryEmptyState(
            title = syncDiagnostic?.title ?: stringResource(R.string.cat_library_empty_artists_title),
            subtitle = syncDiagnostic?.message
                ?: stringResource(R.string.cat_library_empty_artists_subtitle),
            contentBottomPadding = contentBottomPadding,
            actionLabel = stringResource(R.string.cat_action_refresh),
            onActionClick = onSyncClick,
            actionEnabled = !isSyncing,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            severity = syncDiagnostic?.severity
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_artists_list"),
        contentPadding = PaddingValues(
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        items(
            items = artists,
            key = { it.id },
            contentType = { "artist_row" }
        ) { artist ->
            ArtistRow(
                artist = artist,
                coverArtUrl = coverArtUrlProvider(artist.coverArtId),
                onClick = { onArtistClick(artist.id) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = AmpSpacing.Md),
                color = AmpColors.Hairline
            )
        }
    }
}

@Composable
private fun ArtistRow(
    artist: Artist,
    coverArtUrl: String?,
    onClick: () -> Unit
) {
    val albumsLabel = if (artist.albumCount == 1) {
        stringResource(R.string.cat_count_album_one)
    } else {
        stringResource(R.string.cat_count_album_many, artist.albumCount)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cat_a11y_open_artist, artist.name),
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .testTag("library_artist_${artist.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        ArtworkImage(
            coverArtId = artist.coverArtId,
            coverArtUrl = coverArtUrl,
            contentDescription = null,
            isCircular = true,
            modifier = Modifier.size(48.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = artist.name,
                style = AmpTextStyles.Body,
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = albumsLabel,
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                maxLines = 1
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SongsListTab(
    songs: List<Song>,
    listState: LazyListState,
    selectedGenre: String?,
    syncDiagnostic: LibrarySyncDiagnostic?,
    isSyncing: Boolean,
    currentSongId: String?,
    isPlaying: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    coverArtUrlProvider: (String?) -> String?,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Int) -> Unit,
    onToggleStar: (Song) -> Unit,
    onSwipePlayNext: (Song) -> Unit,
    onSwipeAddToQueue: (Song) -> Unit,
    onMoreClick: (Song) -> Unit,
    onClearGenre: () -> Unit,
    onSyncClick: (() -> Unit)?,
    emptyTitle: String,
    emptySubtitle: String,
    listTestTag: String,
    rowTestTagPrefix: String,
    contentBottomPadding: Dp
) {
    if (songs.isEmpty()) {
        if (selectedGenre != null) {
            LibraryEmptyState(
                title = stringResource(R.string.cat_library_empty_genre_songs_title, selectedGenre),
                subtitle = stringResource(R.string.cat_library_empty_genre_songs_subtitle),
                contentBottomPadding = contentBottomPadding,
                actionLabel = stringResource(R.string.cat_library_clear_filter),
                onActionClick = onClearGenre,
                accentColor = accentColor,
                onAccentColor = onAccentColor
            )
        } else {
            LibraryEmptyState(
                title = syncDiagnostic?.title ?: emptyTitle,
                subtitle = syncDiagnostic?.message ?: emptySubtitle,
                contentBottomPadding = contentBottomPadding,
                actionLabel = if (onSyncClick != null) stringResource(R.string.cat_action_refresh) else null,
                onActionClick = onSyncClick,
                actionEnabled = !isSyncing,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                severity = syncDiagnostic?.severity
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(listTestTag),
        contentPadding = PaddingValues(
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        if (selectedGenre != null) {
            item(
                key = "songs_genre_filter",
                contentType = "genre_filter_banner"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.cat_library_genre_filter_label, selectedGenre),
                        style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor
                    )
                    IconButton(
                        onClick = onClearGenre,
                        modifier = Modifier
                            .size(AmpSpacing.TouchTargetMin)
                            .testTag("library_clear_genre_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cat_library_clear_genre_filter_cd),
                            tint = AmpColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Quick Play & Shuffle actions
        item(
            key = "songs_quick_actions",
            contentType = "quick_actions_header"
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                Text(
                    text = if (songs.size == 1) {
                        stringResource(R.string.cat_count_song_one)
                    } else {
                        stringResource(R.string.cat_count_song_many, songs.size)
                    },
                    style = AmpTextStyles.Footnote.tabular(),
                    color = AmpColors.TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    Button(
                        onClick = onPlayAll,
                        shape = AmpRadii.MediumShape,
                        contentPadding = PaddingValues(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                            .testTag("library_songs_play_button")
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

                    OutlinedButton(
                        onClick = onShuffleAll,
                        shape = AmpRadii.MediumShape,
                        contentPadding = PaddingValues(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs),
                        border = BorderStroke(1.dp, AmpColors.Hairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AmpColors.Surface2,
                            contentColor = AmpColors.TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                            .testTag("library_songs_shuffle_button")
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
                }
            }
        }

        itemsIndexed(
            items = songs,
            key = { _, song -> song.id },
            contentType = { _, _ -> "track_row" }
        ) { index, song ->
            TrackRow(
                song = song,
                onClick = { onSongClick(index) },
                isCurrentTrack = song.id == currentSongId,
                isPlaying = isPlaying,
                showArtwork = true,
                showTrackNumber = false,
                showSubtitle = true,
                showQualityBadge = true,
                coverArtUrl = coverArtUrlProvider(song.coverArtId),
                accentColor = accentColor,
                onToggleStar = { onToggleStar(song) },
                onMoreClick = { onMoreClick(song) },
                onSwipePlayNext = { onSwipePlayNext(song) },
                onSwipeAddToQueue = { onSwipeAddToQueue(song) },
                testTagPrefix = rowTestTagPrefix
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 72.dp, end = AmpSpacing.Md),
                color = AmpColors.Hairline
            )
        }
    }
}

@Composable
private fun PlaylistsListTab(
    playlists: List<Playlist>,
    listState: LazyListState,
    syncDiagnostic: LibrarySyncDiagnostic?,
    isSyncing: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    coverArtUrlProvider: (String?) -> String?,
    onPlaylistClick: (String) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onPlaylistMoreClick: (Playlist) -> Unit,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    if (playlists.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CreatePlaylistHeaderButton(
                onClick = onCreatePlaylistClick,
                accentColor = accentColor,
                onAccentColor = onAccentColor
            )
            LibraryEmptyState(
                title = syncDiagnostic?.title ?: stringResource(R.string.cat_library_empty_playlists_title),
                subtitle = syncDiagnostic?.message
                    ?: stringResource(R.string.cat_library_empty_playlists_subtitle),
                contentBottomPadding = contentBottomPadding,
                actionLabel = stringResource(R.string.cat_action_refresh),
                onActionClick = onSyncClick,
                actionEnabled = !isSyncing,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                severity = syncDiagnostic?.severity
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_playlists_list"),
        contentPadding = PaddingValues(
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        item(
            key = "playlists_create_button",
            contentType = "create_playlist_header"
        ) {
            CreatePlaylistHeaderButton(
                onClick = onCreatePlaylistClick,
                accentColor = accentColor,
                onAccentColor = onAccentColor
            )
        }

        items(
            items = playlists,
            key = { it.id },
            contentType = { "playlist_row" }
        ) { playlist ->
            PlaylistRow(
                playlist = playlist,
                coverArtUrl = coverArtUrlProvider(playlist.coverArtId),
                onClick = { onPlaylistClick(playlist.id) },
                onMoreClick = if (!playlist.isSmart) {
                    { onPlaylistMoreClick(playlist) }
                } else {
                    null
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp, end = AmpSpacing.Md),
                color = AmpColors.Hairline
            )
        }
    }
}

@Composable
private fun CreatePlaylistHeaderButton(
    onClick: () -> Unit,
    accentColor: Color,
    onAccentColor: Color
) {
    Button(
        onClick = onClick,
        shape = AmpRadii.MediumShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = onAccentColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .testTag("library_create_playlist_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.cat_library_new_playlist),
            style = AmpTextStyles.Headline
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    coverArtUrl: String?,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)?
) {
    val tracksLabel = if (playlist.songCount == 1) {
        stringResource(R.string.cat_count_track_one)
    } else {
        stringResource(R.string.cat_count_track_many, playlist.songCount)
    }
    val metaText = if (playlist.durationSeconds > 0) {
        "$tracksLabel · ${formatDurationSeconds(playlist.durationSeconds)}"
    } else {
        tracksLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cat_a11y_open_playlist, playlist.name),
                onClick = onClick
            )
            .padding(
                start = AmpSpacing.Md,
                end = if (onMoreClick != null) AmpSpacing.Xs else AmpSpacing.Md,
                top = AmpSpacing.Xs,
                bottom = AmpSpacing.Xs
            )
            .testTag("library_playlist_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        ArtworkImage(
            coverArtId = playlist.coverArtId,
            coverArtUrl = coverArtUrl,
            contentDescription = null,
            cornerRadius = AmpRadii.Small,
            modifier = Modifier.size(52.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = playlist.name,
                style = AmpTextStyles.Body,
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metaText,
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("library_playlist_${playlist.id}_more")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cat_library_playlist_more_cd, playlist.name),
                    tint = AmpColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = AmpColors.TextTertiary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GenresListTab(
    genres: List<Genre>,
    listState: LazyListState,
    syncDiagnostic: LibrarySyncDiagnostic?,
    isSyncing: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onGenreClick: (String) -> Unit,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    if (genres.isEmpty()) {
        LibraryEmptyState(
            title = syncDiagnostic?.title ?: stringResource(R.string.cat_library_empty_genres_title),
            subtitle = syncDiagnostic?.message
                ?: stringResource(R.string.cat_library_empty_genres_subtitle),
            contentBottomPadding = contentBottomPadding,
            actionLabel = stringResource(R.string.cat_action_refresh),
            onActionClick = onSyncClick,
            actionEnabled = !isSyncing,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            severity = syncDiagnostic?.severity
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_genres_list"),
        contentPadding = PaddingValues(
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        items(
            items = genres,
            key = { it.name },
            contentType = { "genre_row" }
        ) { genre ->
            GenreRow(
                genre = genre,
                onClick = { onGenreClick(genre.name) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AmpSpacing.Md),
                color = AmpColors.Hairline
            )
        }
    }
}

@Composable
private fun GenreRow(
    genre: Genre,
    onClick: () -> Unit
) {
    val albumsText = if (genre.albumCount == 1) {
        stringResource(R.string.cat_count_album_one)
    } else {
        stringResource(R.string.cat_count_album_many, genre.albumCount)
    }
    val songsText = if (genre.songCount == 1) {
        stringResource(R.string.cat_count_song_one)
    } else {
        stringResource(R.string.cat_count_song_many, genre.songCount)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TrackRowMinHeight)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cat_library_filter_genre_cd, genre.name),
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            .testTag("library_genre_${genre.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(AmpRadii.SmallShape)
                .background(AmpColors.Surface1),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tag,
                contentDescription = null,
                tint = AmpColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = genre.name,
                style = AmpTextStyles.Body,
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$albumsText · $songsText",
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                maxLines = 1
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LibraryDiagnosticBanner(
    diagnostic: LibrarySyncDiagnostic,
    isSyncing: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderColor = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning.copy(alpha = 0.45f)
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error.copy(alpha = 0.45f)
        LibraryDiagnosticSeverity.INFO -> AmpColors.Hairline
    }
    val iconVector = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber
        LibraryDiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline
        LibraryDiagnosticSeverity.INFO -> Icons.Rounded.Info
    }
    val iconTint = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error
        LibraryDiagnosticSeverity.INFO -> AmpColors.TextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, borderColor, AmpRadii.MediumShape)
            .padding(
                start = AmpSpacing.Md,
                end = AmpSpacing.Md,
                top = AmpSpacing.Sm,
                bottom = AmpSpacing.Xxs
            )
            .testTag("library_diagnostic_banner"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = diagnostic.title,
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary
            )
        }
        Text(
            text = diagnostic.message,
            style = AmpTextStyles.Footnote,
            color = AmpColors.TextSecondary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRetry,
                enabled = !isSyncing,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("library_diagnostic_retry_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_refresh),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.DefaultAccentLight
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("library_diagnostic_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_dismiss),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    title: String,
    subtitle: String,
    contentBottomPadding: Dp,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    accentColor: Color = AmpColors.DefaultAccent,
    onAccentColor: Color = AmpColors.TextPrimary,
    severity: LibraryDiagnosticSeverity? = null
) {
    val iconVector = when (severity) {
        LibraryDiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber
        LibraryDiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline
        LibraryDiagnosticSeverity.INFO -> Icons.Rounded.Info
        null -> Icons.Rounded.LibraryMusic
    }
    val iconTint = when (severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error
        LibraryDiagnosticSeverity.INFO -> AmpColors.TextSecondary
        null -> AmpColors.TextTertiary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = AmpSpacing.Xl,
                end = AmpSpacing.Xl,
                bottom = contentBottomPadding + AmpSpacing.Xl
            )
            .testTag("library_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = title,
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = subtitle,
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(AmpSpacing.Lg))
            Button(
                onClick = onActionClick,
                enabled = actionEnabled,
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("library_empty_action_button")
            ) {
                Text(
                    text = actionLabel,
                    style = AmpTextStyles.Headline
                )
            }
        }
    }
}
