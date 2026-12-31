package com.pvmarcon.amp.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.ui.share.LyricsShareBottomSheet
import com.pvmarcon.amp.ui.share.ShareCardBottomSheet
import com.pvmarcon.amp.ui.share.ShareCardData
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

enum class NowPlayingMode {
    PLAYER,
    QUEUE
}

@Composable
fun NowPlayingScreen(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAlbum: (String) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    viewModel: NowPlayingViewModel = hiltViewModel()
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val downloadedSongIds by viewModel.downloadedSongIds.collectAsStateWithLifecycle()
    val isDemoMode by viewModel.isDemoMode.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val song = playbackState.currentSong ?: return

    var activeMode by remember { mutableStateOf(NowPlayingMode.PLAYER) }
    var isLyricsExpanded by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showLyricsShareSheet by remember { mutableStateOf(false) }
    var showTrackMenuSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dismissVelocityPx = with(density) { 750.dp.toPx() }
    val latestOnCollapse by rememberUpdatedState(onCollapse)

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

    val swipeDownModifier = Modifier.pointerInput(reducedMotion) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = {
                velocityTracker.resetTracking()
            },
            onVerticalDrag = { change, dragAmount ->
                if (dragAmount > 0f || dragOffsetY.value > 0f) {
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    coroutineScope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                    }
                }
            },
            onDragEnd = {
                val velocityY = velocityTracker.calculateVelocity().y
                val shouldCollapse = dragOffsetY.value >= dismissThresholdPx ||
                    (dragOffsetY.value > 24f && velocityY >= dismissVelocityPx)
                if (shouldCollapse) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestOnCollapse()
                    coroutineScope.launch { dragOffsetY.snapTo(0f) }
                } else {
                    coroutineScope.launch {
                        if (reducedMotion) {
                            dragOffsetY.snapTo(0f)
                        } else {
                            dragOffsetY.animateTo(0f, animationSpec = AmpMotion.standardSpring())
                        }
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    if (reducedMotion) {
                        dragOffsetY.snapTo(0f)
                    } else {
                        dragOffsetY.animateTo(0f, animationSpec = AmpMotion.standardSpring())
                    }
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY.value.coerceAtLeast(0f)
            }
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
                    onCollapse = { isLyricsExpanded = false },
                    onShareLyrics = { showLyricsShareSheet = true }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar with grabber, collapse chevron, clickable album title, and More button
                    NowPlayingTopBar(
                        albumTitle = song.album,
                        song = song,
                        onCollapse = onCollapse,
                        onOpenAlbum = onOpenAlbum,
                        onOpenTrackMenu = { showTrackMenuSheet = true },
                        modifier = swipeDownModifier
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
                                    coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 1000),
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
                                        showFeedback(context.getString(R.string.ps_now_playing_station_created, song.title))
                                    },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenShare = { showShareSheet = true },
                                    onExpandLyrics = { isLyricsExpanded = true },
                                    onShareLyrics = { showLyricsShareSheet = true },
                                    onOpenAlbum = onOpenAlbum,
                                    onOpenArtist = onOpenArtist,
                                    onOpenTrackMenu = { showTrackMenuSheet = true }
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

                    // Bottom mode switcher bar (Player / Queue)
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
                showFeedback(sleepTimerFeedbackMessage(context, mode))
            },
            onCancelTimer = {
                viewModel.cancelSleepTimer()
                showSleepTimerSheet = false
                showFeedback(context.getString(R.string.ps_sleep_timer_feedback_off))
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
                coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 1000)
            ),
            onDismiss = { showShareSheet = false },
            onCreateShareLink = { viewModel.createSongShareUrl(song) }
        )
    }

    if (showLyricsShareSheet) {
        LyricsShareBottomSheet(
            song = song,
            lyrics = lyricsState.lyrics,
            coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 1000),
            isDemoMode = isDemoMode,
            dynamicPalette = dynamicColors,
            onDismiss = { showLyricsShareSheet = false },
            onCreateShareLink = { viewModel.createSongShareUrl(song) }
        )
    }

    if (showTrackMenuSheet) {
        NowPlayingTrackMenuSheet(
            song = song,
            coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 200),
            playlists = playlists,
            isDownloaded = song.id in downloadedSongIds,
            onDismiss = { showTrackMenuSheet = false },
            onGoToAlbum = { albumId ->
                showTrackMenuSheet = false
                onOpenAlbum(albumId)
            },
            onGoToArtist = { artistId ->
                showTrackMenuSheet = false
                onOpenArtist(artistId)
            },
            onAddToPlaylist = { playlist ->
                showTrackMenuSheet = false
                coroutineScope.launch {
                    val result = viewModel.addCurrentSongToPlaylist(playlist.id)
                    if (result.isSuccess) {
                        showFeedback(context.getString(R.string.ps_now_playing_added_to_playlist, playlist.name))
                    } else {
                        showFeedback(context.getString(R.string.ps_now_playing_add_to_playlist_failed))
                    }
                }
            },
            onStartInstantMix = {
                showTrackMenuSheet = false
                viewModel.startInstantMix()
                showFeedback(context.getString(R.string.ps_now_playing_station_created, song.title))
            },
            onDownload = {
                showTrackMenuSheet = false
                coroutineScope.launch {
                    val result = viewModel.downloadCurrentSong()
                    if (result.isSuccess) {
                        showFeedback(context.getString(R.string.ps_now_playing_download_started))
                    } else {
                        showFeedback(context.getString(R.string.ps_now_playing_download_failed))
                    }
                }
            },
            onRemoveDownload = {
                showTrackMenuSheet = false
                coroutineScope.launch {
                    val result = viewModel.removeCurrentSongDownload()
                    if (result.isSuccess) {
                        showFeedback(context.getString(R.string.ps_now_playing_download_removed))
                    } else {
                        showFeedback(context.getString(R.string.ps_now_playing_download_remove_failed))
                    }
                }
            }
        )
    }
}
