package com.pvmarcon.amp.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.ui.components.AudioQualityBadge
import com.pvmarcon.amp.ui.share.ShareCardBottomSheet
import com.pvmarcon.amp.ui.share.ShareCardData
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
import com.pvmarcon.amp.ui.theme.tabular
import kotlinx.coroutines.launch

enum class NowPlayingMode {
    PLAYER,
    QUEUE
}

@Composable
fun NowPlayingScreen(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NowPlayingViewModel = hiltViewModel()
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val song = playbackState.currentSong ?: return

    var activeMode by remember { mutableStateOf(NowPlayingMode.PLAYER) }
    var isLyricsExpanded by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = isLyricsExpanded) {
        isLyricsExpanded = false
    }

    val activeLyricIndex = remember(lyricsState.lyrics, playbackState.positionMs) {
        lyricsState.lyrics?.let { LrcParser.findActiveLineIndex(it, playbackState.positionMs) } ?: -1
    }

    val showFeedback: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to dynamicColors.ambientTop,
                        0.55f to dynamicColors.ambientBottom,
                        1.0f to AmpColors.Canvas
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_screen")
    ) {
        AnimatedContent(
            targetState = isLyricsExpanded,
            transitionSpec = {
                val duration = if (reducedMotion) {
                    AmpMotion.ReducedMotionDurationMs
                } else {
                    AmpMotion.TransitionDurationMs
                }
                fadeIn(tween(duration, easing = AmpMotion.AmpEasing)) togetherWith
                    fadeOut(tween(duration / 2, easing = AmpMotion.AmpEasing))
            },
            label = "now_playing_lyrics_expanded"
        ) { expanded ->
            if (expanded) {
                LyricsModeContent(
                    song = song,
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 200),
                    onPlayPause = viewModel::playPause,
                    onSeekTo = viewModel::seekTo,
                    onCollapse = { isLyricsExpanded = false }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar with collapse chevron, album title, and audio quality badge
                    NowPlayingTopBar(
                        albumTitle = song.album,
                        song = song,
                        activeQualityLabel = playbackState.activeQualityLabel,
                        onCollapse = onCollapse
                    )

                    // Main content area switching between Player (with inline Lyrics Card) and Queue
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnimatedContent(
                            targetState = activeMode,
                            transitionSpec = {
                                val duration = if (reducedMotion) {
                                    AmpMotion.ReducedMotionDurationMs
                                } else {
                                    AmpMotion.TransitionDurationMs
                                }
                                fadeIn(tween(duration, easing = AmpMotion.AmpEasing)) togetherWith
                                    fadeOut(tween(duration / 2, easing = AmpMotion.AmpEasing))
                            },
                            label = "now_playing_mode"
                        ) { mode ->
                            when (mode) {
                                NowPlayingMode.PLAYER -> PlayerModeContent(
                                    song = song,
                                    playbackState = playbackState,
                                    coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 800),
                                    lyrics = lyricsState.lyrics,
                                    isLoadingLyrics = lyricsState.isLoading,
                                    activeLyricIndex = activeLyricIndex,
                                    onPlayPause = viewModel::playPause,
                                    onSkipNext = viewModel::skipNext,
                                    onSkipPrevious = viewModel::skipPrevious,
                                    onSeekTo = viewModel::seekTo,
                                    onToggleShuffle = viewModel::toggleShuffle,
                                    onCycleRepeat = viewModel::cycleRepeatMode,
                                    onToggleStar = viewModel::toggleStar,
                                    onStartInstantMix = {
                                        viewModel.startInstantMix()
                                        showFeedback("Estação criada com base em \"${song.title}\"")
                                    },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenShare = { showShareSheet = true },
                                    onExpandLyrics = { isLyricsExpanded = true }
                                )

                                NowPlayingMode.QUEUE -> QueueModeContent(
                                    playbackState = playbackState,
                                    coverArtUrlBuilder = { id -> viewModel.buildCoverArtUrl(id, sizePx = 200) },
                                    onPlayIndex = viewModel::playQueueIndex,
                                    onReorder = viewModel::reorderQueue,
                                    onRemove = viewModel::removeFromQueue
                                )
                            }
                        }
                    }

                    // Bottom mode switcher bar (Player / Fila)
                    NowPlayingModeBar(
                        activeMode = activeMode,
                        onSelectMode = { activeMode = it }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp, start = AmpSpacing.Md, end = AmpSpacing.Md)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                shape = AmpRadii.MediumShape
            )
        }
    }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            sleepTimer = playbackState.sleepTimer,
            onDismiss = { showSleepTimerSheet = false },
            onSelectMode = { mode ->
                viewModel.setSleepTimer(mode)
                showSleepTimerSheet = false
                showFeedback(sleepTimerFeedbackMessage(mode))
            },
            onCancelTimer = {
                viewModel.cancelSleepTimer()
                showSleepTimerSheet = false
                showFeedback("Temporizador desativado")
            }
        )
    }

    if (showShareSheet) {
        ShareCardBottomSheet(
            data = ShareCardData(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                qualityBadge = playbackState.activeQualityLabel ?: song.quality.badgeLabel,
                coverArtId = song.coverArtId,
                coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 800)
            ),
            onDismiss = { showShareSheet = false },
            onCreateShareLink = { viewModel.createSongShareUrl(song) }
        )
    }
}

@Composable
private fun NowPlayingTopBar(
    albumTitle: String,
    song: Song,
    activeQualityLabel: String?,
    onCollapse: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs),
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
                contentDescription = "Minimizar reprodutor",
                tint = AmpColors.TextPrimary,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = AmpSpacing.Xs),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Tocando de",
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary,
                maxLines = 1
            )
            Text(
                text = albumTitle.ifBlank { song.artist },
                style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier.defaultMinSize(minWidth = AmpSpacing.TouchTargetMin),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (activeQualityLabel?.startsWith("Offline", ignoreCase = true) == true) {
                ActiveQualityBadge(label = "OFFLINE")
            } else {
                AudioQualityBadge(quality = song.quality, compact = true)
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
private fun NowPlayingModeBar(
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
            label = "Player",
            isSelected = activeMode == NowPlayingMode.PLAYER,
            accentColor = dynamicColors.accent,
            onClick = { onSelectMode(NowPlayingMode.PLAYER) },
            testTag = "now_playing_tab_player"
        )
        ModeTabButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            label = "Fila",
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
