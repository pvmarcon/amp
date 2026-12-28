package com.pvmarcon.amp.ui.screens.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.SleepTimerState
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.components.AudioQualityBadge
import com.pvmarcon.amp.ui.components.formatDurationMs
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
    LYRICS,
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
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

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
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with collapse chevron, album title, and audio quality badge
            NowPlayingTopBar(
                albumTitle = song.album,
                song = song,
                activeQualityLabel = playbackState.activeQualityLabel,
                onCollapse = onCollapse
            )

            // Main content area switching between Player, Synced Lyrics, and Queue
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
                            onOpenShare = { showShareSheet = true }
                        )

                        NowPlayingMode.LYRICS -> LyricsModeContent(
                            song = song,
                            playbackState = playbackState,
                            lyricsState = lyricsState,
                            coverArtUrl = viewModel.buildCoverArtUrl(song.coverArtId, sizePx = 200),
                            onPlayPause = viewModel::playPause,
                            onSeekTo = viewModel::seekTo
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

            // Bottom mode switcher bar
            NowPlayingModeBar(
                activeMode = activeMode,
                onSelectMode = { activeMode = it }
            )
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
        SleepTimerSheet(
            sleepTimer = playbackState.sleepTimer,
            onDismiss = { showSleepTimerSheet = false },
            onSelectMode = { mode ->
                viewModel.setSleepTimer(mode)
                showSleepTimerSheet = false
                val feedback = when (mode) {
                    SleepTimerMode.MINUTES_15 -> "Temporizador definido para 15 minutos"
                    SleepTimerMode.MINUTES_30 -> "Temporizador definido para 30 minutos"
                    SleepTimerMode.MINUTES_60 -> "Temporizador definido para 60 minutos"
                    SleepTimerMode.END_OF_TRACK -> "Reprodução pausará no fim da faixa"
                    SleepTimerMode.OFF -> "Temporizador desativado"
                }
                showFeedback(feedback)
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
            onDismiss = { showShareSheet = false }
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
private fun ActiveQualityBadge(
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
private fun PlayerModeContent(
    song: Song,
    playbackState: PlaybackState,
    coverArtUrl: String?,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleStar: () -> Unit,
    onStartInstantMix: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenShare: () -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current

    val artworkScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.88f,
        animationSpec = if (reducedMotion) snap() else AmpMotion.standardSpring(),
        label = "artwork_scale"
    )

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
            .padding(horizontal = AmpSpacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        // Large square artwork with smooth scale animation in graphicsLayer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentAlignment = Alignment.Center
        ) {
            ArtworkImage(
                coverArtId = song.coverArtId,
                coverArtUrl = coverArtUrl,
                contentDescription = "Capa de ${song.album}",
                cornerRadius = AmpRadii.Large,
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artworkScale
                        scaleY = artworkScale
                    }
                    .shadow(elevation = 24.dp, shape = AmpRadii.LargeShape)
            )
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        // Track title, artist, and favorite button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = song.title,
                    style = AmpTextStyles.Title2,
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = song.artist,
                    style = AmpTextStyles.Callout,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                        "Remover dos favoritos"
                    } else {
                        "Adicionar aos favoritos"
                    },
                    tint = if (song.isStarred) dynamicColors.accent else AmpColors.TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Xs))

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
                    "Desativar modo aleatório"
                } else {
                    "Ativar modo aleatório"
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
                    contentDescription = "Faixa anterior",
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AmpColors.TextPrimary)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (playbackState.isPlaying) "Pausar" else "Tocar",
                        onClick = onPlayPause
                    )
                    .testTag("now_playing_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                if (playbackState.isBuffering) {
                    CircularProgressIndicator(
                        color = AmpColors.Canvas,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (playbackState.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (playbackState.isPlaying) "Pausar" else "Tocar",
                        tint = AmpColors.Canvas,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Próxima faixa",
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
                RepeatMode.OFF -> "Ativar repetição"
                RepeatMode.ALL -> "Repetir tudo ativo. Tocar para repetir uma faixa"
                RepeatMode.ONE -> "Repetir uma faixa ativo. Tocar para desativar"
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

        // Secondary action bar: Instant Mix & Sleep Timer (>= 48dp targets)
        val sleepTimer = playbackState.sleepTimer
        val sleepTimerLabel = when {
            !sleepTimer.isActive -> null
            sleepTimer.mode == SleepTimerMode.END_OF_TRACK -> "Fim"
            sleepTimer.remainingMs != null -> formatDurationMs(sleepTimer.remainingMs)
            else -> null
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AmpSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Md, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = AmpSpacing.TouchTargetMin,
                        minHeight = AmpSpacing.TouchTargetMin
                    )
                    .clip(AmpRadii.PillShape)
                    .background(AmpColors.Surface2.copy(alpha = 0.7f))
                    .border(1.dp, AmpColors.Hairline, AmpRadii.PillShape)
                    .semantics(mergeDescendants = true) {}
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Criar estação",
                        onClick = onStartInstantMix
                    )
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
                    .testTag("now_playing_instant_mix"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Criar estação",
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Criar estação",
                    style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary
                )
            }

            Row(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = AmpSpacing.TouchTargetMin,
                        minHeight = AmpSpacing.TouchTargetMin
                    )
                    .clip(AmpRadii.PillShape)
                    .background(
                        if (sleepTimer.isActive) {
                            dynamicColors.accent.copy(alpha = 0.16f)
                        } else {
                            AmpColors.Surface2.copy(alpha = 0.7f)
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (sleepTimer.isActive) {
                            dynamicColors.accent.copy(alpha = 0.4f)
                        } else {
                            AmpColors.Hairline
                        },
                        shape = AmpRadii.PillShape
                    )
                    .semantics(mergeDescendants = true) {}
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Temporizador de sono",
                        onClick = onOpenSleepTimer
                    )
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
                    .testTag("now_playing_sleep_timer"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = if (sleepTimerLabel != null) {
                        "Temporizador de sono ativo: $sleepTimerLabel"
                    } else {
                        "Temporizador de sono"
                    },
                    tint = if (sleepTimer.isActive) dynamicColors.accent else AmpColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                if (sleepTimerLabel != null) {
                    Text(
                        text = sleepTimerLabel,
                        style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold).tabular(),
                        color = dynamicColors.accent
                    )
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = AmpSpacing.TouchTargetMin,
                        minHeight = AmpSpacing.TouchTargetMin
                    )
                    .clip(AmpRadii.PillShape)
                    .background(AmpColors.Surface2.copy(alpha = 0.7f))
                    .border(1.dp, AmpColors.Hairline, AmpRadii.PillShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Compartilhar música",
                        onClick = onOpenShare
                    )
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
                    .testTag("now_playing_share"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Compartilhar música",
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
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

@Composable
private fun LyricsModeContent(
    song: Song,
    playbackState: PlaybackState,
    lyricsState: LyricsUiState,
    coverArtUrl: String?,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AmpSpacing.Md)
    ) {
        // Compact header with current track and play/pause
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = AmpSpacing.Xs),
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
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("now_playing_lyrics_play_pause")
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pausar" else "Tocar",
                    tint = AmpColors.TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        val lyrics = lyricsState.lyrics
        when {
            lyricsState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = dynamicColors.accent)
                }
            }

            lyrics == null || lyrics.lines.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(AmpSpacing.Xl),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = AmpColors.TextTertiary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(AmpSpacing.Sm))
                    Text(
                        text = "Letra indisponível para esta faixa",
                        style = AmpTextStyles.Body,
                        color = AmpColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                val activeLineIndex = remember(lyrics, playbackState.positionMs) {
                    LrcParser.findActiveLineIndex(lyrics, playbackState.positionMs)
                }

                LaunchedEffect(activeLineIndex) {
                    if (lyrics.isSynced && activeLineIndex >= 0) {
                        val targetIndex = (activeLineIndex - 2).coerceAtLeast(0)
                        if (reducedMotion) {
                            listState.scrollToItem(targetIndex)
                        } else {
                            listState.animateScrollToItem(targetIndex)
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("now_playing_lyrics_list"),
                    contentPadding = PaddingValues(vertical = AmpSpacing.Xl),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
                ) {
                    itemsIndexed(
                        items = lyrics.lines,
                        key = { index, line -> "${index}_${line.timeMs}" },
                        contentType = { _, _ -> "lyric_line" }
                    ) { index, line ->
                        val isActive = lyrics.isSynced && index == activeLineIndex
                        val lineAlpha = when {
                            !lyrics.isSynced -> 0.85f
                            isActive -> 1.0f
                            index < activeLineIndex -> 0.36f
                            else -> 0.44f
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AmpRadii.SmallShape)
                                .then(
                                    if (lyrics.isSynced) {
                                        Modifier.clickable(
                                            role = Role.Button,
                                            onClickLabel = "Ir para este verso",
                                            onClick = { onSeekTo(line.timeMs) }
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = AmpSpacing.Xs, vertical = AmpSpacing.Xs)
                                .testTag("now_playing_lyric_line_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                        ) {
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(24.dp)
                                        .clip(AmpRadii.PillShape)
                                        .background(dynamicColors.accent)
                                )
                            }
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    AmpTextStyles.Title2
                                } else {
                                    AmpTextStyles.Title3
                                },
                                color = AmpColors.TextPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        alpha = lineAlpha
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueModeContent(
    playbackState: PlaybackState,
    coverArtUrlBuilder: (String?) -> String?,
    onPlayIndex: (Int) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val haptics = LocalHapticFeedback.current
    val currentSong = playbackState.currentSong
    val queue = playbackState.queue
    val currentIndex = playbackState.currentIndex

    val upcomingSongs = remember(queue, currentIndex) {
        if (currentIndex in queue.indices && currentIndex + 1 < queue.size) {
            queue.subList(currentIndex + 1, queue.size)
        } else {
            emptyList()
        }
    }

    val upcomingKeyed = remember(upcomingSongs) {
        val seen = mutableMapOf<String, Int>()
        upcomingSongs.map { song ->
            val occurrence = seen.getOrDefault(song.id, 0)
            seen[song.id] = occurrence + 1
            "${song.id}#$occurrence" to song
        }
    }

    var draggedItemKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestUpcomingKeyed by rememberUpdatedState(upcomingKeyed)
    val latestCurrentIndex by rememberUpdatedState(currentIndex)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val rowStepPx = with(LocalDensity.current) {
        (AmpSpacing.TrackRowMinHeight + AmpSpacing.Xs).toPx()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_queue_list"),
        contentPadding = PaddingValues(
            start = AmpSpacing.Md,
            end = AmpSpacing.Md,
            top = AmpSpacing.Xs,
            bottom = AmpSpacing.Lg
        ),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        if (currentSong != null) {
            item(key = "queue_now_header", contentType = "section_header") {
                Text(
                    text = "Tocando agora",
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.padding(vertical = AmpSpacing.Xxs)
                )
            }

            item(key = "queue_current_${currentSong.id}", contentType = "queue_current") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AmpRadii.MediumShape)
                        .background(AmpColors.Surface1.copy(alpha = 0.85f))
                        .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
                        .padding(AmpSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    ArtworkImage(
                        coverArtId = currentSong.coverArtId,
                        coverArtUrl = coverArtUrlBuilder(currentSong.coverArtId),
                        contentDescription = null,
                        cornerRadius = AmpRadii.Small,
                        modifier = Modifier.size(46.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            style = AmpTextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                            color = dynamicColors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentSong.artist,
                            style = AmpTextStyles.Footnote,
                            color = AmpColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = if (playbackState.isPlaying) "Tocando agora" else "Pausada",
                        tint = dynamicColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item(key = "queue_next_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(AmpSpacing.Sm))
            Text(
                text = "A seguir",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextSecondary,
                modifier = Modifier.padding(vertical = AmpSpacing.Xxs)
            )
        }

        if (upcomingKeyed.isEmpty()) {
            item(key = "queue_empty", contentType = "empty_state") {
                Text(
                    text = "Nenhuma faixa na fila a seguir",
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.padding(vertical = AmpSpacing.Md)
                )
            }
        } else {
            itemsIndexed(
                items = upcomingKeyed,
                key = { _, (itemKey, _) -> itemKey },
                contentType = { _, _ -> "queue_item" }
            ) { offset, (itemKey, song) ->
                val actualIndex = currentIndex + 1 + offset
                val canMoveUp = actualIndex > currentIndex + 1
                val canMoveDown = actualIndex < queue.lastIndex
                val isBeingDragged = draggedItemKey == itemKey

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TrackRowMinHeight)
                        .zIndex(if (isBeingDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isBeingDragged) dragOffsetY else 0f
                            scaleX = if (isBeingDragged) 1.02f else 1f
                            scaleY = if (isBeingDragged) 1.02f else 1f
                            shadowElevation = if (isBeingDragged) 12f else 0f
                        }
                        .clip(AmpRadii.MediumShape)
                        .background(if (isBeingDragged) AmpColors.Surface2 else Color.Transparent)
                        .semantics {
                            val actions = mutableListOf<CustomAccessibilityAction>()
                            if (canMoveUp) {
                                actions += CustomAccessibilityAction("Mover ${song.title} para cima") {
                                    onReorder(actualIndex, actualIndex - 1)
                                    true
                                }
                            }
                            if (canMoveDown) {
                                actions += CustomAccessibilityAction("Mover ${song.title} para baixo") {
                                    onReorder(actualIndex, actualIndex + 1)
                                    true
                                }
                            }
                            actions += CustomAccessibilityAction("Remover ${song.title} da fila") {
                                onRemove(actualIndex)
                                true
                            }
                            customActions = actions
                        }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Tocar ${song.title}",
                            onClick = { onPlayIndex(actualIndex) }
                        )
                        .padding(vertical = AmpSpacing.Xxs)
                        .testTag("queue_item_$actualIndex"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(AmpSpacing.TouchTargetMin)
                            .pointerInput(itemKey) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggedItemKey = itemKey
                                        dragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        draggedItemKey = null
                                        dragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    onDragCancel = {
                                        draggedItemKey = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val items = latestUpcomingKeyed
                                        val fromOffset = items.indexOfFirst { it.first == itemKey }
                                        if (fromOffset < 0) return@detectDragGestures
                                        val threshold = rowStepPx * 0.55f
                                        if (dragOffsetY > threshold && fromOffset < items.lastIndex) {
                                            val fromActual = latestCurrentIndex + 1 + fromOffset
                                            latestOnReorder(fromActual, fromActual + 1)
                                            dragOffsetY -= rowStepPx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetY < -threshold && fromOffset > 0) {
                                            val fromActual = latestCurrentIndex + 1 + fromOffset
                                            latestOnReorder(fromActual, fromActual - 1)
                                            dragOffsetY += rowStepPx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            }
                            .testTag("queue_item_${actualIndex}_drag"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Arrastar ${song.title} para reordenar",
                            tint = if (isBeingDragged) dynamicColors.accent else AmpColors.TextTertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    ArtworkImage(
                        coverArtId = song.coverArtId,
                        coverArtUrl = coverArtUrlBuilder(song.coverArtId),
                        contentDescription = null,
                        cornerRadius = AmpRadii.Small,
                        modifier = Modifier.size(44.dp)
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = AmpSpacing.Xxs)
                    ) {
                        Text(
                            text = song.title,
                            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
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

                    IconButton(
                        onClick = { onRemove(actualIndex) },
                        modifier = Modifier
                            .size(AmpSpacing.TouchTargetMin)
                            .testTag("queue_item_${actualIndex}_remove")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remover ${song.title} da fila",
                            tint = AmpColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    sleepTimer: SleepTimerState,
    onDismiss: () -> Unit,
    onSelectMode: (SleepTimerMode) -> Unit,
    onCancelTimer: () -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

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
                .testTag("now_playing_sleep_timer_sheet")
        ) {
            Text(
                text = "Temporizador de sono",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                thickness = 0.5.dp,
                color = AmpColors.Hairline
            )

            val options = listOf(
                SleepTimerMode.MINUTES_15 to ("15 minutos" to "sleep_timer_15m"),
                SleepTimerMode.MINUTES_30 to ("30 minutos" to "sleep_timer_30m"),
                SleepTimerMode.MINUTES_60 to ("60 minutos" to "sleep_timer_60m"),
                SleepTimerMode.END_OF_TRACK to ("No fim da faixa" to "sleep_timer_end_of_track")
            )

            options.forEach { (mode, labelAndTag) ->
                val (label, tag) = labelAndTag
                val isSelected = sleepTimer.mode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                        }
                        .clickable(role = Role.Button) { onSelectMode(mode) }
                        .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
                        .testTag(tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = AmpTextStyles.Body.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) dynamicColors.accent else AmpColors.TextPrimary
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selecionado",
                            tint = dynamicColors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (sleepTimer.isActive) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                    thickness = 0.5.dp,
                    color = AmpColors.Hairline
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .semantics(mergeDescendants = true) {}
                        .clickable(role = Role.Button, onClick = onCancelTimer)
                        .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
                        .testTag("sleep_timer_cancel"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Desativar temporizador",
                        style = AmpTextStyles.Body,
                        color = AmpColors.Error
                    )
                }
            }
        }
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
            icon = Icons.Rounded.Lyrics,
            label = "Letras",
            isSelected = activeMode == NowPlayingMode.LYRICS,
            accentColor = dynamicColors.accent,
            onClick = { onSelectMode(NowPlayingMode.LYRICS) },
            testTag = "now_playing_tab_lyrics"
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
