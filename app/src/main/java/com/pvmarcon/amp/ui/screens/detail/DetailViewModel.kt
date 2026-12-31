package com.pvmarcon.amp.ui.screens.detail

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlbumDetailUiState(
    val isLoading: Boolean = true,
    val album: Album? = null,
    val downloadedSongIds: Set<String> = emptySet(),
    val isDownloading: Boolean = false,
    val availablePlaylists: List<Playlist> = emptyList(),
    val errorMessage: String? = null
) {
    val allDownloaded: Boolean
        get() = album != null &&
            album.songs.isNotEmpty() &&
            album.songs.all { it.id in downloadedSongIds || it.downloadStatus == DownloadStatus.DOWNLOADED }
}

data class ArtistDetailUiState(
    val isLoading: Boolean = true,
    val artist: Artist? = null,
    val errorMessage: String? = null
)

data class PlaylistDetailUiState(
    val isLoading: Boolean = true,
    val playlist: Playlist? = null,
    val downloadedSongIds: Set<String> = emptySet(),
    val isDownloading: Boolean = false,
    val availablePlaylists: List<Playlist> = emptyList(),
    val errorMessage: String? = null
) {
    val allDownloaded: Boolean
        get() = playlist != null &&
            playlist.songs.isNotEmpty() &&
            playlist.songs.all { it.id in downloadedSongIds || it.downloadStatus == DownloadStatus.DOWNLOADED }
}

private fun List<Song>.withDownloadStatus(downloadedIds: Set<String>): List<Song> =
    map { song ->
        val status = if (song.id in downloadedIds) {
            DownloadStatus.DOWNLOADED
        } else {
            DownloadStatus.NOT_DOWNLOADED
        }
        if (song.downloadStatus == status) song else song.copy(downloadStatus = status)
    }

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val offlineRepository: OfflineRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String =
        AppLocaleHelper.localizedContext(appContext).getString(resId, *args)

    private val _uiState = MutableStateFlow(AlbumDetailUiState())
    val uiState: StateFlow<AlbumDetailUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private var loadedAlbumId: String? = null

    init {
        viewModelScope.launch {
            offlineRepository.observeDownloadedSongs().collect { downloadedSongs ->
                val ids = downloadedSongs.map { it.id }.toSet()
                _uiState.update { state ->
                    val updatedAlbum = state.album?.let { album ->
                        album.copy(songs = album.songs.withDownloadStatus(ids))
                    }
                    state.copy(
                        downloadedSongIds = ids,
                        album = updatedAlbum
                    )
                }
            }
        }
        viewModelScope.launch {
            libraryRepository.observePlaylists().collect { playlists ->
                _uiState.update { state ->
                    state.copy(availablePlaylists = playlists.filterNot { it.isSmart })
                }
            }
        }
    }

    fun load(albumId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedAlbumId == albumId && _uiState.value.album != null) return
        loadedAlbumId = albumId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            libraryRepository.getAlbumDetail(albumId)
                .onSuccess { album ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            album = album.copy(songs = album.songs.withDownloadStatus(state.downloadedSongIds)),
                            errorMessage = null
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            album = null,
                            errorMessage = localizedString(R.string.cat_detail_error_load_album)
                        )
                    }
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

    fun startInstantMix(song: Song) {
        playerController.startInstantMix(song)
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

    fun downloadOrRemoveAlbum(onMessage: (String) -> Unit) {
        val state = _uiState.value
        val album = state.album ?: return
        if (state.isDownloading || album.songs.isEmpty()) return

        viewModelScope.launch {
            if (state.allDownloaded) {
                offlineRepository.removeDownload(album.songs.map { it.id })
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_album_download_removed)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_album_download_remove_error)) }
            } else {
                _uiState.update { it.copy(isDownloading = true) }
                offlineRepository.downloadAlbum(album.id)
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_album_downloaded)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_album_download_error)) }
                _uiState.update { it.copy(isDownloading = false) }
            }
        }
    }

    fun toggleSongDownload(song: Song, onMessage: (String) -> Unit) {
        val isDownloaded = song.id in _uiState.value.downloadedSongIds ||
            song.downloadStatus == DownloadStatus.DOWNLOADED
        viewModelScope.launch {
            if (isDownloaded) {
                offlineRepository.removeDownload(listOf(song.id))
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_track_download_removed)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_track_download_remove_error)) }
            } else {
                offlineRepository.requestDownload(listOf(song.id))
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_track_downloaded)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_track_download_error)) }
            }
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            libraryRepository.addSongsToPlaylist(playlist.id, listOf(song.id))
                .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_added_to_playlist, playlist.name)) }
                .onFailure { onMessage(localizedString(R.string.cat_detail_msg_add_to_playlist_error)) }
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
    @ApplicationContext private val appContext: Context,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository
) : ViewModel() {

    private fun localizedString(@StringRes resId: Int): String =
        AppLocaleHelper.localizedContext(appContext).getString(resId)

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
                        errorMessage = localizedString(R.string.cat_detail_error_load_artist)
                    )
                }
        }
    }

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)
}

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val offlineRepository: OfflineRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String =
        AppLocaleHelper.localizedContext(appContext).getString(resId, *args)

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private var loadedPlaylistId: String? = null

    init {
        viewModelScope.launch {
            offlineRepository.observeDownloadedSongs().collect { downloadedSongs ->
                val ids = downloadedSongs.map { it.id }.toSet()
                _uiState.update { state ->
                    val updatedPlaylist = state.playlist?.let { playlist ->
                        playlist.copy(songs = playlist.songs.withDownloadStatus(ids))
                    }
                    state.copy(
                        downloadedSongIds = ids,
                        playlist = updatedPlaylist
                    )
                }
            }
        }
        viewModelScope.launch {
            libraryRepository.observePlaylists().collect { playlists ->
                _uiState.update { state ->
                    state.copy(availablePlaylists = playlists.filterNot { it.isSmart })
                }
            }
        }
    }

    fun load(playlistId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedPlaylistId == playlistId && _uiState.value.playlist != null) return
        loadedPlaylistId = playlistId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            libraryRepository.getPlaylistDetail(playlistId)
                .onSuccess { playlist ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            playlist = playlist.copy(songs = playlist.songs.withDownloadStatus(state.downloadedSongIds)),
                            errorMessage = null
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            playlist = null,
                            errorMessage = localizedString(R.string.cat_detail_error_load_playlist)
                        )
                    }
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

    fun startInstantMix(song: Song) {
        playerController.startInstantMix(song)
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

    fun downloadOrRemovePlaylist(onMessage: (String) -> Unit) {
        val state = _uiState.value
        val playlist = state.playlist ?: return
        if (state.isDownloading || playlist.songs.isEmpty()) return

        viewModelScope.launch {
            if (state.allDownloaded) {
                offlineRepository.removeDownload(playlist.songs.map { it.id })
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_playlist_download_removed)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_playlist_download_remove_error)) }
            } else {
                _uiState.update { it.copy(isDownloading = true) }
                offlineRepository.downloadPlaylist(playlist.id)
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_playlist_downloaded)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_playlist_download_error)) }
                _uiState.update { it.copy(isDownloading = false) }
            }
        }
    }

    fun toggleSongDownload(song: Song, onMessage: (String) -> Unit) {
        val isDownloaded = song.id in _uiState.value.downloadedSongIds ||
            song.downloadStatus == DownloadStatus.DOWNLOADED
        viewModelScope.launch {
            if (isDownloaded) {
                offlineRepository.removeDownload(listOf(song.id))
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_track_download_removed)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_track_download_remove_error)) }
            } else {
                offlineRepository.requestDownload(listOf(song.id))
                    .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_track_downloaded)) }
                    .onFailure { onMessage(localizedString(R.string.cat_detail_msg_track_download_error)) }
            }
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            libraryRepository.addSongsToPlaylist(playlist.id, listOf(song.id))
                .onSuccess { onMessage(localizedString(R.string.cat_detail_msg_added_to_playlist, playlist.name)) }
                .onFailure { onMessage(localizedString(R.string.cat_detail_msg_add_to_playlist_error)) }
        }
    }

    fun removeSongFromPlaylist(index: Int, onMessage: (String) -> Unit) {
        val playlist = _uiState.value.playlist ?: return
        if (playlist.isSmart || index !in playlist.songs.indices) return
        viewModelScope.launch {
            libraryRepository.removeSongFromPlaylist(playlist.id, index)
                .onSuccess {
                    _uiState.update { state ->
                        val current = state.playlist ?: return@update state
                        if (index !in current.songs.indices) return@update state
                        val updatedSongs = current.songs.toMutableList().apply { removeAt(index) }
                        state.copy(
                            playlist = current.copy(
                                songs = updatedSongs,
                                songCount = updatedSongs.size,
                                durationSeconds = updatedSongs.sumOf { it.durationSeconds }
                            )
                        )
                    }
                    onMessage(localizedString(R.string.cat_detail_msg_track_removed_from_playlist))
                }
                .onFailure {
                    onMessage(localizedString(R.string.cat_detail_msg_track_remove_from_playlist_error))
                }
        }
    }

    fun renamePlaylist(newName: String, onMessage: (String) -> Unit) {
        val playlist = _uiState.value.playlist ?: return
        val trimmed = newName.trim()
        if (playlist.isSmart || trimmed.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlist.id, trimmed)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(playlist = state.playlist?.copy(name = trimmed))
                    }
                    onMessage(localizedString(R.string.cat_detail_msg_playlist_renamed))
                }
                .onFailure {
                    onMessage(localizedString(R.string.cat_detail_msg_playlist_rename_error))
                }
        }
    }

    fun deletePlaylist(onDeleted: () -> Unit, onMessage: (String) -> Unit) {
        val playlist = _uiState.value.playlist ?: return
        if (playlist.isSmart) return
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlist.id)
                .onSuccess { onDeleted() }
                .onFailure { onMessage(localizedString(R.string.cat_detail_msg_playlist_delete_error)) }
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
