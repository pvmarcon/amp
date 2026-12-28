package com.pvmarcon.amp.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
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
    val label: String,
    val tagSuffix: String
) {
    ALBUMS("Álbuns", "albums"),
    ARTISTS("Artistas", "artists"),
    SONGS("Músicas", "songs"),
    PLAYLISTS("Playlists", "playlists"),
    GENRES("Gêneros", "genres")
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.ALBUMS,
    val selectedGenre: String? = null,
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val songs: List<Song> = emptyList(),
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

private data class LibrarySyncSnapshot(
    val isSyncing: Boolean = false,
    val diagnostic: LibrarySyncDiagnostic? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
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

    private val syncFlow = combine(
        isSyncing,
        libraryRepository.observeSyncDiagnostic()
    ) { syncing, diagnostic ->
        LibrarySyncSnapshot(
            isSyncing = syncing,
            diagnostic = diagnostic
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        selectedGenre,
        catalogFlow,
        playerController.playbackState,
        syncFlow
    ) { tab, genre, catalog, playback, sync ->
        LibraryUiState(
            selectedTab = tab,
            selectedGenre = genre,
            albums = catalog.albums,
            artists = catalog.artists,
            songs = catalog.songs,
            playlists = catalog.playlists,
            genres = catalog.genres,
            currentSongId = playback.currentSong?.id,
            isPlaying = playback.isPlaying,
            isSyncing = sync.isSyncing,
            syncDiagnostic = sync.diagnostic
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
        val list = uiState.value.displayedSongs
        if (list.isEmpty()) return
        val targetList = if (shuffled) list.shuffled() else list
        playerController.playSongs(targetList, startIndex = 0)
    }

    fun playSongAt(index: Int) {
        val list = uiState.value.displayedSongs
        if (index !in list.indices) return
        playerController.playSongs(list, startIndex = index)
    }

    fun toggleStar(song: Song) {
        viewModelScope.launch {
            libraryRepository.toggleStar(song.id, song.isStarred)
        }
    }

    fun coverArtUrl(coverArtId: String?): String? =
        serverRepository.buildCoverArtUrl(coverArtId)
}
