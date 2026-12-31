package com.pvmarcon.amp.ui.screens.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun NowPlayingArtworkGestureBox(
    song: Song,
    coverArtUrl: String?,
    isPlaying: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleStar: () -> Unit,
    onOpenTrackMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestOnToggleStar by rememberUpdatedState(onToggleStar)
    val latestOnOpenTrackMenu by rememberUpdatedState(onOpenTrackMenu)
    val latestIsStarred by rememberUpdatedState(song.isStarred)

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.88f,
        animationSpec = if (reducedMotion) snap() else AmpMotion.standardSpring(),
        label = "artwork_scale"
    )

    val swipeOffset = remember(song.id) { Animatable(0f) }
    var burstTrigger by remember { mutableIntStateOf(0) }
    var burstFavorited by remember { mutableStateOf(true) }
    val burstScale = remember { Animatable(0.5f) }
    val burstAlpha = remember { Animatable(0f) }

    LaunchedEffect(burstTrigger) {
        if (burstTrigger == 0) return@LaunchedEffect
        if (reducedMotion) {
            burstScale.snapTo(1f)
            burstAlpha.snapTo(1f)
            delay(320L)
            burstAlpha.snapTo(0f)
        } else {
            burstScale.snapTo(0.5f)
            burstAlpha.snapTo(0f)
            launch {
                burstAlpha.animateTo(1f, animationSpec = tween(durationMillis = 120))
            }
            burstScale.animateTo(
                targetValue = 1.12f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 480f)
            )
            delay(220L)
            launch {
                burstScale.animateTo(
                    targetValue = 1.28f,
                    animationSpec = tween(durationMillis = 260, easing = AmpMotion.AmpEasing)
                )
            }
            burstAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 260, easing = AmpMotion.AmpEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val offset = swipeOffset.value
                        if (offset <= -swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnSkipNext()
                        } else if (offset >= swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnSkipPrevious()
                        }
                        coroutineScope.launch {
                            if (reducedMotion) {
                                swipeOffset.snapTo(0f)
                            } else {
                                swipeOffset.animateTo(0f, animationSpec = AmpMotion.standardSpring())
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            if (reducedMotion) {
                                swipeOffset.snapTo(0f)
                            } else {
                                swipeOffset.animateTo(0f, animationSpec = AmpMotion.standardSpring())
                            }
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        coroutineScope.launch {
                            swipeOffset.snapTo(swipeOffset.value + dragAmount)
                        }
                    }
                )
            }
            .pointerInput(song.id) {
                detectTapGestures(
                    onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        burstFavorited = !latestIsStarred
                        burstTrigger += 1
                        latestOnToggleStar()
                    },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnOpenTrackMenu()
                    }
                )
            }
            .testTag("now_playing_artwork"),
        contentAlignment = Alignment.Center
    ) {
        ArtworkImage(
            coverArtId = song.coverArtId,
            coverArtUrl = coverArtUrl,
            contentDescription = stringResource(R.string.ps_now_playing_artwork_cd, song.album),
            cornerRadius = AmpRadii.Large,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = artworkScale
                    scaleY = artworkScale
                    translationX = swipeOffset.value * 0.45f
                }
                .shadow(elevation = 24.dp, shape = AmpRadii.LargeShape)
        )

        Box(
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer {
                    scaleX = burstScale.value
                    scaleY = burstScale.value
                    alpha = burstAlpha.value
                }
                .clip(CircleShape)
                .background(AmpColors.Canvas.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (burstFavorited) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Outlined.FavoriteBorder
                },
                contentDescription = null,
                tint = if (burstFavorited) dynamicColors.accent else AmpColors.TextPrimary,
                modifier = Modifier.size(48.dp)
            )
        }
    }
}
