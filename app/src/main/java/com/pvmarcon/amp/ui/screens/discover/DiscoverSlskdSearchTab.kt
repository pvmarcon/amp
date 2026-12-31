package com.pvmarcon.amp.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
internal fun DiscoverSlskdSearchTab(
    slskdConfigured: Boolean,
    isDemoMode: Boolean,
    searchQuery: String,
    qualityFilter: SlskdQualityFilter,
    results: List<SlskdAlbumResult>,
    isSearching: Boolean,
    hasSearched: Boolean,
    errorMessage: String?,
    enqueuedAlbumIds: Set<String>,
    accentColor: Color,
    onAccentColor: Color,
    onSearchQueryChange: (String) -> Unit,
    onSelectQualityFilter: (SlskdQualityFilter) -> Unit,
    onSubmitSearch: () -> Unit,
    onDownloadAlbum: (SlskdAlbumResult) -> Unit,
    onOpenSettings: () -> Unit,
    contentBottomPadding: Dp,
    listState: LazyListState = rememberLazyListState()
) {
    if (!slskdConfigured && !isDemoMode) {
        SlskdUnconfiguredCard(
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            onOpenSettings = onOpenSettings,
            contentBottomPadding = contentBottomPadding
        )
        return
    }

    val keyboardController = LocalSoftwareKeyboardController.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("discover_slskd_search_field"),
                singleLine = true,
                textStyle = AmpTextStyles.Body.copy(color = AmpColors.TextPrimary),
                placeholder = {
                    Text(
                        text = stringResource(R.string.disc_slskd_search_hint),
                        style = AmpTextStyles.Body,
                        color = AmpColors.TextSecondary,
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
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .size(AmpSpacing.TouchTargetMin)
                                .testTag("discover_slskd_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.disc_slskd_clear_search_cd),
                                tint = AmpColors.TextSecondary
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        onSubmitSearch()
                    }
                ),
                shape = AmpRadii.MediumShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AmpColors.Surface1,
                    unfocusedContainerColor = AmpColors.Surface1,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = AmpColors.Hairline,
                    cursorColor = accentColor
                )
            )

            Button(
                onClick = {
                    keyboardController?.hide()
                    onSubmitSearch()
                },
                enabled = searchQuery.isNotBlank() && !isSearching,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("discover_slskd_search_button"),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor,
                    disabledContainerColor = AmpColors.Surface2,
                    disabledContentColor = AmpColors.TextTertiary
                ),
                contentPadding = PaddingValues(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            ) {
                Text(
                    text = stringResource(R.string.disc_slskd_search_action),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = AmpSpacing.Xs),
            contentPadding = PaddingValues(horizontal = AmpSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            items(
                items = SlskdQualityFilter.entries,
                key = { it.name },
                contentType = { "slskd_quality_filter" }
            ) { filter ->
                val isSelected = filter == qualityFilter
                val filterLabel = when (filter) {
                    SlskdQualityFilter.FLAC_ONLY -> stringResource(R.string.disc_slskd_filter_flac_only)
                    SlskdQualityFilter.LOSSLESS -> stringResource(R.string.disc_slskd_filter_lossless)
                    SlskdQualityFilter.MP3_320_PLUS -> stringResource(R.string.disc_slskd_filter_mp3_320_plus)
                    SlskdQualityFilter.ANY -> stringResource(R.string.disc_slskd_filter_any)
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .clip(AmpRadii.PillShape)
                        .background(if (isSelected) accentColor else AmpColors.Surface1)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) accentColor else AmpColors.Hairline,
                            shape = AmpRadii.PillShape
                        )
                        .semantics { selected = isSelected }
                        .clickable(role = Role.RadioButton) { onSelectQualityFilter(filter) }
                        .padding(horizontal = AmpSpacing.Md)
                        .testTag("discover_slskd_filter_${filter.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filterLabel,
                        style = AmpTextStyles.Footnote.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) onAccentColor else AmpColors.TextSecondary
                    )
                }
            }
        }

        when {
            isSearching -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = contentBottomPadding)
                        .testTag("discover_slskd_loading"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = stringResource(R.string.disc_slskd_searching),
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary
                        )
                    }
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AmpSpacing.Xl)
                        .padding(bottom = contentBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = AmpColors.Error,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onSubmitSearch,
                            modifier = Modifier
                                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                                .testTag("discover_slskd_retry_button"),
                            shape = AmpRadii.MediumShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.disc_action_retry),
                                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            !hasSearched && results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AmpSpacing.Xl)
                        .padding(bottom = contentBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = AmpColors.TextTertiary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.disc_slskd_idle_title),
                            style = AmpTextStyles.Title3,
                            color = AmpColors.TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.disc_slskd_idle_subtitle),
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            hasSearched && results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AmpSpacing.Xl)
                        .padding(bottom = contentBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.disc_slskd_empty_results, searchQuery.trim()),
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("discover_slskd_results_list"),
                    contentPadding = PaddingValues(
                        start = AmpSpacing.Md,
                        end = AmpSpacing.Md,
                        top = AmpSpacing.Xs,
                        bottom = contentBottomPadding + AmpSpacing.Xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    items(
                        items = results,
                        key = { it.id },
                        contentType = { "slskd_album_card" }
                    ) { album ->
                        SlskdAlbumResultCard(
                            album = album,
                            isEnqueued = album.id in enqueuedAlbumIds,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onDownloadClick = { onDownloadAlbum(album) }
                        )
                    }
                }
            }
        }
    }
}
