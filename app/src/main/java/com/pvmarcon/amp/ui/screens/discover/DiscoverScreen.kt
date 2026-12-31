package com.pvmarcon.amp.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.navigation.AmpRoutes
import com.pvmarcon.amp.ui.navigation.LocalTabReselectSignal
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

@Composable
fun DiscoverScreen(
    initialSlskdQuery: String? = null,
    onClearInitialQuery: () -> Unit = {},
    onAlbumClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalDynamicAlbumColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showTransfersSheet by remember { mutableStateOf(false) }
    val recommendationsListState = rememberLazyListState()
    val slskdListState = rememberLazyListState()
    val tabReselect = LocalTabReselectSignal.current

    LaunchedEffect(tabReselect.tick) {
        if (tabReselect.route == AmpRoutes.DISCOVER && tabReselect.tick > 0) {
            when (uiState.selectedTab) {
                DiscoverTab.FOR_YOU -> recommendationsListState.animateScrollToItem(0)
                DiscoverTab.SLSKD -> slskdListState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(initialSlskdQuery) {
        val query = initialSlskdQuery?.trim()
        if (!query.isNullOrEmpty()) {
            viewModel.searchInSlskd(query)
            onClearInitialQuery()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("discover_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DiscoverHeader(
                activeTransferCount = uiState.activeTransferCount,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                onTransfersClick = {
                    showTransfersSheet = true
                    viewModel.refreshTransfers()
                },
                onSettingsClick = onOpenSettings
            )

            DiscoverSegmentedTabs(
                selectedTab = uiState.selectedTab,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                onSelectTab = viewModel::selectTab
            )

            when (uiState.selectedTab) {
                DiscoverTab.FOR_YOU -> {
                    DiscoverRecommendationsTab(
                        recommendations = uiState.recommendations,
                        isLoading = uiState.isLoadingRecommendations,
                        errorMessage = uiState.recommendationsError,
                        accentColor = palette.accent,
                        onAccentColor = palette.onAccent,
                        onRefresh = { viewModel.refreshRecommendations(force = true) },
                        onAlbumClick = onAlbumClick,
                        onSearchInSlskd = viewModel::searchInSlskd,
                        contentBottomPadding = contentBottomPadding,
                        listState = recommendationsListState
                    )
                }

                DiscoverTab.SLSKD -> {
                    DiscoverSlskdSearchTab(
                        slskdConfigured = uiState.slskdConfigured,
                        isDemoMode = uiState.isDemoMode,
                        searchQuery = uiState.searchQuery,
                        qualityFilter = uiState.qualityFilter,
                        results = uiState.slskdResults,
                        isSearching = uiState.isSearchingSlskd,
                        hasSearched = uiState.hasSearchedSlskd,
                        errorMessage = uiState.slskdError,
                        enqueuedAlbumIds = uiState.enqueuedAlbumIds,
                        accentColor = palette.accent,
                        onAccentColor = palette.onAccent,
                        onSearchQueryChange = viewModel::onSearchQueryChange,
                        onSelectQualityFilter = viewModel::selectQualityFilter,
                        onSubmitSearch = viewModel::submitSlskdSearch,
                        onDownloadAlbum = viewModel::downloadAlbum,
                        onOpenSettings = onOpenSettings,
                        contentBottomPadding = contentBottomPadding,
                        listState = slskdListState
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = AmpSpacing.Md,
                    end = AmpSpacing.Md,
                    bottom = contentBottomPadding + AmpSpacing.Sm
                )
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                shape = AmpRadii.MediumShape
            )
        }
    }

    if (showTransfersSheet) {
        DiscoverTransfersSheet(
            transfers = uiState.transfers,
            isLoadingTransfers = uiState.isLoadingTransfers,
            isSyncingLibrary = uiState.isSyncingLibrary,
            accentColor = palette.accent,
            onAccentColor = palette.onAccent,
            onRefreshTransfers = viewModel::refreshTransfers,
            onSyncNavidromeLibrary = viewModel::syncNavidromeLibrary,
            onDismiss = { showTransfersSheet = false }
        )
    }
}

@Composable
private fun DiscoverHeader(
    activeTransferCount: Int,
    accentColor: Color,
    onAccentColor: Color,
    onTransfersClick: () -> Unit,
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
        Text(
            text = stringResource(R.string.disc_title),
            style = AmpTextStyles.LargeTitle,
            color = AmpColors.TextPrimary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                IconButton(
                    onClick = onTransfersClick,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("discover_transfers_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = if (activeTransferCount > 0) {
                            stringResource(R.string.disc_transfers_active_cd, activeTransferCount)
                        } else {
                            stringResource(R.string.disc_transfers_cd)
                        },
                        tint = AmpColors.TextPrimary
                    )
                }

                if (activeTransferCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp, end = 6.dp)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .clip(AmpRadii.PillShape)
                            .background(accentColor)
                            .padding(horizontal = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeTransferCount > 99) "99+" else activeTransferCount.toString(),
                            style = AmpTextStyles.Caption2.tabular(),
                            color = onAccentColor
                        )
                    }
                }
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("discover_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.disc_settings_cd),
                    tint = AmpColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun DiscoverSegmentedTabs(
    selectedTab: DiscoverTab,
    accentColor: Color,
    onAccentColor: Color,
    onSelectTab: (DiscoverTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .clip(AmpRadii.PillShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Hairline, AmpRadii.PillShape)
            .padding(AmpSpacing.Xxs),
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
    ) {
        DiscoverTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val tag = when (tab) {
                DiscoverTab.FOR_YOU -> "discover_tab_for_you"
                DiscoverTab.SLSKD -> "discover_tab_slskd"
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.PillShape)
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.Tab) { onSelectTab(tab) }
                    .testTag(tag),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(tab.labelRes),
                    style = AmpTextStyles.Subhead.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isSelected) onAccentColor else AmpColors.TextSecondary
                )
            }
        }
    }
}
