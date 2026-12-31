package com.pvmarcon.amp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

/**
 * Dark-First quick actions bottom sheet opened on AlbumCard long-press.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumQuickActionsSheet(
    album: Album,
    coverArtUrl: String?,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onOpenAlbum: () -> Unit
) {
    val subtitle = if (album.year != null && album.year > 0) {
        "${album.artist} · ${album.year}"
    } else {
        album.artist
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Md)
                .testTag("album_quick_actions_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                ArtworkImage(
                    coverArtId = album.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = null,
                    cornerRadius = AmpRadii.Small,
                    modifier = Modifier.size(48.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.title,
                        style = AmpTextStyles.Headline,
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

            HorizontalDivider(color = AmpColors.Hairline)

            AlbumQuickActionRow(
                icon = Icons.Rounded.PlayArrow,
                label = stringResource(R.string.action_play_track),
                onClick = onPlay,
                testTag = "album_quick_action_play"
            )
            AlbumQuickActionRow(
                icon = Icons.Rounded.Shuffle,
                label = stringResource(R.string.action_shuffle),
                onClick = onShuffle,
                testTag = "album_quick_action_shuffle"
            )
            AlbumQuickActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.action_add_to_queue),
                onClick = onAddToQueue,
                testTag = "album_quick_action_add_queue"
            )
            AlbumQuickActionRow(
                icon = Icons.Rounded.Download,
                label = stringResource(R.string.album_action_download),
                onClick = onDownload,
                testTag = "album_quick_action_download"
            )
            AlbumQuickActionRow(
                icon = Icons.Rounded.Album,
                label = stringResource(R.string.album_action_open),
                onClick = onOpenAlbum,
                testTag = "album_quick_action_open_album"
            )
        }
    }
}

@Composable
private fun AlbumQuickActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmpColors.TextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Body,
            color = AmpColors.TextPrimary
        )
    }
}
