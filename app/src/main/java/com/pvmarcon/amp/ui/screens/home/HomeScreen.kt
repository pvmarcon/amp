package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.components.AlbumQuickActionsSheet
import com.pvmarcon.amp.ui.navigation.AmpRoutes
import com.pvmarcon.amp.ui.navigation.LocalTabReselectSignal
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

@Composable
fun HomeScreen(
    onAlbumClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onOpenDiscover: (initialSlskdQuery: String?) -> Unit = {},
    contentBottomPadding: Dp = 0.dp,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicAlbumColors.current
    val listState = rememberLazyListState()
    val tabReselect = LocalTabReselectSignal.current
    var selectedAlbumForSheet by remember { mutableStateOf<Album?>(null) }

    LaunchedEffect(tabReselect.tick) {
        if (tabReselect.route == AmpRoutes.HOME && tabReselect.tick > 0) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("home_screen")
    ) {
        HomeTopHeader(
            isDemoMode = uiState.isDemoMode,
            isSyncing = uiState.isSyncing,
            accentColor = palette.accent,
            onSyncClick = viewModel::syncLibrary,
            onSettingsClick = onSettingsClick
        )

        val errorMessage = uiState.errorMessage
        val syncDiagnostic = uiState.syncDiagnostic

        if (errorMessage != null && syncDiagnostic == null) {
            HomeErrorBanner(
                message = errorMessage,
                onRetry = viewModel::syncLibrary,
                onDismiss = viewModel::dismissError
            )
        }

        if (!uiState.isEmpty && syncDiagnostic != null) {
            HomeDiagnosticBanner(
                diagnostic = syncDiagnostic,
                isSyncing = uiState.isSyncing,
                onRetry = viewModel::syncLibrary,
                onDismiss = viewModel::dismissDiagnostic
            )
        }

        if (uiState.isEmpty && !uiState.isSyncing) {
            HomeEmptyState(
                diagnostic = syncDiagnostic,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(
                    top = AmpSpacing.Sm,
                    bottom = contentBottomPadding + AmpSpacing.Xl
                ),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xl)
            ) {
                if (uiState.quickGridAlbums.isNotEmpty()) {
                    item(
                        key = "section_quick_grid",
                        contentType = "quick_grid_section"
                    ) {
                        HomeQuickGridSection(
                            albums = uiState.quickGridAlbums,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick
                        )
                    }
                }

                val featuredAlbum = uiState.featuredAlbum
                if (featuredAlbum != null) {
                    item(
                        key = "section_featured_hero",
                        contentType = "featured_hero_section"
                    ) {
                        HomeFeaturedHeroCard(
                            featured = featuredAlbum,
                            coverArtUrl = viewModel.coverArtUrl(featuredAlbum.album.coverArtId),
                            fallbackPalette = palette,
                            onAlbumClick = { onAlbumClick(featuredAlbum.album.id) },
                            onPlayClick = { viewModel.playAlbum(featuredAlbum.album.id) }
                        )
                    }
                }

                if (uiState.mixes.isNotEmpty()) {
                    item(
                        key = "section_mixes",
                        contentType = "mixes_section"
                    ) {
                        HomeMixesSection(
                            mixes = uiState.mixes,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onMixClick = viewModel::playMix
                        )
                    }
                }

                if (uiState.discoverPreview.isNotEmpty()) {
                    item(
                        key = "section_discover_preview",
                        contentType = "discover_preview_section"
                    ) {
                        HomeDiscoverPreviewSection(
                            recommendations = uiState.discoverPreview,
                            accentColor = palette.accent,
                            onOpenDiscover = onOpenDiscover
                        )
                    }
                }

                if (uiState.feed.recentlyAdded.isNotEmpty()) {
                    item(
                        key = "section_recently_added",
                        contentType = "album_carousel_section"
                    ) {
                        HomeAlbumCarouselSection(
                            title = stringResource(R.string.cat_home_section_recently_added),
                            albums = uiState.feed.recentlyAdded,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
                            onAlbumLongClick = { selectedAlbumForSheet = it },
                            testTagPrefix = "home_recent_added"
                        )
                    }
                }

                if (uiState.feed.mostPlayed.isNotEmpty()) {
                    item(
                        key = "section_most_played",
                        contentType = "album_carousel_section"
                    ) {
                        HomeAlbumCarouselSection(
                            title = stringResource(R.string.cat_home_section_most_played),
                            albums = uiState.feed.mostPlayed,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
                            onAlbumLongClick = { selectedAlbumForSheet = it },
                            testTagPrefix = "home_most_played"
                        )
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
                viewModel.playAlbum(album.id)
            },
            onShuffle = {
                selectedAlbumForSheet = null
                viewModel.shuffleAlbum(album.id)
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
                onAlbumClick(album.id)
            }
        )
    }
}

@Composable
private fun HomeTopHeader(
    isDemoMode: Boolean,
    isSyncing: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onSyncClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            Text(
                text = stringResource(R.string.cat_home_title),
                style = AmpTextStyles.LargeTitle,
                color = AmpColors.TextPrimary
            )
            if (isDemoMode) {
                Box(
                    modifier = Modifier
                        .clip(AmpRadii.PillShape)
                        .background(AmpColors.Warning.copy(alpha = 0.16f))
                        .border(
                            width = 1.dp,
                            color = AmpColors.Warning.copy(alpha = 0.40f),
                            shape = AmpRadii.PillShape
                        )
                        .padding(horizontal = AmpSpacing.Xs, vertical = 3.dp)
                        .testTag("home_demo_badge")
                ) {
                    Text(
                        text = stringResource(R.string.cat_home_demo_badge),
                        style = AmpTextStyles.Caption2,
                        color = AmpColors.Warning
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onSyncClick,
                enabled = !isSyncing,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("home_sync_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cat_home_sync_library_cd),
                        tint = AmpColors.TextPrimary
                    )
                }
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cat_action_settings),
                    tint = AmpColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun HomeAlbumCarouselSection(
    title: String,
    albums: List<Album>,
    coverArtUrlProvider: (String?) -> String?,
    onAlbumClick: (String) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    testTagPrefix: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Text(
            text = title,
            style = AmpTextStyles.Title2,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(horizontal = AmpSpacing.Md)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = AmpSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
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
                    artworkSize = 152.dp,
                    testTagPrefix = testTagPrefix
                )
            }
        }
    }
}
