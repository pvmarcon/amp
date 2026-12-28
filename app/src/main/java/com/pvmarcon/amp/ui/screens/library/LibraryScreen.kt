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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.components.TrackRow
import com.pvmarcon.amp.ui.components.formatDurationSeconds
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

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
                text = "Biblioteca",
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
                    contentDescription = "Ajustes",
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
                    label = tab.label,
                    isSelected = isSelected,
                    accentColor = palette.accent,
                    onAccentColor = palette.onAccent,
                    onClick = { viewModel.selectTab(tab) },
                    modifier = Modifier.testTag("library_tab_${tab.tagSuffix}")
                )
            }
        }

        when (uiState.selectedTab) {
            LibraryTab.ALBUMS -> AlbumsGridTab(
                albums = uiState.albums,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onAlbumClick = onAlbumClick,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.ARTISTS -> ArtistsListTab(
                artists = uiState.artists,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onArtistClick = onArtistClick,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.SONGS -> SongsListTab(
                songs = uiState.displayedSongs,
                selectedGenre = uiState.selectedGenre,
                currentSongId = uiState.currentSongId,
                isPlaying = uiState.isPlaying,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlayAll = { viewModel.playAllSongs(shuffled = false) },
                onShuffleAll = { viewModel.playAllSongs(shuffled = true) },
                onSongClick = viewModel::playSongAt,
                onToggleStar = viewModel::toggleStar,
                onClearGenre = viewModel::clearGenreFilter,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.PLAYLISTS -> PlaylistsListTab(
                playlists = uiState.playlists,
                coverArtUrlProvider = viewModel::coverArtUrl,
                onPlaylistClick = onPlaylistClick,
                contentBottomPadding = contentBottomPadding
            )

            LibraryTab.GENRES -> GenresListTab(
                genres = uiState.genres,
                onGenreClick = viewModel::filterByGenre,
                contentBottomPadding = contentBottomPadding
            )
        }
    }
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
    coverArtUrlProvider: (String?) -> String?,
    onAlbumClick: (String) -> Unit,
    contentBottomPadding: Dp
) {
    if (albums.isEmpty()) {
        LibraryEmptyState(
            title = "Nenhum álbum encontrado",
            subtitle = "Sincronize sua biblioteca na aba Início para carregar seus álbuns.",
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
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
    coverArtUrlProvider: (String?) -> String?,
    onArtistClick: (String) -> Unit,
    contentBottomPadding: Dp
) {
    if (artists.isEmpty()) {
        LibraryEmptyState(
            title = "Nenhum artista encontrado",
            subtitle = "Seus artistas aparecerão aqui após a sincronização.",
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    LazyColumn(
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
        "1 álbum"
    } else {
        "${artist.albumCount} álbuns"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = "Abrir artista ${artist.name}",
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
    selectedGenre: String?,
    currentSongId: String?,
    isPlaying: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    coverArtUrlProvider: (String?) -> String?,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Int) -> Unit,
    onToggleStar: (Song) -> Unit,
    onClearGenre: () -> Unit,
    contentBottomPadding: Dp
) {
    if (songs.isEmpty()) {
        LibraryEmptyState(
            title = if (selectedGenre != null) {
                "Nenhuma música em \"$selectedGenre\""
            } else {
                "Nenhuma música encontrada"
            },
            subtitle = if (selectedGenre != null) {
                "Limpe o filtro de gênero para ver todas as faixas."
            } else {
                "Sincronize sua biblioteca para ouvir suas faixas."
            },
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_songs_list"),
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
                        text = "Gênero: $selectedGenre",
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
                            contentDescription = "Limpar filtro de gênero",
                            tint = AmpColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Quick Tocar & Aleatório actions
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
                    text = if (songs.size == 1) "1 música" else "${songs.size} músicas",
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
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Tocar",
                            style = AmpTextStyles.Headline
                        )
                    }

                    OutlinedButton(
                        onClick = onShuffleAll,
                        shape = AmpRadii.MediumShape,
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
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Aleatório",
                            style = AmpTextStyles.Headline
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
                testTagPrefix = "library_song"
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
    coverArtUrlProvider: (String?) -> String?,
    onPlaylistClick: (String) -> Unit,
    contentBottomPadding: Dp
) {
    if (playlists.isEmpty()) {
        LibraryEmptyState(
            title = "Nenhuma playlist encontrada",
            subtitle = "Suas playlists do Navidrome aparecerão aqui.",
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_playlists_list"),
        contentPadding = PaddingValues(
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        items(
            items = playlists,
            key = { it.id },
            contentType = { "playlist_row" }
        ) { playlist ->
            PlaylistRow(
                playlist = playlist,
                coverArtUrl = coverArtUrlProvider(playlist.coverArtId),
                onClick = { onPlaylistClick(playlist.id) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp, end = AmpSpacing.Md),
                color = AmpColors.Hairline
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    coverArtUrl: String?,
    onClick: () -> Unit
) {
    val tracksLabel = if (playlist.songCount == 1) {
        "1 faixa"
    } else {
        "${playlist.songCount} faixas"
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
                onClickLabel = "Abrir playlist ${playlist.name}",
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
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

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GenresListTab(
    genres: List<Genre>,
    onGenreClick: (String) -> Unit,
    contentBottomPadding: Dp
) {
    if (genres.isEmpty()) {
        LibraryEmptyState(
            title = "Nenhum gênero encontrado",
            subtitle = "Os gêneros musicais da sua biblioteca aparecerão aqui.",
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    LazyColumn(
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
    val albumsText = if (genre.albumCount == 1) "1 álbum" else "${genre.albumCount} álbuns"
    val songsText = if (genre.songCount == 1) "1 música" else "${genre.songCount} músicas"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TrackRowMinHeight)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = "Filtrar músicas de ${genre.name}",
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
private fun LibraryEmptyState(
    title: String,
    subtitle: String,
    contentBottomPadding: Dp
) {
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
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = title,
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = subtitle,
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary
        )
    }
}
