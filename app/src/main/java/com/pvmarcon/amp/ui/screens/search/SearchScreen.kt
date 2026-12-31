package com.pvmarcon.amp.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.AlbumQuickActionsSheet
import com.pvmarcon.amp.ui.components.TrackRow
import com.pvmarcon.amp.ui.navigation.AmpRoutes
import com.pvmarcon.amp.ui.navigation.LocalTabReselectSignal
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

@Composable
fun SearchScreen(
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicAlbumColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val errorMessage = uiState.errorMessage
    val resultsListState = rememberLazyListState()
    val discoveryListState = rememberLazyListState()
    val tabReselect = LocalTabReselectSignal.current
    var selectedAlbumForSheet by remember { mutableStateOf<Album?>(null) }
    var selectedSongForSheet by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(tabReselect.tick) {
        if (tabReselect.route == AmpRoutes.SEARCH && tabReselect.tick > 0) {
            if (uiState.query.isBlank()) {
                discoveryListState.animateScrollToItem(0)
            } else {
                resultsListState.animateScrollToItem(0)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("search_screen")
    ) {
        Text(
            text = stringResource(R.string.cat_search_title),
            style = AmpTextStyles.LargeTitle,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(
                start = AmpSpacing.Md,
                end = AmpSpacing.Md,
                top = AmpSpacing.Sm,
                bottom = AmpSpacing.Sm
            )
        )

        SearchInputBar(
            query = uiState.query,
            onQueryChange = viewModel::onQueryChange,
            onClearQuery = viewModel::clearQuery,
            onSubmitSearch = {
                viewModel.submitSearch()
                keyboardController?.hide()
            }
        )

        when {
            uiState.query.isBlank() -> {
                if (uiState.recentSearches.isEmpty() && uiState.genres.isEmpty()) {
                    SearchIdleState(contentBottomPadding = contentBottomPadding)
                } else {
                    SearchDiscoveryContent(
                        recentSearches = uiState.recentSearches,
                        genres = uiState.genres,
                        accentColor = palette.accent,
                        onRecentClick = { query ->
                            keyboardController?.hide()
                            viewModel.selectRecentSearch(query)
                        },
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecent = viewModel::clearRecentSearches,
                        onGenreClick = { genreName ->
                            keyboardController?.hide()
                            viewModel.selectGenre(genreName)
                        },
                        contentBottomPadding = contentBottomPadding,
                        listState = discoveryListState
                    )
                }
            }

            uiState.isSearching && uiState.isEmptyResults -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = contentBottomPadding)
                        .testTag("search_loading_state"),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.5.dp
                    )
                }
            }

            errorMessage != null -> {
                SearchErrorState(
                    message = errorMessage,
                    accentColor = palette.accent,
                    onAccentColor = palette.onAccent,
                    onRetry = viewModel::retrySearch,
                    contentBottomPadding = contentBottomPadding
                )
            }

            uiState.hasSearched && uiState.isEmptyResults -> {
                SearchEmptyResultsState(
                    query = uiState.query.trim(),
                    contentBottomPadding = contentBottomPadding
                )
            }

            else -> {
                LazyColumn(
                    state = resultsListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("search_results_list"),
                    contentPadding = PaddingValues(
                        top = AmpSpacing.Sm,
                        bottom = contentBottomPadding + AmpSpacing.Xl
                    )
                ) {
                    if (uiState.results.artists.isNotEmpty()) {
                        item(
                            key = "header_artists",
                            contentType = "section_header"
                        ) {
                            SearchSectionHeader(title = stringResource(R.string.cat_search_section_artists))
                        }

                        items(
                            items = uiState.results.artists,
                            key = { "artist_${it.id}" },
                            contentType = { "artist_row" }
                        ) { artist ->
                            SearchArtistRow(
                                artist = artist,
                                coverArtUrl = viewModel.coverArtUrl(artist.coverArtId),
                                onClick = {
                                    viewModel.recordCurrentQuery()
                                    onArtistClick(artist.id)
                                }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp, end = AmpSpacing.Md),
                                color = AmpColors.Hairline
                            )
                        }
                    }

                    if (uiState.results.albums.isNotEmpty()) {
                        item(
                            key = "header_albums",
                            contentType = "section_header"
                        ) {
                            SearchSectionHeader(
                                title = stringResource(R.string.cat_search_section_albums),
                                modifier = Modifier.padding(top = AmpSpacing.Md)
                            )
                        }

                        item(
                            key = "albums_carousel",
                            contentType = "albums_carousel"
                        ) {
                            LazyRow(
                                contentPadding = PaddingValues(
                                    horizontal = AmpSpacing.Md,
                                    vertical = AmpSpacing.Xs
                                ),
                                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                            ) {
                                items(
                                    items = uiState.results.albums,
                                    key = { it.id },
                                    contentType = { "album_card" }
                                ) { album ->
                                    AlbumCard(
                                        album = album,
                                        coverArtUrl = viewModel.coverArtUrl(album.coverArtId),
                                        onClick = {
                                            viewModel.recordCurrentQuery()
                                            onAlbumClick(album.id)
                                        },
                                        onLongClick = { selectedAlbumForSheet = album },
                                        artworkSize = 148.dp,
                                        showYear = true,
                                        testTagPrefix = "search_album"
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.results.songs.isNotEmpty()) {
                        item(
                            key = "header_songs",
                            contentType = "section_header"
                        ) {
                            SearchSectionHeader(
                                title = stringResource(R.string.cat_search_section_songs),
                                modifier = Modifier.padding(top = AmpSpacing.Md)
                            )
                        }

                        itemsIndexed(
                            items = uiState.results.songs,
                            key = { _, song -> "song_${song.id}" },
                            contentType = { _, _ -> "track_row" }
                        ) { index, song ->
                            TrackRow(
                                song = song,
                                onClick = { viewModel.playSongAt(index) },
                                isCurrentTrack = song.id == uiState.currentSongId,
                                isPlaying = uiState.isPlaying,
                                showArtwork = true,
                                showTrackNumber = false,
                                showSubtitle = true,
                                showQualityBadge = true,
                                coverArtUrl = viewModel.coverArtUrl(song.coverArtId),
                                accentColor = palette.accent,
                                onToggleStar = { viewModel.toggleStar(song) },
                                onMoreClick = { selectedSongForSheet = song },
                                testTagPrefix = "search_song"
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 72.dp, end = AmpSpacing.Md),
                                color = AmpColors.Hairline
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAlbumForSheet?.let { album ->
        AlbumQuickActionsSheet(
            album = album,
            coverArtUrl = viewModel.coverArtUrl(album.coverArtId),
            onDismiss = { selectedAlbumForSheet = null },
            onPlay = {
                selectedAlbumForSheet = null
                viewModel.playAlbum(album.id, shuffle = false)
            },
            onShuffle = {
                selectedAlbumForSheet = null
                viewModel.playAlbum(album.id, shuffle = true)
            },
            onAddToQueue = {
                selectedAlbumForSheet = null
                viewModel.addAlbumToQueue(album.id)
            },
            onDownload = {
                selectedAlbumForSheet = null
                viewModel.downloadAlbum(album.id)
            },
            onOpenAlbum = {
                selectedAlbumForSheet = null
                viewModel.recordCurrentQuery()
                onAlbumClick(album.id)
            }
        )
    }

    selectedSongForSheet?.let { song ->
        SearchTrackActionsSheet(
            song = song,
            coverArtUrl = viewModel.coverArtUrl(song.coverArtId),
            onDismiss = { selectedSongForSheet = null },
            onPlayNext = {
                selectedSongForSheet = null
                viewModel.playNext(song)
            },
            onAddToQueue = {
                selectedSongForSheet = null
                viewModel.addToQueue(song)
            },
            onOpenAlbum = { albumId ->
                selectedSongForSheet = null
                viewModel.recordCurrentQuery()
                onAlbumClick(albumId)
            },
            onOpenArtist = { artistId ->
                selectedSongForSheet = null
                viewModel.recordCurrentQuery()
                onArtistClick(artistId)
            },
            onStartInstantMix = {
                selectedSongForSheet = null
                viewModel.startInstantMix(song)
            }
        )
    }
}

@Composable
private fun SearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSubmitSearch: () -> Unit
) {
    // Pill search bar
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = AmpTextStyles.Body,
        placeholder = {
            Text(
                text = stringResource(R.string.cat_search_placeholder),
                style = AmpTextStyles.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = AmpColors.TextSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = onClearQuery,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("search_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cat_search_clear_cd),
                        tint = AmpColors.TextSecondary
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = { onSubmitSearch() }
        ),
        shape = AmpRadii.PillShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AmpColors.TextPrimary,
            unfocusedTextColor = AmpColors.TextPrimary,
            focusedContainerColor = AmpColors.Surface1,
            unfocusedContainerColor = AmpColors.Surface1,
            cursorColor = AmpColors.TextPrimary,
            focusedBorderColor = AmpColors.TextSecondary,
            unfocusedBorderColor = AmpColors.Hairline,
            focusedPlaceholderColor = AmpColors.TextTertiary,
            unfocusedPlaceholderColor = AmpColors.TextTertiary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .testTag("search_input_field")
    )
}
