package com.pvmarcon.amp.ui.screens.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.LyricsRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LyricsUiState(
    val songId: String? = null,
    val isLoading: Boolean = false,
    val lyrics: SyncedLyrics? = null
)

@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val playerController: AmpPlayerController,
    private val lyricsRepository: LyricsRepository,
    private val serverRepository: ServerRepository,
    private val libraryRepository: LibraryRepository,
    private val offlineRepository: OfflineRepository
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    val playlists: StateFlow<List<Playlist>> = libraryRepository.observePlaylists()
        .map { list -> list.filterNot { it.isSmart } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val downloadedSongIds: StateFlow<Set<String>> = offlineRepository.observeDownloadedSongs()
        .map { songs -> songs.mapTo(HashSet()) { it.id } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    val isDemoMode: StateFlow<Boolean> = serverRepository.serverConfig
        .map { config -> config?.isDemoMode == true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    init {
        viewModelScope.launch {
            playerController.playbackState
                .map { it.currentSong }
                .distinctUntilChangedBy { it?.id }
                .collect { song ->
                    loadLyricsForSong(song)
                }
        }
    }

    private suspend fun loadLyricsForSong(song: Song?) {
        if (song == null) {
            _lyricsState.value = LyricsUiState()
            return
        }
        _lyricsState.value = LyricsUiState(songId = song.id, isLoading = true, lyrics = null)
        val result = lyricsRepository.getLyrics(song)
        _lyricsState.value = LyricsUiState(
            songId = song.id,
            isLoading = false,
            lyrics = result.getOrNull()
        )
    }

    fun playPause() = playerController.playPause()

    fun skipNext() = playerController.skipNext()

    fun skipPrevious() = playerController.skipPrevious()

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun toggleShuffle() = playerController.toggleShuffle()

    fun cycleRepeatMode() = playerController.cycleRepeatMode()

    fun toggleStar() = playerController.toggleCurrentSongStar()

    fun playQueueIndex(index: Int) = playerController.playQueueIndex(index)

    fun reorderQueue(fromIndex: Int, toIndex: Int) = playerController.reorderQueue(fromIndex, toIndex)

    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)

    fun setSleepTimer(mode: SleepTimerMode) = playerController.setSleepTimer(mode)

    fun cancelSleepTimer() = playerController.cancelSleepTimer()

    fun startInstantMix() {
        playbackState.value.currentSong?.let { playerController.startInstantMix(it) }
    }

    suspend fun addCurrentSongToPlaylist(playlistId: String): Result<Unit> {
        val song = playbackState.value.currentSong
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleHelper.localizedContext(appContext).getString(R.string.ps_now_playing_no_track_playing)
                )
            )
        return libraryRepository.addSongsToPlaylist(playlistId, listOf(song.id))
    }

    suspend fun downloadCurrentSong(): Result<Unit> {
        val song = playbackState.value.currentSong
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleHelper.localizedContext(appContext).getString(R.string.ps_now_playing_no_track_playing)
                )
            )
        return offlineRepository.requestDownload(listOf(song.id))
    }

    suspend fun removeCurrentSongDownload(): Result<Unit> {
        val song = playbackState.value.currentSong
            ?: return Result.failure(
                IllegalStateException(
                    AppLocaleHelper.localizedContext(appContext).getString(R.string.ps_now_playing_no_track_playing)
                )
            )
        return offlineRepository.removeDownload(listOf(song.id))
    }

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 1000): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)

    suspend fun createSongShareUrl(song: Song): Result<String> =
        libraryRepository.createSongShareUrl(
            songId = song.id,
            description = "${song.title} — ${song.artist}"
        )
}
