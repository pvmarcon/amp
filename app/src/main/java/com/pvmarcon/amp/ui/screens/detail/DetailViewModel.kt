package com.pvmarcon.amp.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlbumDetailUiState(
    val isLoading: Boolean = true,
    val album: Album? = null,
    val errorMessage: String? = null
)

data class ArtistDetailUiState(
    val isLoading: Boolean = true,
    val artist: Artist? = null,
    val errorMessage: String? = null
)

data class PlaylistDetailUiState(
    val isLoading: Boolean = true,
    val playlist: Playlist? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(AlbumDetailUiState())
    val uiState: StateFlow<AlbumDetailUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private var loadedAlbumId: String? = null

    fun load(albumId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedAlbumId == albumId && _uiState.value.album != null) return
        loadedAlbumId = albumId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            libraryRepository.getAlbumDetail(albumId)
                .onSuccess { album ->
                    _uiState.value = AlbumDetailUiState(
                        isLoading = false,
                        album = album,
                        errorMessage = null
                    )
                }
                .onFailure {
                    _uiState.value = AlbumDetailUiState(
                        isLoading = false,
                        album = null,
                        errorMessage = "Não foi possível carregar este álbum. Verifique sua conexão e tente novamente."
                    )
                }
        }
    }

    fun playAll() {
        val songs = _uiState.value.album?.songs.orEmpty()
        if (songs.isNotEmpty()) {
            playerController.playSongs(songs, startIndex = 0)
        }
    }

    fun shufflePlay() {
        val songs = _uiState.value.album?.songs.orEmpty()
        if (songs.isNotEmpty()) {
            playerController.playSongs(songs.shuffled(), startIndex = 0)
        }
    }

    fun playTrack(index: Int) {
        val songs = _uiState.value.album?.songs.orEmpty()
        if (index in songs.indices) {
            playerController.playSongs(songs, startIndex = index)
        }
    }

    fun playNext(song: Song) {
        playerController.playNext(song)
    }

    fun addToQueue(song: Song) {
        playerController.addToQueue(song)
    }

    fun toggleTrackStar(song: Song) {
        val previous = song.isStarred
        updateSongStarLocally(song.id, !previous)
        viewModelScope.launch {
            val result = libraryRepository.toggleStar(song.id, previous)
            if (result.isFailure) {
                updateSongStarLocally(song.id, previous)
            }
        }
    }

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)

    private fun updateSongStarLocally(songId: String, isStarred: Boolean) {
        _uiState.update { state ->
            val currentAlbum = state.album ?: return@update state
            val updatedSongs = currentAlbum.songs.map { item ->
                if (item.id == songId) item.copy(isStarred = isStarred) else item
            }
            state.copy(album = currentAlbum.copy(songs = updatedSongs))
        }
    }
}

@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArtistDetailUiState())
    val uiState: StateFlow<ArtistDetailUiState> = _uiState.asStateFlow()

    private var loadedArtistId: String? = null

    fun load(artistId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedArtistId == artistId && _uiState.value.artist != null) return
        loadedArtistId = artistId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            libraryRepository.getArtistDetail(artistId)
                .onSuccess { artist ->
                    _uiState.value = ArtistDetailUiState(
                        isLoading = false,
                        artist = artist,
                        errorMessage = null
                    )
                }
                .onFailure {
                    _uiState.value = ArtistDetailUiState(
                        isLoading = false,
                        artist = null,
                        errorMessage = "Não foi possível carregar este artista. Verifique sua conexão e tente novamente."
                    )
                }
        }
    }

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)
}

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private var loadedPlaylistId: String? = null

    fun load(playlistId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedPlaylistId == playlistId && _uiState.value.playlist != null) return
        loadedPlaylistId = playlistId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            libraryRepository.getPlaylistDetail(playlistId)
                .onSuccess { playlist ->
                    _uiState.value = PlaylistDetailUiState(
                        isLoading = false,
                        playlist = playlist,
                        errorMessage = null
                    )
                }
                .onFailure {
                    _uiState.value = PlaylistDetailUiState(
                        isLoading = false,
                        playlist = null,
                        errorMessage = "Não foi possível carregar esta playlist. Verifique sua conexão e tente novamente."
                    )
                }
        }
    }

    fun playAll() {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        if (songs.isNotEmpty()) {
            playerController.playSongs(songs, startIndex = 0)
        }
    }

    fun shufflePlay() {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        if (songs.isNotEmpty()) {
            playerController.playSongs(songs.shuffled(), startIndex = 0)
        }
    }

    fun playTrack(index: Int) {
        val songs = _uiState.value.playlist?.songs.orEmpty()
        if (index in songs.indices) {
            playerController.playSongs(songs, startIndex = index)
        }
    }

    fun playNext(song: Song) {
        playerController.playNext(song)
    }

    fun addToQueue(song: Song) {
        playerController.addToQueue(song)
    }

    fun toggleTrackStar(song: Song) {
        val previous = song.isStarred
        updateSongStarLocally(song.id, !previous)
        viewModelScope.launch {
            val result = libraryRepository.toggleStar(song.id, previous)
            if (result.isFailure) {
                updateSongStarLocally(song.id, previous)
            }
        }
    }

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)

    private fun updateSongStarLocally(songId: String, isStarred: Boolean) {
        _uiState.update { state ->
            val currentPlaylist = state.playlist ?: return@update state
            val updatedSongs = currentPlaylist.songs.map { item ->
                if (item.id == songId) item.copy(isStarred = isStarred) else item
            }
            state.copy(playlist = currentPlaylist.copy(songs = updatedSongs))
        }
    }
}
