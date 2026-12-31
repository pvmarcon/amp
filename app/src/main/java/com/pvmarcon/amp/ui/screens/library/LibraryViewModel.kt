package com.pvmarcon.amp.ui.screens.library

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab(
    @StringRes val labelRes: Int,
    val tagSuffix: String
) {
    ALBUMS(R.string.cat_library_tab_albums, "albums"),
    ARTISTS(R.string.cat_library_tab_artists, "artists"),
    SONGS(R.string.cat_library_tab_songs, "songs"),
    FAVORITES(R.string.cat_library_tab_favorites, "favorites"),
    DOWNLOADED(R.string.cat_library_tab_downloaded, "downloaded"),
    PLAYLISTS(R.string.cat_library_tab_playlists, "playlists"),
    GENRES(R.string.cat_library_tab_genres, "genres")
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.ALBUMS,
    val selectedGenre: String? = null,
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val songs: List<Song> = emptyList(),
    val favorites: List<Song> = emptyList(),
    val downloadedSongs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val currentSongId: String? = null,
    val isPlaying: Boolean = false,
    val isSyncing: Boolean = false,
    val syncDiagnostic: LibrarySyncDiagnostic? = null
) {
    val displayedSongs: List<Song>
        get() = if (selectedGenre.isNullOrBlank()) {
            songs
        } else {
            songs.filter { it.genre.equals(selectedGenre, ignoreCase = true) }
        }
}

private data class LibraryCatalogSnapshot(
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val songs: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val genres: List<Genre> = emptyList()
)

private data class LibraryExtraSnapshot(
    val favorites: List<Song> = emptyList(),
    val downloadedSongs: List<Song> = emptyList(),
    val isSyncing: Boolean = false,
    val diagnostic: LibrarySyncDiagnostic? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val offlineRepository: OfflineRepository,
    private val serverRepository: ServerRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.ALBUMS)
    private val selectedGenre = MutableStateFlow<String?>(null)
    private val isSyncing = MutableStateFlow(false)

    private val catalogFlow = combine(
        libraryRepository.observeAlbums(),
        libraryRepository.observeArtists(),
        libraryRepository.observeSongs(),
        libraryRepository.observePlaylists(),
        libraryRepository.observeGenres()
    ) { albums, artists, songs, playlists, genres ->
        LibraryCatalogSnapshot(
            albums = albums,
            artists = artists,
            songs = songs,
            playlists = playlists,
            genres = genres
        )
    }

    private val extraFlow = combine(
        libraryRepository.observeFavorites(),
        offlineRepository.observeDownloadedSongs(),
        isSyncing,
        libraryRepository.observeSyncDiagnostic()
    ) { favorites, downloadedSongs, syncing, diagnostic ->
        LibraryExtraSnapshot(
            favorites = favorites,
            downloadedSongs = downloadedSongs,
            isSyncing = syncing,
            diagnostic = diagnostic
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        selectedGenre,
        catalogFlow,
        playerController.playbackState,
        extraFlow
    ) { tab, genre, catalog, playback, extra ->
        LibraryUiState(
            selectedTab = tab,
            selectedGenre = genre,
            albums = catalog.albums,
            artists = catalog.artists,
            songs = catalog.songs,
            favorites = extra.favorites,
            downloadedSongs = extra.downloadedSongs,
            playlists = catalog.playlists,
            genres = catalog.genres,
            currentSongId = playback.currentSong?.id,
            isPlaying = playback.isPlaying,
            isSyncing = extra.isSyncing,
            syncDiagnostic = extra.diagnostic
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun selectTab(tab: LibraryTab) {
        selectedTab.value = tab
    }

    fun filterByGenre(genreName: String) {
        selectedGenre.value = genreName
        selectedTab.value = LibraryTab.SONGS
    }

    fun clearGenreFilter() {
        selectedGenre.value = null
    }

    fun syncLibrary() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            libraryRepository.syncLibrary()
            isSyncing.value = false
        }
    }

    fun dismissDiagnostic() {
        libraryRepository.clearSyncDiagnostic()
    }

    fun playAllSongs(shuffled: Boolean = false) {
        playSongList(uiState.value.displayedSongs, startIndex = 0, shuffled = shuffled)
    }

    fun playSongAt(index: Int) {
        playSongList(uiState.value.displayedSongs, startIndex = index, shuffled = false)
    }

    fun playSongList(songs: List<Song>, startIndex: Int = 0, shuffled: Boolean = false) {
        if (songs.isEmpty()) return
        if (shuffled) {
            playerController.playSongs(songs.shuffled(), startIndex = 0)
        } else if (startIndex in songs.indices) {
            playerController.playSongs(songs, startIndex = startIndex)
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

    fun playAlbum(albumId: String, shuffle: Boolean = false) {
        viewModelScope.launch {
            val songs = resolveAlbumSongs(albumId)
            if (songs.isNotEmpty()) {
                playSongList(songs, startIndex = 0, shuffled = shuffle)
            }
        }
    }

    fun addAlbumToQueue(albumId: String) {
        viewModelScope.launch {
            val songs = resolveAlbumSongs(albumId)
            songs.forEach { song ->
                playerController.addToQueue(song)
            }
        }
    }

    fun downloadAlbum(albumId: String) {
        viewModelScope.launch {
            offlineRepository.downloadAlbum(albumId)
        }
    }

    private suspend fun resolveAlbumSongs(albumId: String): List<Song> {
        val detailSongs = libraryRepository.getAlbumDetail(albumId).getOrNull()?.songs.orEmpty()
        if (detailSongs.isNotEmpty()) return detailSongs
        return uiState.value.songs
            .filter { it.albumId == albumId }
            .sortedWith(compareBy<Song>({ it.discNumber }, { it.trackNumber ?: Int.MAX_VALUE }))
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            offlineRepository.requestDownload(listOf(song.id))
        }
    }

    fun removeDownload(song: Song) {
        viewModelScope.launch {
            offlineRepository.removeDownload(listOf(song.id))
        }
    }

    fun toggleStar(song: Song) {
        viewModelScope.launch {
            libraryRepository.toggleStar(song.id, song.isStarred)
        }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            libraryRepository.createPlaylist(trimmed)
        }
    }

    fun renamePlaylist(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            libraryRepository.renamePlaylist(id, trimmed)
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(id)
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            libraryRepository.addSongsToPlaylist(playlistId, listOf(songId))
        }
    }

    fun coverArtUrl(coverArtId: String?): String? =
        serverRepository.buildCoverArtUrl(coverArtId)
}
