package com.pvmarcon.amp.ui.screens.search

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.components.TrackRow
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("search_screen")
    ) {
        Text(
            text = "Busca",
            style = AmpTextStyles.LargeTitle,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(
                start = AmpSpacing.Md,
                end = AmpSpacing.Md,
                top = AmpSpacing.Sm,
                bottom = AmpSpacing.Sm
            )
        )

        // Pill search bar
        OutlinedTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            singleLine = true,
            textStyle = AmpTextStyles.Body,
            placeholder = {
                Text(
                    text = "Artistas, álbuns ou músicas",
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
                if (uiState.query.isNotEmpty()) {
                    IconButton(
                        onClick = viewModel::clearQuery,
                        modifier = Modifier
                            .size(AmpSpacing.TouchTargetMin)
                            .testTag("search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpar busca",
                            tint = AmpColors.TextSecondary
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    viewModel.submitSearch()
                    keyboardController?.hide()
                }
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
                        contentBottomPadding = contentBottomPadding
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
                            SearchSectionHeader(title = "Artistas")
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
                                title = "Álbuns",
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
                                title = "Músicas",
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
}

@Composable
private fun SearchSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = AmpTextStyles.Title2,
        color = AmpColors.TextPrimary,
        modifier = modifier.padding(
            horizontal = AmpSpacing.Md,
            vertical = AmpSpacing.Xs
        )
    )
}

@Composable
private fun SearchArtistRow(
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
            .testTag("search_artist_${artist.id}"),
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
private fun SearchDiscoveryContent(
    recentSearches: List<String>,
    genres: List<Genre>,
    accentColor: Color,
    onRecentClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onGenreClick: (String) -> Unit,
    contentBottomPadding: Dp
) {
    val genreRows = remember(genres) { genres.chunked(2) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_discovery_list"),
        contentPadding = PaddingValues(
            top = AmpSpacing.Sm,
            bottom = contentBottomPadding + AmpSpacing.Xl
        )
    ) {
        if (recentSearches.isNotEmpty()) {
            item(
                key = "header_recent_searches",
                contentType = "section_header"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AmpSpacing.Md,
                            end = AmpSpacing.Xs,
                            top = AmpSpacing.Xxs,
                            bottom = AmpSpacing.Xxs
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Buscas recentes",
                        style = AmpTextStyles.Title2,
                        color = AmpColors.TextPrimary
                    )
                    TextButton(
                        onClick = onClearRecent,
                        modifier = Modifier
                            .defaultMinSize(
                                minWidth = AmpSpacing.TouchTargetMin,
                                minHeight = AmpSpacing.TouchTargetMin
                            )
                            .testTag("search_history_clear")
                    ) {
                        Text(
                            text = "Limpar",
                            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor
                        )
                    }
                }
            }

            items(
                items = recentSearches,
                key = { "recent_$it" },
                contentType = { "recent_search" }
            ) { query ->
                RecentSearchRow(
                    query = query,
                    onClick = { onRecentClick(query) },
                    onRemove = { onRemoveRecent(query) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp, end = AmpSpacing.Md),
                    color = AmpColors.Hairline
                )
            }
        }

        if (genres.isNotEmpty()) {
            item(
                key = "header_genres",
                contentType = "section_header"
            ) {
                SearchSectionHeader(
                    title = "Explorar gêneros",
                    modifier = Modifier.padding(
                        top = if (recentSearches.isNotEmpty()) AmpSpacing.Md else 0.dp
                    )
                )
            }

            items(
                items = genreRows,
                key = { row -> "genre_row_${row.joinToString("|") { it.name }}" },
                contentType = { "genre_row" }
            ) { rowGenres ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xxs),
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    GenreDiscoveryCard(
                        genre = rowGenres[0],
                        onClick = { onGenreClick(rowGenres[0].name) },
                        modifier = Modifier.weight(1f)
                    )
                    if (rowGenres.size > 1) {
                        GenreDiscoveryCard(
                            genre = rowGenres[1],
                            onClick = { onGenreClick(rowGenres[1].name) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .padding(start = AmpSpacing.Md, end = AmpSpacing.Xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .semantics(mergeDescendants = true) {}
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Buscar $query",
                    onClick = onClick
                )
                .padding(vertical = AmpSpacing.Xs)
                .testTag("search_recent_$query"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = AmpColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = query,
                style = AmpTextStyles.Body,
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(AmpSpacing.TouchTargetMin)
                .testTag("search_recent_remove_$query")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remover $query das buscas recentes",
                tint = AmpColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GenreDiscoveryCard(
    genre: Genre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topTint = remember(genre.name) { genreGradientTopColor(genre.name) }
    val trackCountLabel = if (genre.songCount == 1) {
        "1 música"
    } else {
        "${genre.songCount} músicas"
    }

    Box(
        modifier = modifier
            .height(88.dp)
            .clip(AmpRadii.MediumShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(topTint, AmpColors.Surface1)
                )
            )
            .border(
                width = 1.dp,
                color = AmpColors.Hairline,
                shape = AmpRadii.MediumShape
            )
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = "Explorar gênero ${genre.name}",
                onClick = onClick
            )
            .padding(AmpSpacing.Sm)
            .testTag("search_genre_${genre.name}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = genre.name,
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = trackCountLabel,
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val GenreGradientTops = listOf(
    Color(0xFF3A171E),
    Color(0xFF1B223C),
    Color(0xFF142E30),
    Color(0xFF2D1B36),
    Color(0xFF362614),
    Color(0xFF182E20),
    Color(0xFF192838),
    Color(0xFF36192B)
)

private fun genreGradientTopColor(genreName: String): Color {
    val index = (genreName.lowercase().hashCode() and Int.MAX_VALUE) % GenreGradientTops.size
    return GenreGradientTops[index]
}

@Composable
private fun SearchIdleState(contentBottomPadding: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = AmpSpacing.Xl,
                end = AmpSpacing.Xl,
                bottom = contentBottomPadding + AmpSpacing.Xl
            )
            .testTag("search_idle_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = "Buscar na biblioteca",
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = "Encontre artistas, álbuns e músicas instantaneamente.",
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchEmptyResultsState(
    query: String,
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
            .testTag("search_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = "Nenhum resultado para \"$query\"",
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = "Tente outro artista, álbum ou faixa.",
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchErrorState(
    message: String,
    accentColor: androidx.compose.ui.graphics.Color,
    onAccentColor: androidx.compose.ui.graphics.Color,
    onRetry: () -> Unit,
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
            .testTag("search_error_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Button(
            onClick = onRetry,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor
            ),
            modifier = Modifier
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .testTag("search_retry_button")
        ) {
            Text(
                text = "Tentar novamente",
                style = AmpTextStyles.Headline
            )
        }
    }
}
