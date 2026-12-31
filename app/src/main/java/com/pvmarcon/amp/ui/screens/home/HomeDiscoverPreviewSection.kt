package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

private val DiscoverCardWidth = 256.dp
private val DiscoverArtworkSize = 64.dp

/**
 * Compact editorial preview shelf ("Discover") surfacing up to 4 external recommendations
 * with a 1-tap slskd search CTA and a "See all" link to the full Discover tab.
 */
@Composable
fun HomeDiscoverPreviewSection(
    recommendations: List<ExternalRecommendation>,
    accentColor: Color,
    onOpenDiscover: (initialSlskdQuery: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (recommendations.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_discover_preview_section"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AmpSpacing.Md, end = AmpSpacing.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.cat_home_discover_title),
                style = AmpTextStyles.Title2,
                color = AmpColors.TextPrimary
            )

            TextButton(
                onClick = { onOpenDiscover(null) },
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_discover_see_all")
            ) {
                Text(
                    text = stringResource(R.string.cat_home_discover_see_all),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor
                )
            }
        }

        LazyRow(
            modifier = Modifier.testTag("home_discover_preview_row"),
            contentPadding = PaddingValues(horizontal = AmpSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            items(
                items = recommendations.take(4),
                key = { it.id },
                contentType = { "discover_preview_card" }
            ) { recommendation ->
                DiscoverPreviewCard(
                    recommendation = recommendation,
                    accentColor = accentColor,
                    onSearchSlskd = { onOpenDiscover(recommendation.slskdSearchQuery) }
                )
            }
        }
    }
}

@Composable
private fun DiscoverPreviewCard(
    recommendation: ExternalRecommendation,
    accentColor: Color,
    onSearchSlskd: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(DiscoverCardWidth)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(
                    R.string.cat_home_discover_search_slskd_cd,
                    recommendation.albumTitle
                ),
                onClick = onSearchSlskd
            )
            .testTag("home_discover_card_${recommendation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AmpSpacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                coverArtId = null,
                coverArtUrl = recommendation.coverArtUrl,
                contentDescription = stringResource(
                    R.string.cat_a11y_album_cover,
                    recommendation.albumTitle
                ),
                cornerRadius = AmpRadii.Small,
                modifier = Modifier.size(DiscoverArtworkSize)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = recommendation.albumTitle,
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = recommendation.artistName,
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val caption = recommendation.reason.ifBlank { recommendation.source }
                if (caption.isNotBlank()) {
                    Text(
                        text = caption,
                        style = AmpTextStyles.Caption1,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = AmpColors.Hairline
        )

        TextButton(
            onClick = onSearchSlskd,
            contentPadding = PaddingValues(horizontal = AmpSpacing.Sm, vertical = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(AmpSpacing.TouchTargetMin)
                .testTag("home_discover_slskd_${recommendation.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(AmpSpacing.Xs))
            Text(
                text = stringResource(R.string.cat_home_discover_search_slskd),
                style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor
            )
        }
    }
}
