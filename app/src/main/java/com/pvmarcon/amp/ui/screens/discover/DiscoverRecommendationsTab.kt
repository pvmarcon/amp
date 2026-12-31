package com.pvmarcon.amp.ui.screens.discover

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular

@Composable
internal fun DiscoverRecommendationsTab(
    recommendations: List<ExternalRecommendation>,
    isLoading: Boolean,
    errorMessage: String?,
    accentColor: Color,
    onAccentColor: Color,
    onRefresh: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onSearchInSlskd: (String) -> Unit,
    contentBottomPadding: Dp,
    listState: LazyListState = rememberLazyListState()
) {
    when {
        isLoading && recommendations.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = contentBottomPadding)
                    .testTag("discover_recommendations_loading"),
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
                        text = stringResource(R.string.disc_rec_loading),
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary
                    )
                }
            }
        }

        errorMessage != null && recommendations.isEmpty() -> {
            DiscoverRecommendationsMessageState(
                icon = Icons.Rounded.ErrorOutline,
                iconTint = AmpColors.Error,
                title = stringResource(R.string.disc_rec_error_title),
                subtitle = errorMessage,
                actionLabel = stringResource(R.string.disc_action_retry),
                actionTestTag = "discover_recommendations_retry_button",
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onAction = onRefresh,
                contentBottomPadding = contentBottomPadding
            )
        }

        recommendations.isEmpty() -> {
            DiscoverRecommendationsMessageState(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = accentColor,
                title = stringResource(R.string.disc_rec_empty_title),
                subtitle = stringResource(R.string.disc_rec_empty_subtitle),
                actionLabel = stringResource(R.string.disc_action_refresh),
                actionTestTag = "discover_recommendations_empty_refresh_button",
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onAction = onRefresh,
                contentBottomPadding = contentBottomPadding
            )
        }

        else -> {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("discover_recommendations_list"),
                contentPadding = PaddingValues(
                    start = AmpSpacing.Md,
                    end = AmpSpacing.Md,
                    top = AmpSpacing.Xs,
                    bottom = contentBottomPadding + AmpSpacing.Xl
                ),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                item(
                    key = "recommendations_header",
                    contentType = "section_header"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.disc_rec_section_header),
                            style = AmpTextStyles.Footnote,
                            color = AmpColors.TextSecondary
                        )

                        TextButton(
                            onClick = onRefresh,
                            enabled = !isLoading,
                            modifier = Modifier
                                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                                .testTag("discover_recommendations_refresh_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = accentColor,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(AmpSpacing.Xxs))
                            Text(
                                text = stringResource(R.string.disc_action_refresh),
                                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor
                            )
                        }
                    }
                }

                items(
                    items = recommendations,
                    key = { it.id },
                    contentType = { "recommendation_card" }
                ) { rec ->
                    RecommendationCard(
                        recommendation = rec,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onAlbumClick = onAlbumClick,
                        onSearchInSlskd = onSearchInSlskd
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    recommendation: ExternalRecommendation,
    accentColor: Color,
    onAccentColor: Color,
    onAlbumClick: (String) -> Unit,
    onSearchInSlskd: (String) -> Unit
) {
    val localAlbumId = recommendation.localAlbumId
    val isAvailableLocally = recommendation.inLibrary && localAlbumId != null
    val cardPadding = AmpSpacing.Sm
    val artworkCorner = AmpRadii.concentricInner(AmpRadii.Large, cardPadding)
    val resolvedCoverId = if (recommendation.coverArtUrl.isNullOrBlank()) {
        "demo-cover-${recommendation.id}"
    } else {
        recommendation.id
    }

    val cardModifier = Modifier
        .fillMaxWidth()
        .clip(AmpRadii.LargeShape)
        .background(AmpColors.Surface1)
        .border(1.dp, AmpColors.Hairline, AmpRadii.LargeShape)
        .then(
            if (isAvailableLocally) {
                Modifier.clickable { onAlbumClick(localAlbumId) }
            } else {
                Modifier
            }
        )
        .padding(cardPadding)
        .semantics(mergeDescendants = true) {}
        .testTag("discover_rec_card_${recommendation.id}")

    Column(
        modifier = cardModifier,
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
            verticalAlignment = Alignment.Top
        ) {
            ArtworkImage(
                coverArtId = resolvedCoverId,
                coverArtUrl = recommendation.coverArtUrl,
                contentDescription = stringResource(R.string.disc_rec_cover_cd, recommendation.albumTitle),
                cornerRadius = artworkCorner,
                modifier = Modifier.size(84.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
            ) {
                Text(
                    text = recommendation.albumTitle,
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = recommendation.artistName,
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Surface(
                        color = AmpColors.Surface2,
                        shape = AmpRadii.PillShape,
                        border = BorderStroke(1.dp, AmpColors.Hairline)
                    ) {
                        Text(
                            text = recommendation.source,
                            style = AmpTextStyles.Caption2,
                            color = AmpColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = AmpSpacing.Xs, vertical = 3.dp)
                        )
                    }

                    recommendation.year?.let { year ->
                        Text(
                            text = year.toString(),
                            style = AmpTextStyles.Caption1.tabular(),
                            color = AmpColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (recommendation.reason.isNotBlank()) {
            Text(
                text = recommendation.reason,
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isAvailableLocally) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.MediumShape)
                    .background(AmpColors.Surface2)
                    .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
                    .clickable { onAlbumClick(localAlbumId) }
                    .padding(horizontal = AmpSpacing.Md)
                    .testTag("discover_rec_library_${recommendation.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = AmpColors.Success,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(
                    text = stringResource(R.string.disc_rec_in_library),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = AmpColors.TextPrimary
                )
            }
        } else {
            Button(
                onClick = { onSearchInSlskd(recommendation.slskdSearchQuery) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("discover_rec_slskd_${recommendation.id}"),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                ),
                contentPadding = PaddingValues(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(
                    text = stringResource(R.string.disc_rec_search_slskd),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun DiscoverRecommendationsMessageState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    actionTestTag: String,
    accentColor: Color,
    onAccentColor: Color,
    onAction: () -> Unit,
    contentBottomPadding: Dp
) {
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
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = title,
                style = AmpTextStyles.Title3,
                color = AmpColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = AmpTextStyles.Subhead,
                color = AmpColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AmpSpacing.Xs))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag(actionTestTag),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                )
            ) {
                Text(
                    text = actionLabel,
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
