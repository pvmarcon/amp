package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

@Composable
internal fun NowPlayingTopBar(
    albumTitle: String,
    song: Song,
    onCollapse: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenTrackMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = AmpSpacing.Xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(AmpRadii.PillShape)
                .background(AmpColors.TextTertiary)
                .testTag("now_playing_drag_handle")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_collapse")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.ps_now_playing_collapse_cd),
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }

            val albumId = song.albumId
            val albumDisplay = albumTitle.ifBlank { song.artist }
            val goToAlbumLabel = stringResource(R.string.ps_now_playing_go_to_album_cd, albumDisplay)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.SmallShape)
                    .then(
                        if (albumId != null) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = goToAlbumLabel
                            ) { onOpenAlbum(albumId) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = AmpSpacing.Xs)
                    .testTag("now_playing_top_album"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.ps_now_playing_playing_from),
                    style = AmpTextStyles.Caption1,
                    color = AmpColors.TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = albumDisplay,
                    style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onOpenTrackMenu,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_more")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.ps_now_playing_more_options_cd),
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
internal fun ActiveQualityBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(AmpRadii.PillShape)
            .background(AmpColors.Surface2)
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.PillShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Caption2.tabular(),
            color = AmpColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun NowPlayingModeBar(
    activeMode: NowPlayingMode,
    onSelectMode: (NowPlayingMode) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeTabButton(
            icon = Icons.Rounded.Album,
            label = stringResource(R.string.ps_now_playing_tab_player),
            isSelected = activeMode == NowPlayingMode.PLAYER,
            accentColor = dynamicColors.accent,
            onClick = { onSelectMode(NowPlayingMode.PLAYER) },
            testTag = "now_playing_tab_player"
        )
        ModeTabButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            label = stringResource(R.string.ps_now_playing_tab_queue),
            isSelected = activeMode == NowPlayingMode.QUEUE,
            accentColor = dynamicColors.accent,
            onClick = { onSelectMode(NowPlayingMode.QUEUE) },
            testTag = "now_playing_tab_queue"
        )
    }
}

@Composable
private fun ModeTabButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val tint = if (isSelected) accentColor else AmpColors.TextSecondary
    val bgColor = if (isSelected) accentColor.copy(alpha = 0.14f) else Color.Transparent

    Row(
        modifier = Modifier
            .defaultMinSize(minWidth = AmpSpacing.TouchTargetMin, minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.PillShape)
            .background(bgColor)
            .semantics(mergeDescendants = true) {
                selected = isSelected
            }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Footnote.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint
        )
    }
}
