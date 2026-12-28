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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

private const val OFFLINE_PHASE3_MESSAGE =
    "Downloads offline serão disponibilizados na próxima fase"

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

    val showOfflineNotice: () -> Unit = {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(OFFLINE_PHASE3_MESSAGE)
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
                    message = uiState.errorMessage ?: "Álbum não encontrado.",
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
                val metadataLine = buildList {
                    album.year?.takeIf { it > 0 }?.let { add(it.toString()) }
                    album.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                    val count = album.songs.size.takeIf { it > 0 } ?: album.songCount
                    add(if (count == 1) "1 faixa" else "$count faixas")
                    add("$totalMinutes min")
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
                                coverArtUrl = viewModel.buildCoverArtUrl(album.coverArtId, sizePx = 800),
                                contentDescription = "Capa de ${album.title}",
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
                                                onClickLabel = "Abrir artista ${album.artist}",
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
                                onDownloadClick = showOfflineNotice,
                                playEnabled = album.songs.isNotEmpty(),
                                downloadDescription = "Baixar álbum",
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
        TrackActionSheet(
            song = song,
            onDismiss = { selectedSongForMenu = null },
            onPlayNext = {
                viewModel.playNext(song)
                selectedSongForMenu = null
            },
            onAddToQueue = {
                viewModel.addToQueue(song)
                selectedSongForMenu = null
            },
            onDownload = {
                selectedSongForMenu = null
                showOfflineNotice()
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
                    message = uiState.errorMessage ?: "Artista não encontrado.",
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
                val albumCountLabel = if (albumCount == 1) "1 álbum" else "$albumCount álbuns"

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
                                contentDescription = "Foto de ${artist.name}",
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
                                text = "Álbuns",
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
                                text = "Nenhum álbum encontrado para este artista.",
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
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }

    val showOfflineNotice: () -> Unit = {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(OFFLINE_PHASE3_MESSAGE)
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
                    message = uiState.errorMessage ?: "Playlist não encontrada.",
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
                val metadataLine = "${if (count == 1) "1 faixa" else "$count faixas"} · $totalMinutes min"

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
                                backTestTag = "playlist_detail_back"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

                            ArtworkImage(
                                coverArtId = heroCoverId,
                                coverArtUrl = viewModel.buildCoverArtUrl(heroCoverId, sizePx = 800),
                                contentDescription = "Capa da playlist ${playlist.name}",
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
                                        text = "Playlist inteligente",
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
                                onDownloadClick = showOfflineNotice,
                                playEnabled = playlist.songs.isNotEmpty(),
                                downloadDescription = "Baixar playlist",
                                testTagPrefix = "playlist_detail"
                            )

                            Spacer(modifier = Modifier.height(AmpSpacing.Md))
                        }
                    }

                    if (playlist.songs.isEmpty()) {
                        item(key = "playlist_empty", contentType = "empty_state") {
                            Text(
                                text = "Esta playlist ainda não possui faixas.",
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
                                onMoreClick = { selectedSongForMenu = song },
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

    selectedSongForMenu?.let { song ->
        TrackActionSheet(
            song = song,
            onDismiss = { selectedSongForMenu = null },
            onPlayNext = {
                viewModel.playNext(song)
                selectedSongForMenu = null
            },
            onAddToQueue = {
                viewModel.addToQueue(song)
                selectedSongForMenu = null
            },
            onDownload = {
                selectedSongForMenu = null
                showOfflineNotice()
            }
        )
    }
}

@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    backTestTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AmpSpacing.Xxs),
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
                contentDescription = "Voltar",
                tint = AmpColors.TextPrimary
            )
        }
    }
}

@Composable
private fun DetailActionBar(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadClick: () -> Unit,
    playEnabled: Boolean,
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
            colors = ButtonDefaults.buttonColors(
                containerColor = dynamicColors.accent,
                contentColor = dynamicColors.onAccent,
                disabledContainerColor = AmpColors.Surface2,
                disabledContentColor = AmpColors.TextTertiary
            ),
            modifier = Modifier
                .weight(1f)
                .height(AmpSpacing.TouchTargetMin)
                .testTag("${testTagPrefix}_play")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Tocar", style = AmpTextStyles.Headline)
        }

        Button(
            onClick = onShuffle,
            enabled = playEnabled,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                disabledContainerColor = AmpColors.Surface1,
                disabledContentColor = AmpColors.TextTertiary
            ),
            modifier = Modifier
                .weight(1f)
                .height(AmpSpacing.TouchTargetMin)
                .testTag("${testTagPrefix}_shuffle")
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Aleatório", style = AmpTextStyles.Headline)
        }

        // Phase 3 extensibility slot: offline download action
        IconButton(
            onClick = onDownloadClick,
            modifier = Modifier
                .size(AmpSpacing.TouchTargetMin)
                .clip(AmpRadii.MediumShape)
                .background(AmpColors.Surface2)
                .testTag("${testTagPrefix}_download")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = downloadDescription,
                tint = AmpColors.TextPrimary,
                modifier = Modifier.size(22.dp)
            )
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
                Text(text = "Tentar novamente", style = AmpTextStyles.Headline)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackActionSheet(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit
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
                label = "Tocar a seguir",
                onClick = onPlayNext,
                testTag = "track_sheet_play_next"
            )
            TrackSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = "Adicionar à fila",
                onClick = onAddToQueue,
                testTag = "track_sheet_add_queue"
            )
            TrackSheetActionRow(
                icon = Icons.Rounded.Download,
                label = "Baixar faixa",
                onClick = onDownload,
                testTag = "track_sheet_download"
            )
        }
    }
}

@Composable
private fun TrackSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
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
            tint = AmpColors.TextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Body,
            color = AmpColors.TextPrimary
        )
    }
}
