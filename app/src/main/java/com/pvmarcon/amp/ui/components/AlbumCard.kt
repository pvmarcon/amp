package com.pvmarcon.amp.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

/**
 * Square album card for horizontal carousels (`artworkSize = 152.dp`) and responsive grids
 * (`artworkSize = null` to fill available column width).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverArtUrl: String? = null,
    artworkSize: Dp? = 152.dp,
    showYear: Boolean = false,
    testTagPrefix: String = "album_card",
    onLongClick: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val containerModifier = if (artworkSize != null) {
        modifier.width(artworkSize)
    } else {
        modifier.fillMaxWidth()
    }

    val artworkModifier = if (artworkSize != null) {
        Modifier.size(artworkSize)
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    }

    val subtitle = if (showYear && album.year != null) {
        "${album.artist} · ${album.year}"
    } else {
        album.artist
    }

    Column(
        modifier = containerModifier
            .semantics(mergeDescendants = true) {}
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Abrir álbum ${album.title}",
                onLongClickLabel = onLongClick?.let { "Mais ações para ${album.title}" },
                onClick = onClick,
                onLongClick = onLongClick?.let { cb ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            )
            .testTag("${testTagPrefix}_${album.id}"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        ArtworkImage(
            coverArtId = album.coverArtId,
            coverArtUrl = coverArtUrl,
            contentDescription = "Capa de ${album.title}",
            cornerRadius = AmpRadii.Medium,
            modifier = artworkModifier
        )

        Column(
            modifier = Modifier.padding(bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = album.title,
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
