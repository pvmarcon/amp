package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

private val QuickGridItemHeight = 56.dp

/**
 * 2x3 compact shortcut grid at the top of Home for fast access to recently played albums.
 */
@Composable
fun HomeQuickGridSection(
    albums: List<Album>,
    coverArtUrlProvider: (String?) -> String?,
    onAlbumClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = albums.take(6).chunked(2)
    if (rows.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md)
            .testTag("home_quick_grid"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        rows.forEach { rowAlbums ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
            ) {
                rowAlbums.forEach { album ->
                    QuickGridAlbumPill(
                        album = album,
                        coverArtUrl = coverArtUrlProvider(album.coverArtId),
                        onClick = { onAlbumClick(album.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowAlbums.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickGridAlbumPill(
    album: Album,
    coverArtUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(QuickGridItemHeight)
            .clip(AmpRadii.SmallShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Hairline, AmpRadii.SmallShape)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cat_a11y_open_album, album.title),
                onClick = onClick
            )
            .testTag("home_quick_grid_item_${album.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            coverArtId = album.coverArtId,
            coverArtUrl = coverArtUrl,
            contentDescription = null,
            cornerRadius = 0.dp,
            modifier = Modifier.size(QuickGridItemHeight)
        )

        Text(
            text = album.title,
            style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold),
            color = AmpColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
    }
}
