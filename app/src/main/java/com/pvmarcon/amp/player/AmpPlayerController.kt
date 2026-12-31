package com.pvmarcon.amp.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.pvmarcon.amp.R
import com.pvmarcon.amp.data.local.prefs.PlaybackSessionStore
import com.pvmarcon.amp.data.local.prefs.PlaybackSessionWindow
import com.pvmarcon.amp.data.network.NetworkMonitor
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.ReplayGainMode
import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.PlaybackSourceResolver
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.TasteRepository
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.abs

@Singleton
class AmpPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playbackSourceResolver: PlaybackSourceResolver,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val tasteRepository: TasteRepository,
    private val networkMonitor: NetworkMonitor,
    private val nextTrackPreloader: NextTrackPreloader,
    private val playbackSessionStore: PlaybackSessionStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val sleepTimerManager = SleepTimerManager(scope)
    private var currentReplayGainMode: ReplayGainMode = ReplayGainMode.TRACK
    private var currentCrossfadeSeconds: Int = 0
    private var fadeInActiveForCurrentTrack: Boolean = false

    private var queueState = QueueState()
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private var isDemoPlayback = false
    private var demoTickerJob: Job? = null
    private var realProgressJob: Job? = null
    private var loadTrackJob: Job? = null
    private var lookaheadJob: Job? = null
    private var instantMixJob: Job? = null
    private var persistJob: Job? = null

    private var pendingRestoredPositionMs: Long = 0L
    private var lastPersistedPositionMs: Long = -1L
    private var lastPersistedAtMs: Long = 0L

    private val preloadedQualityBySongId = mutableMapOf<String, String>()
    private var autoPlayState = PlaybackAutoPlayState()

    private var scrobbledSongId: String? = null
    private var hasSubmittedScrobble: Boolean = false
    private var lastPlayedSongId: String? = null

    init {
        scope.launch {
            serverRepository.streamQualitySettings.collect { settings ->
                currentReplayGainMode = settings.replayGainMode
                currentCrossfadeSeconds = settings.crossfadeSeconds.coerceIn(
                    CrossfadeCalculator.MIN_SECONDS,
                    CrossfadeCalculator.MAX_SECONDS
                )
                applyPlaybackVolume(
                    song = queueState.currentSong,
                    positionMs = _playbackState.value.positionMs,
                    durationMs = _playbackState.value.durationMs
                )
            }
        }
        scope.launch {
            sleepTimerManager.state.collect { timerState ->
                _playbackState.update { it.copy(sleepTimer = timerState) }
            }
        }
        scope.launch {
            restoreSavedSession()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isDemoPlayback) return
            val controller = mediaController
            val isReady = controller?.playbackState == Player.STATE_READY
            val (nextAutoPlay, shouldResume) = autoPlayState.onIsPlayingChanged(
                isPlaying = isPlaying,
                isReady = isReady
            )
            autoPlayState = nextAutoPlay
            if (shouldResume && controller != null) {
                controller.playWhenReady = true
                controller.play()
                return
            }

            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startRealProgressTicker()
            } else {
                realProgressJob?.cancel()
                schedulePersistSession(immediate = true)
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (isDemoPlayback) return
            when (state) {
                Player.STATE_BUFFERING -> {
                    _playbackState.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    val controller = mediaController
                    val durationMs = controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
                        ?: ((queueState.currentSong?.durationSeconds ?: 0) * 1000L)
                    val positionMs = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    _playbackState.update {
                        it.copy(
                            isBuffering = false,
                            durationMs = durationMs
                        )
                    }
                    applyPlaybackVolume(queueState.currentSong, positionMs, durationMs)
                    if (controller != null) {
                        val (nextAutoPlay, shouldResume) = autoPlayState.onReadyState(
                            isPlaying = controller.isPlaying
                        )
                        autoPlayState = nextAutoPlay
                        if (shouldResume) {
                            controller.playWhenReady = true
                            controller.play()
                        }
                    }
                }
                Player.STATE_ENDED -> {
                    if (autoPlayState.shouldIgnoreTrackEnded()) return
                    realProgressJob?.cancel()
                    handleTrackEnded()
                }
                Player.STATE_IDLE -> {
                    _playbackState.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isDemoPlayback || reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) {
                return
            }
            val controller = mediaController ?: return

            if (sleepTimerManager.onTrackFinished()) {
                autoPlayState = autoPlayState.onManualPauseOrStop()
                realProgressJob?.cancel()
                controller.pause()
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false
                    )
                }
                schedulePersistSession(immediate = true)
                return
            }

            val nextIdx = GaplessLookaheadPlanner.resolveAutoTransitionIndex(
                queueState = queueState,
                transitionedMediaId = mediaItem.mediaId
            ) ?: return

            val nextSong = queueState.queue.getOrNull(nextIdx) ?: return
            queueState = QueueManager.selectIndex(queueState, nextIdx)

            fadeInActiveForCurrentTrack = currentCrossfadeSeconds > 0
            scrobbledSongId = nextSong.id
            hasSubmittedScrobble = false

            val durationMs = controller.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                ?: ((nextSong.durationSeconds.coerceAtLeast(1)) * 1000L)
            val qualityBadge = preloadedQualityBySongId.remove(nextSong.id) ?: nextSong.quality.badgeLabel

            applyPlaybackVolume(nextSong, positionMs = 0L, durationMs = durationMs)

            _playbackState.update { state ->
                state.copy(
                    currentSong = nextSong,
                    queue = queueState.queue,
                    currentIndex = queueState.currentIndex,
                    durationMs = durationMs,
                    positionMs = 0L,
                    activeQualityLabel = qualityBadge,
                    isBuffering = false,
                    isPlaying = true,
                    errorMessage = null
                )
            }
            schedulePersistSession(immediate = true)

            // Notify server that playback started (Now Playing scrobble)
            scope.launch(Dispatchers.IO) {
                runCatching { libraryRepository.scrobble(nextSong.id, submission = false) }
            }
            recordTastePlay(nextSong)

            // Trim already-played media items before current index to keep lookahead bounded
            val currentIdx = controller.currentMediaItemIndex
            if (currentIdx > 0) {
                controller.removeMediaItems(0, currentIdx)
            }

            scheduleNextTrackLookahead()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (isDemoPlayback) return
            autoPlayState = autoPlayState.onManualPauseOrStop()
            realProgressJob?.cancel()
            val errorMsg = AppLocaleHelper.localizedContext(context)
                .getString(R.string.player_error_playback_failed)
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = errorMsg
                )
            }
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        pendingRestoredPositionMs = 0L
        queueState = QueueManager.setQueue(
            songs = songs,
            startIndex = startIndex,
            shuffle = queueState.shuffleEnabled,
            repeatMode = queueState.repeatMode
        )
        syncQueueToState()
        playCurrentTrack()
    }

    fun playPause() {
        val currentSong = queueState.currentSong ?: return
        if (isDemoPlayback) {
            val willPlay = !_playbackState.value.isPlaying
            _playbackState.update { it.copy(isPlaying = willPlay, errorMessage = null) }
            if (willPlay) {
                pendingRestoredPositionMs = 0L
                if (_playbackState.value.positionMs >= _playbackState.value.durationMs && _playbackState.value.durationMs > 0L) {
                    _playbackState.update { it.copy(positionMs = 0L) }
                }
                startDemoTicker()
            } else {
                demoTickerJob?.cancel()
                schedulePersistSession(immediate = true)
            }
            return
        }

        val controller = mediaController
        if (controller == null) {
            val resumePos = pendingRestoredPositionMs
            pendingRestoredPositionMs = 0L
            playCurrentTrack(initialPositionMs = resumePos)
            return
        }

        if (controller.isPlaying) {
            autoPlayState = autoPlayState.onManualPauseOrStop()
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            if (controller.mediaItemCount == 0) {
                val resumePos = pendingRestoredPositionMs
                pendingRestoredPositionMs = 0L
                playCurrentTrack(initialPositionMs = resumePos)
            } else {
                autoPlayState = autoPlayState.copy(pendingAutoPlay = true, resumeAttempts = 0)
                controller.playWhenReady = true
                controller.play()
            }
        }
        // Keep currentSong reference used to satisfy non-null check
        if (_playbackState.value.currentSong?.id != currentSong.id) {
            syncQueueToState()
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = _playbackState.value.durationMs
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        fadeInActiveForCurrentTrack = false
        if (isDemoPlayback) {
            if (!_playbackState.value.isPlaying) {
                pendingRestoredPositionMs = clamped
            }
            _playbackState.update { it.copy(positionMs = clamped) }
            maybeSubmitScrobble(queueState.currentSong, clamped, duration)
            schedulePersistSession(immediate = true)
            return
        }
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            pendingRestoredPositionMs = clamped
        } else {
            controller.seekTo(clamped)
        }
        _playbackState.update { it.copy(positionMs = clamped) }
        applyPlaybackVolume(queueState.currentSong, clamped, duration)
        maybeSubmitScrobble(queueState.currentSong, clamped, duration)
        schedulePersistSession(immediate = true)
    }

    fun skipNext() {
        val skippedSong = queueState.currentSong
        val skippedPositionMs = _playbackState.value.positionMs
        val nextIdx = QueueManager.nextIndex(
            currentIndex = queueState.currentIndex,
            size = queueState.queue.size,
            repeatMode = queueState.repeatMode,
            isManualSkip = true
        ) ?: return

        if (skippedSong != null && skippedPositionMs in EARLY_SKIP_MIN_MS..EARLY_SKIP_MAX_MS) {
            scope.launch(Dispatchers.IO) {
                try {
                    tasteRepository.recordEarlySkip(skippedSong)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Non-fatal local taste telemetry failure
                }
            }
        }

        pendingRestoredPositionMs = 0L
        queueState = QueueManager.selectIndex(queueState, nextIdx)
        syncQueueToState()
        playCurrentTrack()
    }

    fun skipPrevious() {
        if (queueState.currentSong == null) return
        if (_playbackState.value.positionMs > PREVIOUS_RESTART_THRESHOLD_MS) {
            seekTo(0L)
            return
        }

        val prevIdx = QueueManager.previousIndex(
            currentIndex = queueState.currentIndex,
            size = queueState.queue.size,
            repeatMode = queueState.repeatMode
        )

        if (prevIdx != null) {
            pendingRestoredPositionMs = 0L
            queueState = QueueManager.selectIndex(queueState, prevIdx)
            syncQueueToState()
            playCurrentTrack()
        } else {
            seekTo(0L)
        }
    }

    fun toggleShuffle() {
        queueState = QueueManager.toggleShuffle(queueState)
        syncQueueToState()
        scheduleNextTrackLookahead()
    }

    fun cycleRepeatMode() {
        queueState = QueueManager.cycleRepeatMode(queueState)
        syncQueueToState()
        applyPlaybackVolume(
            song = queueState.currentSong,
            positionMs = _playbackState.value.positionMs,
            durationMs = _playbackState.value.durationMs
        )
        scheduleNextTrackLookahead()
    }

    fun playNext(song: Song) {
        val wasEmpty = queueState.isEmpty
        queueState = QueueManager.playNext(queueState, song)
        syncQueueToState()
        if (wasEmpty) {
            playCurrentTrack()
        } else {
            scheduleNextTrackLookahead()
        }
    }

    fun addToQueue(song: Song) {
        val wasEmpty = queueState.isEmpty
        queueState = QueueManager.addToQueue(queueState, song)
        syncQueueToState()
        if (wasEmpty) {
            playCurrentTrack()
        } else {
            scheduleNextTrackLookahead()
        }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        queueState = QueueManager.reorder(queueState, fromIndex, toIndex)
        syncQueueToState()
        scheduleNextTrackLookahead()
    }

    fun removeFromQueue(index: Int) {
        val removedCurrent = index == queueState.currentIndex
        queueState = QueueManager.removeAt(queueState, index)
        syncQueueToState()

        if (queueState.isEmpty) {
            stopPlayback()
        } else if (removedCurrent) {
            pendingRestoredPositionMs = 0L
            playCurrentTrack()
        } else {
            scheduleNextTrackLookahead()
        }
    }

    fun playQueueIndex(index: Int) {
        if (index !in queueState.queue.indices) return
        pendingRestoredPositionMs = 0L
        queueState = QueueManager.selectIndex(queueState, index)
        syncQueueToState()
        playCurrentTrack()
    }

    fun toggleCurrentSongStar() {
        val current = queueState.currentSong ?: return
        val newStarred = !current.isStarred

        queueState = QueueManager.updateSongStar(queueState, current.id, newStarred)
        syncQueueToState()

        scope.launch(Dispatchers.IO) {
            val result = libraryRepository.toggleStar(current.id, current.isStarred)
            if (result.isFailure) {
                withContext(Dispatchers.Main.immediate) {
                    queueState = QueueManager.updateSongStar(queueState, current.id, current.isStarred)
                    syncQueueToState()
                }
            } else {
                try {
                    tasteRepository.recordSongStarred(current, newStarred)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Non-fatal local taste telemetry failure
                }
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        sleepTimerManager.start(mode) {
            pausePlayback()
        }
    }

    fun cancelSleepTimer() {
        sleepTimerManager.cancel()
    }

    fun startInstantMix(seedSong: Song) {
        instantMixJob?.cancel()
        instantMixJob = scope.launch {
            val similarSongs = withContext(Dispatchers.IO) {
                runCatching { libraryRepository.getSimilarSongs(seedSong.id).getOrDefault(emptyList()) }
                    .getOrDefault(emptyList())
            }
            val mixSongs = (listOf(seedSong) + similarSongs).distinctBy { it.id }
            playSongs(mixSongs, startIndex = 0)
        }
    }

    private fun pausePlayback() {
        autoPlayState = autoPlayState.onManualPauseOrStop()
        demoTickerJob?.cancel()
        realProgressJob?.cancel()
        if (!isDemoPlayback) {
            mediaController?.pause()
        }
        _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
        schedulePersistSession(immediate = true)
    }

    private fun hasNextForCrossfade(): Boolean = QueueManager.nextIndex(
        currentIndex = queueState.currentIndex,
        size = queueState.queue.size,
        repeatMode = queueState.repeatMode,
        isManualSkip = false
    ) != null

    private fun applyPlaybackVolume(song: Song?, positionMs: Long, durationMs: Long) {
        val controller = mediaController ?: return
        val replayGainLinear = ReplayGainCalculator.computeLinearVolume(
            info = song?.replayGain,
            mode = currentReplayGainMode
        )
        val fadeFactor = CrossfadeCalculator.computeFadeFactor(
            positionMs = positionMs,
            durationMs = durationMs,
            crossfadeSeconds = currentCrossfadeSeconds,
            enableFadeIn = fadeInActiveForCurrentTrack,
            enableFadeOut = hasNextForCrossfade()
        )
        controller.volume = CrossfadeCalculator.combineWithReplayGain(
            replayGainLinear = replayGainLinear,
            fadeFactor = fadeFactor
        )
    }

    private fun playCurrentTrack(
        isAutomaticTransition: Boolean = false,
        initialPositionMs: Long = 0L
    ) {
        val song = queueState.currentSong ?: return

        loadTrackJob?.cancel()
        lookaheadJob?.cancel()
        demoTickerJob?.cancel()
        realProgressJob?.cancel()

        autoPlayState = autoPlayState.onTrackLoadStarted()
        fadeInActiveForCurrentTrack = isAutomaticTransition && currentCrossfadeSeconds > 0
        scrobbledSongId = song.id
        hasSubmittedScrobble = false

        val fallbackDurationMs = (song.durationSeconds.coerceAtLeast(1)) * 1000L
        val clampedInitialPositionMs = initialPositionMs.coerceIn(0L, fallbackDurationMs)
        _playbackState.update {
            it.copy(
                currentSong = song,
                queue = queueState.queue,
                currentIndex = queueState.currentIndex,
                isBuffering = true,
                positionMs = clampedInitialPositionMs,
                durationMs = fallbackDurationMs,
                activeQualityLabel = song.quality.badgeLabel,
                errorMessage = null
            )
        }

        // Notify server that playback started (Now Playing scrobble)
        scope.launch(Dispatchers.IO) {
            runCatching { libraryRepository.scrobble(song.id, submission = false) }
        }
        recordTastePlay(song)

        loadTrackJob = scope.launch {
            val networkType = networkMonitor.networkType.value
            val resolvedSource = withContext(Dispatchers.IO) {
                try {
                    playbackSourceResolver.resolvePlaybackSource(song, networkType)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }
            val resolvedUri = resolvedSource?.uri
            val qualityBadge = resolvedSource?.qualityBadge ?: song.quality.badgeLabel
            val isDemoServer = withContext(Dispatchers.IO) {
                try {
                    serverRepository.serverConfig.firstOrNull()?.isDemoMode == true
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    false
                }
            }

            val isDemoUri = resolvedUri?.scheme.equals(DEMO_SCHEME, ignoreCase = true)
            if (isDemoUri || (resolvedUri == null && isDemoServer)) {
                startDemoPlayback(
                    song = song,
                    durationMs = fallbackDurationMs,
                    qualityBadge = qualityBadge,
                    initialPositionMs = clampedInitialPositionMs
                )
                return@launch
            }

            if (resolvedUri == null) {
                autoPlayState = autoPlayState.onManualPauseOrStop()
                val errorMsg = AppLocaleHelper.localizedContext(context)
                    .getString(R.string.player_error_audio_unavailable)
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = errorMsg
                    )
                }
                return@launch
            }

            startRealPlayback(
                song = song,
                uri = resolvedUri,
                fallbackDurationMs = fallbackDurationMs,
                qualityBadge = qualityBadge,
                initialPositionMs = clampedInitialPositionMs
            )
        }
    }

    private fun startDemoPlayback(
        song: Song,
        durationMs: Long,
        qualityBadge: String,
        initialPositionMs: Long = 0L
    ) {
        isDemoPlayback = true
        lookaheadJob?.cancel()
        nextTrackPreloader.cancel()
        autoPlayState = autoPlayState.onManualPauseOrStop()
        mediaController?.pause()

        val clampedPositionMs = initialPositionMs.coerceIn(0L, durationMs)
        _playbackState.update {
            it.copy(
                currentSong = song,
                isPlaying = true,
                isBuffering = false,
                positionMs = clampedPositionMs,
                durationMs = durationMs,
                activeQualityLabel = qualityBadge,
                errorMessage = null
            )
        }
        startDemoTicker()
    }

    private fun startDemoTicker() {
        demoTickerJob?.cancel()
        demoTickerJob = scope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val state = _playbackState.value
                if (!isDemoPlayback || !state.isPlaying) continue

                val duration = state.durationMs.coerceAtLeast(1_000L)
                val nextPos = state.positionMs + TICK_INTERVAL_MS

                if (nextPos >= duration) {
                    handleTrackEnded()
                    break
                } else {
                    _playbackState.update { it.copy(positionMs = nextPos) }
                    maybeSubmitScrobble(state.currentSong, nextPos, duration)
                    schedulePersistSession(immediate = false)
                }
            }
        }
    }

    private suspend fun startRealPlayback(
        song: Song,
        uri: Uri,
        fallbackDurationMs: Long,
        qualityBadge: String,
        initialPositionMs: Long = 0L
    ) {
        isDemoPlayback = false
        val controller = getOrConnectController()
        if (controller == null) {
            autoPlayState = autoPlayState.onManualPauseOrStop()
            val errorMsg = AppLocaleHelper.localizedContext(context)
                .getString(R.string.player_error_service_unavailable)
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = errorMsg
                )
            }
            return
        }

        val mediaItem = buildMediaItem(song, uri)
        val clampedPositionMs = initialPositionMs.coerceIn(0L, fallbackDurationMs)

        applyPlaybackVolume(song, positionMs = clampedPositionMs, durationMs = fallbackDurationMs)
        if (clampedPositionMs > 0L) {
            controller.setMediaItem(mediaItem, clampedPositionMs)
        } else {
            controller.setMediaItem(mediaItem, /* resetPosition = */ true)
        }
        controller.playWhenReady = true
        controller.prepare()
        controller.play()
        autoPlayState = autoPlayState.onTrackHandedOff()

        _playbackState.update {
            it.copy(
                currentSong = song,
                durationMs = fallbackDurationMs,
                positionMs = clampedPositionMs,
                activeQualityLabel = qualityBadge,
                errorMessage = null
            )
        }

        scheduleNextTrackLookahead()
    }

    private fun buildMediaItem(song: Song, uri: Uri): MediaItem {
        val artworkUrl = serverRepository.buildCoverArtUrl(song.coverArtId, sizePx = 600)
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .apply {
                if (!artworkUrl.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(artworkUrl))
                }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun scheduleNextTrackLookahead() {
        lookaheadJob?.cancel()
        val controller = mediaController
        if (isDemoPlayback || controller == null || !controller.isConnected || controller.mediaItemCount == 0) {
            nextTrackPreloader.cancel()
            return
        }

        val nextIdx = QueueManager.nextIndex(
            currentIndex = queueState.currentIndex,
            size = queueState.queue.size,
            repeatMode = queueState.repeatMode,
            isManualSkip = false
        )

        if (nextIdx == null) {
            nextTrackPreloader.cancel()
            val currentMediaIdx = controller.currentMediaItemIndex
            val mediaIds = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaId }
            val clearAction = GaplessLookaheadPlanner.planLookaheadAction(
                currentMediaIndex = currentMediaIdx,
                mediaItemIds = mediaIds,
                desiredNextSongId = null
            )
            if (clearAction is GaplessLookaheadPlanner.LookaheadAction.ClearAfter) {
                controller.removeMediaItems(clearAction.fromIndex, clearAction.toIndexExclusive)
            }
            return
        }

        val nextSong = queueState.queue.getOrNull(nextIdx) ?: return
        val expectedCurrentSongId = queueState.currentSong?.id

        lookaheadJob = scope.launch {
            val networkType = networkMonitor.networkType.value
            val resolved = withContext(Dispatchers.IO) {
                try {
                    playbackSourceResolver.resolvePlaybackSource(nextSong, networkType)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            } ?: return@launch

            val activeController = mediaController ?: return@launch
            if (isDemoPlayback || !activeController.isConnected || activeController.mediaItemCount == 0) {
                return@launch
            }
            if (queueState.currentSong?.id != expectedCurrentSongId) return@launch

            val latestNextIdx = QueueManager.nextIndex(
                currentIndex = queueState.currentIndex,
                size = queueState.queue.size,
                repeatMode = queueState.repeatMode,
                isManualSkip = false
            )
            if (latestNextIdx == null || queueState.queue.getOrNull(latestNextIdx)?.id != nextSong.id) {
                return@launch
            }

            if (resolved.uri.scheme.equals(DEMO_SCHEME, ignoreCase = true)) {
                nextTrackPreloader.cancel()
                return@launch
            }

            preloadedQualityBySongId[nextSong.id] = resolved.qualityBadge
            nextTrackPreloader.preload(nextSong.id, resolved.uri)

            val currentMediaIdx = activeController.currentMediaItemIndex
            val mediaIds = List(activeController.mediaItemCount) { activeController.getMediaItemAt(it).mediaId }
            val action = GaplessLookaheadPlanner.planLookaheadAction(
                currentMediaIndex = currentMediaIdx,
                mediaItemIds = mediaIds,
                desiredNextSongId = nextSong.id
            )
            when (action) {
                GaplessLookaheadPlanner.LookaheadAction.NoOp -> Unit
                is GaplessLookaheadPlanner.LookaheadAction.ClearAfter -> {
                    activeController.removeMediaItems(action.fromIndex, action.toIndexExclusive)
                }
                is GaplessLookaheadPlanner.LookaheadAction.AppendNext -> {
                    activeController.addMediaItem(buildMediaItem(nextSong, resolved.uri))
                }
                is GaplessLookaheadPlanner.LookaheadAction.ReplaceAfter -> {
                    activeController.removeMediaItems(action.removeFromIndex, action.removeToIndexExclusive)
                    activeController.addMediaItem(buildMediaItem(nextSong, resolved.uri))
                }
            }
        }
    }

    private fun startRealProgressTicker() {
        realProgressJob?.cancel()
        realProgressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && !isDemoPlayback) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                        ?: _playbackState.value.durationMs
                    _playbackState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = controller.isPlaying
                        )
                    }
                    applyPlaybackVolume(queueState.currentSong, pos, dur)
                    maybeSubmitScrobble(queueState.currentSong, pos, dur)
                    schedulePersistSession(immediate = false)
                }
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun handleTrackEnded() {
        if (sleepTimerManager.onTrackFinished()) {
            autoPlayState = autoPlayState.onManualPauseOrStop()
            demoTickerJob?.cancel()
            realProgressJob?.cancel()
            if (!isDemoPlayback) {
                mediaController?.pause()
            }
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = it.durationMs
                )
            }
            schedulePersistSession(immediate = true)
            return
        }

        val nextIdx = QueueManager.nextIndex(
            currentIndex = queueState.currentIndex,
            size = queueState.queue.size,
            repeatMode = queueState.repeatMode,
            isManualSkip = false
        )

        if (nextIdx != null) {
            queueState = QueueManager.selectIndex(queueState, nextIdx)
            syncQueueToState()
            playCurrentTrack(isAutomaticTransition = true)
        } else {
            autoPlayState = autoPlayState.onManualPauseOrStop()
            demoTickerJob?.cancel()
            realProgressJob?.cancel()
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = it.durationMs
                )
            }
            schedulePersistSession(immediate = true)
        }
    }

    private fun stopPlayback() {
        autoPlayState = autoPlayState.onManualPauseOrStop()
        instantMixJob?.cancel()
        loadTrackJob?.cancel()
        lookaheadJob?.cancel()
        persistJob?.cancel()
        nextTrackPreloader.cancel()
        preloadedQualityBySongId.clear()
        demoTickerJob?.cancel()
        realProgressJob?.cancel()
        isDemoPlayback = false
        fadeInActiveForCurrentTrack = false
        pendingRestoredPositionMs = 0L
        lastPersistedPositionMs = -1L
        lastPersistedAtMs = 0L
        mediaController?.stop()
        mediaController?.clearMediaItems()
        scrobbledSongId = null
        hasSubmittedScrobble = false
        lastPlayedSongId = null
        _playbackState.update {
            it.copy(
                currentSong = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                activeQualityLabel = null
            )
        }
        scope.launch(Dispatchers.IO) {
            playbackSessionStore.clear()
        }
    }

    private fun recordTastePlay(song: Song) {
        val previousSongId = lastPlayedSongId
        lastPlayedSongId = song.id
        scope.launch(Dispatchers.IO) {
            try {
                tasteRepository.recordSongPlayed(song, previousSongId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Non-fatal local taste telemetry failure
            }
        }
    }

    private fun maybeSubmitScrobble(song: Song?, positionMs: Long, durationMs: Long) {
        if (song == null || hasSubmittedScrobble || scrobbledSongId != song.id) return
        if (durationMs <= 0L) return

        val halfDurationReached = positionMs >= durationMs / 2L
        val thirtySecondsReached = positionMs >= SCROBBLE_THRESHOLD_MS
        if (halfDurationReached || thirtySecondsReached) {
            hasSubmittedScrobble = true
            scope.launch(Dispatchers.IO) {
                runCatching { libraryRepository.scrobble(song.id, submission = true) }
            }
        }
    }

    private fun syncQueueToState() {
        _playbackState.update { state ->
            state.copy(
                currentSong = queueState.currentSong,
                queue = queueState.queue,
                currentIndex = queueState.currentIndex,
                shuffleEnabled = queueState.shuffleEnabled,
                repeatMode = queueState.repeatMode
            )
        }
        schedulePersistSession(immediate = true)
    }

    private suspend fun restoreSavedSession() {
        val (config, snapshot) = withContext(Dispatchers.IO) {
            val currentConfig = try {
                serverRepository.serverConfig.firstOrNull()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            val savedSnapshot = playbackSessionStore.load()
            currentConfig to savedSnapshot
        }

        if (!queueState.isEmpty) return
        if (config == null || snapshot == null) return
        if (snapshot.isDemoMode != config.isDemoMode) return
        if (!config.isDemoMode && snapshot.serverBaseUrl != config.baseUrl) return

        val restored = PlaybackSessionWindow.toDomainQueue(snapshot) ?: return
        val currentSong = restored.queue.getOrNull(restored.currentIndex) ?: return
        val durationMs = (currentSong.durationSeconds.coerceAtLeast(1)) * 1000L
        val clampedPositionMs = restored.positionMs.coerceIn(0L, durationMs)

        queueState = QueueState(
            queue = restored.queue,
            originalQueue = restored.queue,
            currentIndex = restored.currentIndex,
            shuffleEnabled = restored.shuffleEnabled,
            repeatMode = restored.repeatMode
        )
        isDemoPlayback = restored.isDemoMode
        pendingRestoredPositionMs = clampedPositionMs
        lastPersistedPositionMs = clampedPositionMs
        lastPersistedAtMs = System.currentTimeMillis()

        _playbackState.update { state ->
            state.copy(
                currentSong = currentSong,
                queue = queueState.queue,
                currentIndex = queueState.currentIndex,
                isPlaying = false,
                isBuffering = false,
                positionMs = clampedPositionMs,
                durationMs = durationMs,
                shuffleEnabled = queueState.shuffleEnabled,
                repeatMode = queueState.repeatMode,
                activeQualityLabel = currentSong.quality.badgeLabel,
                errorMessage = null
            )
        }
    }

    private fun schedulePersistSession(immediate: Boolean = false) {
        if (queueState.isEmpty) return

        val positionMs = _playbackState.value.positionMs.coerceAtLeast(0L)
        val nowMs = System.currentTimeMillis()
        if (!immediate && lastPersistedPositionMs >= 0L) {
            val elapsedMs = nowMs - lastPersistedAtMs
            val movedMs = abs(positionMs - lastPersistedPositionMs)
            if (elapsedMs < PERSIST_THROTTLE_MS || movedMs < PERSIST_MIN_POSITION_DELTA_MS) {
                return
            }
        }

        val queueSnapshot = queueState.queue
        val currentIndex = queueState.currentIndex
        val shuffleEnabled = queueState.shuffleEnabled
        val repeatMode = queueState.repeatMode
        lastPersistedPositionMs = positionMs
        lastPersistedAtMs = nowMs

        persistJob?.cancel()
        persistJob = scope.launch(Dispatchers.IO) {
            val config = try {
                serverRepository.serverConfig.firstOrNull()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            } ?: return@launch

            val snapshot = PlaybackSessionWindow.toSnapshot(
                serverBaseUrl = config.baseUrl,
                isDemoMode = config.isDemoMode,
                queue = queueSnapshot,
                currentIndex = currentIndex,
                positionMs = positionMs,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode
            ) ?: return@launch

            playbackSessionStore.save(snapshot)
        }
    }

    private suspend fun getOrConnectController(): MediaController? {
        mediaController?.let { existing ->
            if (existing.isConnected) return existing
        }

        val sessionToken = SessionToken(
            context,
            ComponentName(context, AmpMediaService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        return suspendCancellableCoroutine { continuation ->
            future.addListener(
                {
                    val controller = runCatching { future.get() }.getOrNull()
                    if (controller != null) {
                        controller.removeListener(playerListener)
                        controller.addListener(playerListener)
                        mediaController = controller
                    }
                    if (continuation.isActive) {
                        continuation.resume(controller)
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }
    }

    private companion object {
        const val DEMO_SCHEME = "amp-demo"
        const val TICK_INTERVAL_MS = 250L
        const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
        const val SCROBBLE_THRESHOLD_MS = 30_000L
        const val EARLY_SKIP_MIN_MS = 1_000L
        const val EARLY_SKIP_MAX_MS = 15_000L
        const val PERSIST_THROTTLE_MS = 5_000L
        const val PERSIST_MIN_POSITION_DELTA_MS = 2_000L
    }
}

/**
 * Pure state machine guarding continuous track transitions against Binder IPC races
 * where MediaController stays paused in STATE_READY or emits duplicate STATE_ENDED
 * callbacks while the next track is being resolved asynchronously.
 */
internal data class PlaybackAutoPlayState(
    val pendingAutoPlay: Boolean = false,
    val isLoadingTrack: Boolean = false,
    val resumeAttempts: Int = 0
) {
    fun onTrackLoadStarted(): PlaybackAutoPlayState = PlaybackAutoPlayState(
        pendingAutoPlay = true,
        isLoadingTrack = true,
        resumeAttempts = 0
    )

    fun onTrackHandedOff(): PlaybackAutoPlayState = copy(
        isLoadingTrack = false
    )

    fun onManualPauseOrStop(): PlaybackAutoPlayState = PlaybackAutoPlayState(
        pendingAutoPlay = false,
        isLoadingTrack = false,
        resumeAttempts = 0
    )

    fun shouldIgnoreTrackEnded(): Boolean = isLoadingTrack

    fun onReadyState(isPlaying: Boolean): Pair<PlaybackAutoPlayState, Boolean> {
        if (isPlaying) {
            return copy(pendingAutoPlay = false, resumeAttempts = 0) to false
        }
        val shouldResume = pendingAutoPlay && resumeAttempts < MAX_AUTO_RESUME_ATTEMPTS
        return if (shouldResume) {
            copy(resumeAttempts = resumeAttempts + 1) to true
        } else {
            this to false
        }
    }

    fun onIsPlayingChanged(isPlaying: Boolean, isReady: Boolean): Pair<PlaybackAutoPlayState, Boolean> {
        if (isPlaying) {
            return copy(pendingAutoPlay = false, resumeAttempts = 0) to false
        }
        val shouldResume = pendingAutoPlay && isReady && resumeAttempts < MAX_AUTO_RESUME_ATTEMPTS
        return if (shouldResume) {
            copy(resumeAttempts = resumeAttempts + 1) to true
        } else {
            this to false
        }
    }

    companion object {
        const val MAX_AUTO_RESUME_ATTEMPTS = 3
    }
}

