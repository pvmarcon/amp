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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular

@Composable
internal fun SearchDiscoveryContent(
    recentSearches: List<String>,
    genres: List<Genre>,
    accentColor: Color,
    onRecentClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onGenreClick: (String) -> Unit,
    contentBottomPadding: Dp,
    listState: LazyListState = rememberLazyListState()
) {
    val genreRows = remember(genres) { genres.chunked(2) }

    LazyColumn(
        state = listState,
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
                        text = stringResource(R.string.cat_search_recent_title),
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
                            text = stringResource(R.string.cat_action_clear),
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
                    title = stringResource(R.string.cat_search_browse_genres),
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
internal fun RecentSearchRow(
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
                    onClickLabel = stringResource(R.string.cat_search_recent_query_cd, query),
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
                contentDescription = stringResource(R.string.cat_search_recent_remove_cd, query),
                tint = AmpColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun GenreDiscoveryCard(
    genre: Genre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topTint = remember(genre.name) { genreGradientTopColor(genre.name) }
    val trackCountLabel = if (genre.songCount == 1) {
        stringResource(R.string.cat_count_song_one)
    } else {
        stringResource(R.string.cat_count_song_many, genre.songCount)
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
                onClickLabel = stringResource(R.string.cat_search_browse_genre_cd, genre.name),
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

internal fun genreGradientTopColor(genreName: String): Color {
    val index = (genreName.lowercase().hashCode() and Int.MAX_VALUE) % GenreGradientTops.size
    return GenreGradientTops[index]
}

@Composable
internal fun SearchIdleState(contentBottomPadding: Dp) {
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
            text = stringResource(R.string.cat_search_idle_title),
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = stringResource(R.string.cat_search_idle_subtitle),
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
