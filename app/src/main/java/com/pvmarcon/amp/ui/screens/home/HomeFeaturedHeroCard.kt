package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.FeaturedReasonKind
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor
import com.pvmarcon.amp.ui.theme.tabular

private val FeaturedArtworkSize = 112.dp

/**
 * Editorial "Featured today" hero card with subtle dynamic gradient tint,
 * album metadata, reason caption, and primary play CTA.
 */
@Composable
fun HomeFeaturedHeroCard(
    featured: FeaturedAlbumPick,
    coverArtUrl: String?,
    fallbackPalette: DynamicAlbumPalette,
    onAlbumClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val album = featured.album
    val cardPalette = remember(album.coverArtId, fallbackPalette) {
        val coverId = album.coverArtId
        when {
            coverId != null && coverId.startsWith("demo-cover-") ->
                DynamicAlbumThemeExtractor.paletteForDemoCover(coverId)
            coverId != null ->
                DynamicAlbumThemeExtractor.cachedOrNull(coverId) ?: fallbackPalette
            else -> fallbackPalette
        }
    }
    val metadataLine = buildFeaturedMetadata(album)
    val headlineLabel = if (featured.isRediscovery) {
        stringResource(R.string.cat_home_featured_headline_rediscover)
    } else {
        stringResource(R.string.cat_home_featured_headline_featured)
    }
    val reasonText = localizedFeaturedReason(featured)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Text(
            text = stringResource(R.string.cat_home_featured_section_title),
            style = AmpTextStyles.Title2,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(horizontal = AmpSpacing.Md)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AmpSpacing.Md)
                .clip(AmpRadii.LargeShape)
                .drawBehind {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                cardPalette.ambientTop,
                                AmpColors.Surface1,
                                AmpColors.Surface1
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                }
                .border(1.dp, AmpColors.Hairline, AmpRadii.LargeShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.cat_a11y_open_album, album.title),
                    onClick = onAlbumClick
                )
                .padding(AmpSpacing.Md)
                .testTag("home_featured_card"),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    coverArtId = album.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = stringResource(R.string.cat_a11y_album_cover, album.title),
                    cornerRadius = AmpRadii.Medium,
                    modifier = Modifier.size(FeaturedArtworkSize)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
                ) {
                    if (headlineLabel.isNotBlank()) {
                        Text(
                            text = headlineLabel,
                            style = AmpTextStyles.Caption1.copy(fontWeight = FontWeight.SemiBold),
                            color = cardPalette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = album.title,
                        style = AmpTextStyles.Title3,
                        color = AmpColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = album.artist,
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (metadataLine.isNotEmpty()) {
                        Text(
                            text = metadataLine,
                            style = AmpTextStyles.Footnote.tabular(),
                            color = AmpColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (reasonText.isNotBlank()) {
                Text(
                    text = reasonText,
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onPlayClick,
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cardPalette.accent,
                    contentColor = cardPalette.onAccent
                ),
                contentPadding = PaddingValues(
                    horizontal = AmpSpacing.Lg,
                    vertical = AmpSpacing.Sm
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_featured_play")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xxs))
                Text(
                    text = stringResource(R.string.cat_action_play),
                    style = AmpTextStyles.Headline
                )
            }
        }
    }
}

@Composable
private fun localizedFeaturedReason(featured: FeaturedAlbumPick): String {
    val album = featured.album
    return when (featured.reasonKind) {
        FeaturedReasonKind.ARTIST_AFFINITY -> stringResource(
            R.string.cat_home_featured_reason_artist_affinity,
            featured.reasonArg ?: album.artist
        )
        FeaturedReasonKind.GENRE_AFFINITY -> {
            val genre = featured.reasonArg ?: album.genre
            if (!genre.isNullOrBlank()) {
                stringResource(R.string.cat_home_featured_reason_genre_affinity, genre)
            } else {
                stringResource(R.string.cat_home_featured_reason_library_classic)
            }
        }
        FeaturedReasonKind.STARRED_ALBUM -> stringResource(R.string.cat_home_featured_reason_starred)
        FeaturedReasonKind.GENRE_HIGHLIGHT -> {
            val genre = featured.reasonArg ?: album.genre
            if (!genre.isNullOrBlank()) {
                stringResource(R.string.cat_home_featured_reason_genre_highlight, genre)
            } else {
                stringResource(R.string.cat_home_featured_reason_library_classic)
            }
        }
        FeaturedReasonKind.YEAR_CLASSIC -> {
            val year = featured.reasonArg ?: album.year?.toString()
            if (!year.isNullOrBlank()) {
                stringResource(R.string.cat_home_featured_reason_year_classic, year)
            } else {
                stringResource(R.string.cat_home_featured_reason_library_classic)
            }
        }
        FeaturedReasonKind.LIBRARY_CLASSIC -> stringResource(R.string.cat_home_featured_reason_library_classic)
    }
}

@Composable
private fun buildFeaturedMetadata(album: Album): String {
    val trackLabel = if (album.songCount > 0) {
        if (album.songCount == 1) {
            stringResource(R.string.cat_count_track_one)
        } else {
            stringResource(R.string.cat_count_track_many, album.songCount)
        }
    } else {
        null
    }
    return buildList {
        album.year?.takeIf { it > 0 }?.let { add(it.toString()) }
        if (trackLabel != null) add(trackLabel)
    }.joinToString(" · ")
}
