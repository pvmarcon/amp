package com.pvmarcon.amp.ui.screens.search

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
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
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
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchTrackActionsSheet(
    song: Song,
    coverArtUrl: String?,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onStartInstantMix: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        dragHandle = { BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary) },
        modifier = Modifier.testTag("search_track_actions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Md)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                ArtworkImage(
                    coverArtId = song.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = null,
                    cornerRadius = AmpRadii.Small,
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = AmpTextStyles.Headline,
                        color = AmpColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                color = AmpColors.Hairline
            )

            SearchSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = stringResource(R.string.cat_action_play_next),
                onClick = onPlayNext,
                testTag = "search_track_action_play_next"
            )
            SearchSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = stringResource(R.string.cat_action_add_to_queue),
                onClick = onAddToQueue,
                testTag = "search_track_action_add_queue"
            )

            val albumId = song.albumId?.takeIf { it.isNotBlank() }
            if (albumId != null) {
                SearchSheetActionRow(
                    icon = Icons.Rounded.Album,
                    label = stringResource(R.string.cat_action_go_to_album),
                    onClick = { onOpenAlbum(albumId) },
                    testTag = "search_track_action_open_album"
                )
            }

            val artistId = song.artistId?.takeIf { it.isNotBlank() }
            if (artistId != null) {
                SearchSheetActionRow(
                    icon = Icons.Rounded.Person,
                    label = stringResource(R.string.cat_action_go_to_artist),
                    onClick = { onOpenArtist(artistId) },
                    testTag = "search_track_action_open_artist"
                )
            }

            SearchSheetActionRow(
                icon = Icons.Rounded.Radio,
                label = stringResource(R.string.cat_action_start_station),
                onClick = onStartInstantMix,
                testTag = "search_track_action_instant_mix"
            )
        }
    }
}

@Composable
private fun SearchSheetActionRow(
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
            color = AmpColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
