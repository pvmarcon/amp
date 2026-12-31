package com.pvmarcon.amp.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingTrackMenuSheet(
    song: Song,
    coverArtUrl: String?,
    playlists: List<Playlist>,
    isDownloaded: Boolean,
    onDismiss: () -> Unit,
    onGoToAlbum: (String) -> Unit,
    onGoToArtist: (String) -> Unit,
    onAddToPlaylist: (Playlist) -> Unit,
    onStartInstantMix: () -> Unit,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit
) {
    var showPlaylists by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Lg)
                .testTag("now_playing_track_menu_sheet")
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
                        text = if (song.album.isNotBlank()) "${song.artist} · ${song.album}" else song.artist,
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                thickness = 0.5.dp,
                color = AmpColors.Hairline
            )

            song.albumId?.let { albumId ->
                TrackMenuActionRow(
                    icon = Icons.Rounded.Album,
                    label = stringResource(R.string.ps_track_menu_go_album),
                    testTag = "now_playing_menu_go_album",
                    onClick = { onGoToAlbum(albumId) }
                )
            }

            song.artistId?.let { artistId ->
                TrackMenuActionRow(
                    icon = Icons.Rounded.Person,
                    label = stringResource(R.string.ps_track_menu_go_artist),
                    testTag = "now_playing_menu_go_artist",
                    onClick = { onGoToArtist(artistId) }
                )
            }

            TrackMenuActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = stringResource(R.string.ps_track_menu_add_playlist),
                trailingIcon = if (showPlaylists) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                testTag = "now_playing_menu_add_playlist",
                onClick = { showPlaylists = !showPlaylists }
            )

            AnimatedVisibility(visible = showPlaylists) {
                if (playlists.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ps_track_menu_no_playlists),
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary,
                        modifier = Modifier.padding(
                            start = 60.dp,
                            end = AmpSpacing.Lg,
                            top = AmpSpacing.Xs,
                            bottom = AmpSpacing.Sm
                        )
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .testTag("now_playing_menu_playlist_list")
                    ) {
                        items(
                            items = playlists,
                            key = { it.id },
                            contentType = { "playlist_picker_row" }
                        ) { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                                    .semantics(mergeDescendants = true) {}
                                    .clickable(role = Role.Button) { onAddToPlaylist(playlist) }
                                    .padding(
                                        start = 52.dp,
                                        end = AmpSpacing.Lg,
                                        top = AmpSpacing.Xs,
                                        bottom = AmpSpacing.Xs
                                    )
                                    .testTag("now_playing_menu_playlist_${playlist.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = AmpColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = playlist.name,
                                    style = AmpTextStyles.Subhead,
                                    color = AmpColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${playlist.songCount}",
                                    style = AmpTextStyles.Footnote.tabular(),
                                    color = AmpColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            TrackMenuActionRow(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.ps_now_playing_create_station),
                testTag = "now_playing_menu_instant_mix",
                onClick = onStartInstantMix
            )

            if (isDownloaded) {
                TrackMenuActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.ps_track_menu_remove_download),
                    tint = AmpColors.Error,
                    testTag = "now_playing_menu_download",
                    onClick = onRemoveDownload
                )
            } else {
                TrackMenuActionRow(
                    icon = Icons.Rounded.Download,
                    label = stringResource(R.string.ps_track_menu_download_track),
                    testTag = "now_playing_menu_download",
                    onClick = onDownload
                )
            }
        }
    }
}

@Composable
private fun TrackMenuActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    tint: Color = AmpColors.TextPrimary,
    trailingIcon: ImageVector? = null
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
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Body,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = AmpColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
