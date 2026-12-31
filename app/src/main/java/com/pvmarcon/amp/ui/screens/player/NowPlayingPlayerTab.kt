package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.components.formatDurationMs
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

@Composable
internal fun PlayerModeContent(
    song: Song,
    playbackState: PlaybackState,
    coverArtUrl: String?,
    lyrics: SyncedLyrics?,
    isLoadingLyrics: Boolean,
    activeLyricIndex: Int,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleStar: () -> Unit,
    onStartInstantMix: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenShare: () -> Unit,
    onExpandLyrics: () -> Unit,
    onShareLyrics: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenTrackMenu: () -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    var isDragging by remember(song.id) { mutableStateOf(false) }
    var dragFraction by remember(song.id) { mutableFloatStateOf(0f) }

    val liveFraction = (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val sliderValue = if (isDragging) dragFraction else liveFraction
    val displayPosMs = if (isDragging) (dragFraction * durationMs).toLong() else playbackState.positionMs
    val remainingMs = (durationMs - displayPosMs).coerceAtLeast(0L)
    val qualityLabel = playbackState.activeQualityLabel ?: song.quality.badgeLabel

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = AmpSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(AmpSpacing.Sm))

        // Large square artwork with swipe, double-tap favorite burst, and long-press menu
        NowPlayingArtworkGestureBox(
            song = song,
            coverArtUrl = coverArtUrl,
            isPlaying = playbackState.isPlaying,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onToggleStar = onToggleStar,
            onOpenTrackMenu = onOpenTrackMenu
        )

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        // Track title (links to album), artist (links to artist), and favorite button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val albumId = song.albumId
                val goToAlbumLabel = stringResource(R.string.ps_now_playing_go_to_album_cd, song.album)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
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
                        .padding(bottom = 2.dp)
                        .testTag("now_playing_title_link"),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = song.title,
                        style = AmpTextStyles.Title2,
                        color = AmpColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee()
                    )
                }

                val artistId = song.artistId
                val goToArtistLabel = stringResource(R.string.ps_now_playing_go_to_artist_cd, song.artist)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .then(
                            if (artistId != null) {
                                Modifier.clickable(
                                    role = Role.Button,
                                    onClickLabel = goToArtistLabel
                                ) { onOpenArtist(artistId) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(top = 2.dp)
                        .testTag("now_playing_artist_link"),
                    contentAlignment = Alignment.TopStart
                ) {
                    Text(
                        text = song.artist,
                        style = AmpTextStyles.Callout,
                        color = AmpColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleStar()
                },
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_star")
            ) {
                Icon(
                    imageVector = if (song.isStarred) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (song.isStarred) {
                        stringResource(R.string.ps_now_playing_remove_favorite_cd)
                    } else {
                        stringResource(R.string.ps_now_playing_add_favorite_cd)
                    },
                    tint = if (song.isStarred) dynamicColors.accent else AmpColors.TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Xxs))

        // Scrubber and tabular timestamps with active quality badge
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = sliderValue,
                onValueChange = { fraction ->
                    isDragging = true
                    dragFraction = fraction.coerceIn(0f, 1f)
                },
                onValueChangeFinished = {
                    val targetMs = (dragFraction * durationMs).toLong()
                    isDragging = false
                    onSeekTo(targetMs)
                },
                colors = SliderDefaults.colors(
                    thumbColor = AmpColors.TextPrimary,
                    activeTrackColor = dynamicColors.scrubberActive,
                    inactiveTrackColor = AmpColors.Surface3
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_scrubber")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    style = AmpTextStyles.Caption1.tabular(),
                    color = AmpColors.TextSecondary
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    ActiveQualityBadge(
                        label = qualityLabel,
                        modifier = Modifier.testTag("now_playing_quality_badge")
                    )
                }
                Text(
                    text = "-${formatDurationMs(remainingMs)}",
                    style = AmpTextStyles.Caption1.tabular(),
                    color = AmpColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Sm))

        // Transport controls (Shuffle, Previous, Play/Pause, Next, Repeat)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportToggleButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = if (playbackState.shuffleEnabled) {
                    stringResource(R.string.ps_now_playing_shuffle_off_cd)
                } else {
                    stringResource(R.string.ps_now_playing_shuffle_on_cd)
                },
                isActive = playbackState.shuffleEnabled,
                activeColor = dynamicColors.accent,
                onClick = onToggleShuffle,
                testTag = "now_playing_shuffle"
            )

            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_previous")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.ps_now_playing_previous_cd),
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            val playPauseLabel = if (playbackState.isPlaying) {
                stringResource(R.string.ps_now_playing_pause_cd)
            } else {
                stringResource(R.string.ps_now_playing_play_cd)
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AmpColors.TextPrimary)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = playPauseLabel,
                        onClick = onPlayPause
                    )
                    .testTag("now_playing_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = playPauseLabel,
                    tint = AmpColors.Canvas,
                    modifier = Modifier.size(36.dp)
                )
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.ps_now_playing_next_cd),
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            val repeatActive = playbackState.repeatMode != RepeatMode.OFF
            val repeatIcon = if (playbackState.repeatMode == RepeatMode.ONE) {
                Icons.Rounded.RepeatOne
            } else {
                Icons.Rounded.Repeat
            }
            val repeatDescription = when (playbackState.repeatMode) {
                RepeatMode.OFF -> stringResource(R.string.ps_now_playing_repeat_off_cd)
                RepeatMode.ALL -> stringResource(R.string.ps_now_playing_repeat_all_cd)
                RepeatMode.ONE -> stringResource(R.string.ps_now_playing_repeat_one_cd)
            }

            TransportToggleButton(
                icon = repeatIcon,
                contentDescription = repeatDescription,
                isActive = repeatActive,
                activeColor = dynamicColors.accent,
                onClick = onCycleRepeat,
                testTag = "now_playing_repeat"
            )
        }

        // Secondary action bar: Instant Mix, Sleep Timer & Share (>= 48dp targets)
        val sleepTimer = playbackState.sleepTimer
        val sleepTimerLabel = formatSleepTimerShortLabel(
            sleepTimer = sleepTimer,
            endOfTrackLabel = stringResource(R.string.ps_sleep_timer_short_end)
        )
        val createStationLabel = stringResource(R.string.ps_now_playing_create_station)
        val sleepTimerTitle = stringResource(R.string.ps_sleep_timer_title)
        val shareSongLabel = stringResource(R.string.ps_now_playing_share_cd)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AmpSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryActionPill(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = createStationLabel,
                onClickLabel = createStationLabel,
                testTag = "now_playing_instant_mix",
                onClick = onStartInstantMix,
                label = createStationLabel
            )

            SecondaryActionPill(
                icon = Icons.Rounded.Bedtime,
                contentDescription = if (sleepTimerLabel != null) {
                    stringResource(R.string.ps_sleep_timer_active_cd, sleepTimerLabel)
                } else {
                    sleepTimerTitle
                },
                onClickLabel = sleepTimerTitle,
                testTag = "now_playing_sleep_timer",
                onClick = onOpenSleepTimer,
                label = sleepTimerLabel,
                isActive = sleepTimer.isActive,
                activeAccent = dynamicColors.accent,
                tabularLabel = true
            )

            SecondaryActionPill(
                icon = Icons.Rounded.Share,
                contentDescription = shareSongLabel,
                onClickLabel = shareSongLabel,
                testTag = "now_playing_share",
                onClick = onOpenShare
            )
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Lg))

        // Spotify-style inline expandable lyrics card
        NowPlayingLyricsCard(
            lyrics = lyrics,
            isLoadingLyrics = isLoadingLyrics,
            activeLyricIndex = activeLyricIndex,
            onExpand = onExpandLyrics,
            onShareLyrics = onShareLyrics
        )

        Spacer(modifier = Modifier.height(AmpSpacing.Md))
    }
}

@Composable
private fun SecondaryActionPill(
    icon: ImageVector,
    contentDescription: String,
    onClickLabel: String,
    testTag: String,
    onClick: () -> Unit,
    label: String? = null,
    isActive: Boolean = false,
    activeAccent: Color = AmpColors.TextPrimary,
    tabularLabel: Boolean = false
) {
    val contentTint = if (isActive) activeAccent else AmpColors.TextPrimary
    Row(
        modifier = Modifier
            .defaultMinSize(minWidth = AmpSpacing.TouchTargetMin, minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.PillShape)
            .background(if (isActive) activeAccent.copy(alpha = 0.16f) else AmpColors.Surface2.copy(alpha = 0.7f))
            .border(
                width = 1.dp,
                color = if (isActive) activeAccent.copy(alpha = 0.4f) else AmpColors.Hairline,
                shape = AmpRadii.PillShape
            )
            .semantics(mergeDescendants = true) {}
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentTint,
            modifier = Modifier.size(18.dp)
        )
        if (label != null) {
            val baseStyle = AmpTextStyles.Footnote.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            )
            Text(
                text = label,
                style = if (tabularLabel) baseStyle.tabular() else baseStyle,
                color = contentTint
            )
        }
    }
}

@Composable
private fun TransportToggleButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(AmpSpacing.TouchTargetMin)
                .testTag(testTag)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isActive) activeColor else AmpColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (isActive) activeColor else Color.Transparent)
                )
            }
        }
    }
}
