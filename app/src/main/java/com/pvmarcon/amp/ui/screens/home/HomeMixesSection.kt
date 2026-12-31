package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.GeneratedMix
import com.pvmarcon.amp.domain.model.MixCategory
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

private val MixCardWidth = 168.dp
private val MixCardHeight = 216.dp
private val MixArtworkSize = 84.dp

private data class MixCardStyle(
    val gradientStart: Color,
    val gradientEnd: Color,
    val badgeColor: Color
)

private val EditorialMixStyles = listOf(
    MixCardStyle(
        gradientStart = Color(0xFF341422),
        gradientEnd = Color(0xFF141115),
        badgeColor = Color(0xFFFF7A8A)
    ),
    MixCardStyle(
        gradientStart = Color(0xFF12263A),
        gradientEnd = Color(0xFF0E1319),
        badgeColor = Color(0xFF7CC4FA)
    ),
    MixCardStyle(
        gradientStart = Color(0xFF122E25),
        gradientEnd = Color(0xFF0E1513),
        badgeColor = Color(0xFF6EE7B7)
    ),
    MixCardStyle(
        gradientStart = Color(0xFF28173A),
        gradientEnd = Color(0xFF120F18),
        badgeColor = Color(0xFFD8B4FE)
    ),
    MixCardStyle(
        gradientStart = Color(0xFF33220E),
        gradientEnd = Color(0xFF15120E),
        badgeColor = Color(0xFFFCD34D)
    )
)

/**
 * Editorial 3:4 personalized mixes shelf ("Mixes for you").
 */
@Composable
fun HomeMixesSection(
    mixes: List<GeneratedMix>,
    coverArtUrlProvider: (String?) -> String?,
    onMixClick: (GeneratedMix) -> Unit,
    modifier: Modifier = Modifier
) {
    if (mixes.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Text(
            text = stringResource(R.string.cat_home_mixes_section_title),
            style = AmpTextStyles.Title2,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(horizontal = AmpSpacing.Md)
        )

        LazyRow(
            modifier = Modifier.testTag("home_mixes_row"),
            contentPadding = PaddingValues(horizontal = AmpSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            itemsIndexed(
                items = mixes,
                key = { _, mix -> mix.id },
                contentType = { _, _ -> "editorial_mix_card" }
            ) { index, mix ->
                EditorialMixCard(
                    mix = mix,
                    styleIndex = index,
                    coverArtUrl = coverArtUrlProvider(mix.coverArtId),
                    onClick = { onMixClick(mix) }
                )
            }
        }
    }
}

@Composable
private fun EditorialMixCard(
    mix: GeneratedMix,
    styleIndex: Int,
    coverArtUrl: String?,
    onClick: () -> Unit
) {
    val style = remember(mix.category, styleIndex) {
        val offset = when (mix.category) {
            MixCategory.DAILY_MIX -> 0
            MixCategory.REDISCOVERY -> 2
            MixCategory.ARTIST_FOCUS -> 3
        }
        EditorialMixStyles[(styleIndex + offset) % EditorialMixStyles.size]
    }
    val categoryLabel = when (mix.category) {
        MixCategory.DAILY_MIX -> stringResource(R.string.cat_home_mix_category_daily)
        MixCategory.REDISCOVERY -> stringResource(R.string.cat_home_mix_category_rediscovery)
        MixCategory.ARTIST_FOCUS -> stringResource(R.string.cat_home_mix_category_artist_focus)
    }
    val mixTitle = localizedMixTitle(mix)
    val mixSubtitle = localizedMixSubtitle(mix)

    Column(
        modifier = Modifier
            .width(MixCardWidth)
            .height(MixCardHeight)
            .clip(AmpRadii.MediumShape)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(style.gradientStart, style.gradientEnd),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.4f, size.height)
                    )
                )
            }
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cat_home_mix_play_cd, mixTitle),
                onClick = onClick
            )
            .padding(AmpSpacing.Sm)
            .testTag("home_mix_${mix.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            ArtworkImage(
                coverArtId = mix.coverArtId,
                coverArtUrl = coverArtUrl,
                contentDescription = null,
                cornerRadius = AmpRadii.Small,
                modifier = Modifier.size(MixArtworkSize)
            )

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(AmpRadii.PillShape)
                    .background(Color.Black.copy(alpha = 0.48f))
                    .border(1.dp, AmpColors.GlassBorder, AmpRadii.PillShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = categoryLabel,
                style = AmpTextStyles.Caption2,
                color = style.badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mixTitle,
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mixSubtitle,
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun localizedMixTitle(mix: GeneratedMix): String = when (mix.category) {
    MixCategory.DAILY_MIX -> stringResource(R.string.cat_home_mix_title_daily)
    MixCategory.REDISCOVERY -> stringResource(R.string.cat_home_mix_title_rediscovery)
    MixCategory.ARTIST_FOCUS -> {
        val artistName = mix.focusArtistName?.takeIf { it.isNotBlank() }
        if (artistName != null) {
            stringResource(R.string.cat_home_mix_title_artist_focus, artistName)
        } else {
            mix.title
        }
    }
}

@Composable
private fun localizedMixSubtitle(mix: GeneratedMix): String = when (mix.category) {
    MixCategory.DAILY_MIX -> when (mix.featuredArtists.size) {
        0 -> stringResource(R.string.cat_home_mix_subtitle_picked)
        1 -> stringResource(R.string.cat_home_mix_subtitle_featuring_1, mix.featuredArtists[0])
        2 -> stringResource(
            R.string.cat_home_mix_subtitle_featuring_2,
            mix.featuredArtists[0],
            mix.featuredArtists[1]
        )
        else -> stringResource(
            R.string.cat_home_mix_subtitle_featuring_more,
            mix.featuredArtists[0],
            mix.featuredArtists[1]
        )
    }
    MixCategory.REDISCOVERY -> stringResource(R.string.cat_home_mix_subtitle_rediscovery)
    MixCategory.ARTIST_FOCUS -> {
        val artistName = mix.focusArtistName?.takeIf { it.isNotBlank() }
        if (artistName != null) {
            stringResource(R.string.cat_home_mix_subtitle_artist_focus, artistName)
        } else {
            mix.subtitle
        }
    }
}
