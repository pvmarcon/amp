package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.LibraryDiagnosticSeverity
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.ui.components.AlbumCard
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

@Composable
fun HomeScreen(
    onAlbumClick: (String) -> Unit,
    onSettingsClick: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicAlbumColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("home_screen")
    ) {
        // Editorial Large Title header with Sync and Settings actions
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
                    text = "Início",
                    style = AmpTextStyles.LargeTitle,
                    color = AmpColors.TextPrimary
                )
                if (uiState.isDemoMode) {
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
                            text = "MODO DEMO",
                            style = AmpTextStyles.Caption2,
                            color = AmpColors.Warning
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = viewModel::syncLibrary,
                    enabled = !uiState.isSyncing,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("home_sync_button")
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar biblioteca",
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
                        contentDescription = "Ajustes",
                        tint = AmpColors.TextPrimary
                    )
                }
            }
        }

        if (uiState.errorMessage != null && uiState.syncDiagnostic == null) {
            HomeErrorBanner(
                message = uiState.errorMessage!!,
                onRetry = viewModel::syncLibrary,
                onDismiss = viewModel::dismissError
            )
        }

        if (!uiState.isEmpty && uiState.syncDiagnostic != null) {
            HomeDiagnosticBanner(
                diagnostic = uiState.syncDiagnostic!!,
                isSyncing = uiState.isSyncing,
                onRetry = viewModel::syncLibrary,
                onDismiss = viewModel::dismissDiagnostic
            )
        }

        if (uiState.isEmpty && !uiState.isSyncing) {
            HomeEmptyState(
                diagnostic = uiState.syncDiagnostic,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                onSyncClick = viewModel::syncLibrary,
                contentBottomPadding = contentBottomPadding
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_feed_list"),
                contentPadding = PaddingValues(
                    top = AmpSpacing.Sm,
                    bottom = contentBottomPadding + AmpSpacing.Xl
                ),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xl)
            ) {
                if (uiState.feed.recentlyPlayed.isNotEmpty()) {
                    item(
                        key = "section_recently_played",
                        contentType = "album_carousel_section"
                    ) {
                        HomeAlbumCarouselSection(
                            title = "Tocados recentemente",
                            albums = uiState.feed.recentlyPlayed,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
                            testTagPrefix = "home_recent_played"
                        )
                    }
                }

                if (uiState.feed.recentlyAdded.isNotEmpty()) {
                    item(
                        key = "section_recently_added",
                        contentType = "album_carousel_section"
                    ) {
                        HomeAlbumCarouselSection(
                            title = "Adicionados recentemente",
                            albums = uiState.feed.recentlyAdded,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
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
                            title = "Mais ouvidos",
                            albums = uiState.feed.mostPlayed,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
                            testTagPrefix = "home_most_played"
                        )
                    }
                }

                if (uiState.feed.randomAlbums.isNotEmpty()) {
                    item(
                        key = "section_discoveries",
                        contentType = "album_carousel_section"
                    ) {
                        HomeAlbumCarouselSection(
                            title = "Descobertas",
                            albums = uiState.feed.randomAlbums,
                            coverArtUrlProvider = viewModel::coverArtUrl,
                            onAlbumClick = onAlbumClick,
                            testTagPrefix = "home_discoveries"
                        )
                    }
                }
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
                    artworkSize = 152.dp,
                    testTagPrefix = testTagPrefix
                )
            }
        }
    }
}

@Composable
private fun HomeErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Error.copy(alpha = 0.4f), AmpRadii.MediumShape)
            .padding(AmpSpacing.Md)
            .testTag("home_error_banner"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        Text(
            text = message,
            style = AmpTextStyles.Footnote,
            color = AmpColors.TextPrimary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_error_retry_button")
            ) {
                Text(
                    text = "Tentar novamente",
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.DefaultAccentLight
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_error_dismiss_button")
            ) {
                Text(
                    text = "Dispensar",
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun HomeDiagnosticBanner(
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
            .testTag("home_diagnostic_banner"),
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
                    .testTag("home_diagnostic_retry_button")
            ) {
                Text(
                    text = "Atualizar",
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.DefaultAccentLight
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_diagnostic_dismiss_button")
            ) {
                Text(
                    text = "Dispensar",
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    diagnostic: LibrarySyncDiagnostic?,
    accentColor: androidx.compose.ui.graphics.Color,
    onAccentColor: androidx.compose.ui.graphics.Color,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    val iconVector = when (diagnostic?.severity) {
        LibraryDiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber
        LibraryDiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline
        LibraryDiagnosticSeverity.INFO -> Icons.Rounded.Info
        null -> Icons.Rounded.Album
    }
    val iconTint = when (diagnostic?.severity) {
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
            .testTag("home_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = diagnostic?.title ?: "Sua biblioteca ainda está vazia",
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = diagnostic?.message
                ?: "Sincronize com o servidor para ver seus álbuns recentes e descobertas.",
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Lg))
        Button(
            onClick = onSyncClick,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor
            ),
            modifier = Modifier
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .testTag("home_empty_sync_button")
        ) {
            Text(
                text = "Atualizar",
                style = AmpTextStyles.Headline
            )
        }
    }
}
