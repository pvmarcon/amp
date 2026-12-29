package com.pvmarcon.amp.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.GeneratedMix
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.repository.DiscoveryRepository
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.TasteRepository
import com.pvmarcon.amp.player.AmpPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val quickGridAlbums: List<Album> = emptyList(),
    val featuredAlbum: FeaturedAlbumPick? = null,
    val mixes: List<GeneratedMix> = emptyList(),
    val discoverPreview: List<ExternalRecommendation> = emptyList(),
    val feed: HomeFeed = HomeFeed(),
    val isSyncing: Boolean = false,
    val isDemoMode: Boolean = false,
    val errorMessage: String? = null,
    val syncDiagnostic: LibrarySyncDiagnostic? = null
) {
    val isEmpty: Boolean
        get() = quickGridAlbums.isEmpty() &&
            featuredAlbum == null &&
            mixes.isEmpty() &&
            discoverPreview.isEmpty() &&
            feed.recentlyPlayed.isEmpty() &&
            feed.recentlyAdded.isEmpty() &&
            feed.mostPlayed.isEmpty() &&
            feed.randomAlbums.isEmpty()
}

private data class HomeLibrarySnapshot(
    val feed: HomeFeed,
    val isDemoMode: Boolean,
    val isSyncing: Boolean,
    val errorMessage: String?,
    val syncDiagnostic: LibrarySyncDiagnostic?
)

private data class HomeDiscoverySnapshot(
    val featuredAlbum: FeaturedAlbumPick?,
    val mixes: List<GeneratedMix>,
    val discoverPreview: List<ExternalRecommendation>
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val tasteRepository: TasteRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val offlineRepository: OfflineRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val librarySnapshotFlow = combine(
        libraryRepository.observeHomeFeed(),
        serverRepository.serverConfig,
        isSyncing,
        errorMessage,
        libraryRepository.observeSyncDiagnostic()
    ) { feed, config, syncing, error, diagnostic ->
        HomeLibrarySnapshot(
            feed = feed,
            isDemoMode = config?.isDemoMode == true,
            isSyncing = syncing,
            errorMessage = error,
            syncDiagnostic = diagnostic
        )
    }

    private val discoverySnapshotFlow = combine(
        tasteRepository.observeFeaturedAlbum(),
        tasteRepository.observeGeneratedMixes(),
        discoveryRepository.observeRecommendations()
    ) { featured, mixes, recommendations ->
        val prioritizedDiscover = recommendations
            .sortedBy { it.inLibrary }
            .take(MAX_DISCOVER_PREVIEW_ITEMS)

        HomeDiscoverySnapshot(
            featuredAlbum = featured,
            mixes = mixes,
            discoverPreview = prioritizedDiscover
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        librarySnapshotFlow,
        discoverySnapshotFlow
    ) { library, discovery ->
        HomeUiState(
            quickGridAlbums = buildQuickGridAlbums(library.feed),
            featuredAlbum = discovery.featuredAlbum,
            mixes = discovery.mixes,
            discoverPreview = discovery.discoverPreview,
            feed = library.feed,
            isSyncing = library.isSyncing,
            isDemoMode = library.isDemoMode,
            errorMessage = library.errorMessage,
            syncDiagnostic = library.syncDiagnostic
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            try {
                discoveryRepository.refreshRecommendations(force = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent background refresh on Home init; UI degrades gracefully to cached/empty preview.
            }
        }
    }

    fun coverArtUrl(coverArtId: String?): String? =
        serverRepository.buildCoverArtUrl(coverArtId)

    fun syncLibrary() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            errorMessage.value = null
            try {
                val result = libraryRepository.syncLibrary()
                if (result.isFailure) {
                    errorMessage.value =
                        "Não foi possível sincronizar a biblioteca. Verifique sua conexão e tente novamente."
                } else {
                    discoveryRepository.refreshRecommendations(force = false)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun playAlbum(albumId: String) {
        viewModelScope.launch {
            try {
                val result = libraryRepository.getAlbumDetail(albumId)
                val songs = result.getOrNull()?.songs.orEmpty()
                if (songs.isNotEmpty()) {
                    playerController.playSongs(songs)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage.value = "Não foi possível reproduzir o álbum. Tente novamente."
            }
        }
    }

    fun shuffleAlbum(albumId: String) {
        viewModelScope.launch {
            try {
                val result = libraryRepository.getAlbumDetail(albumId)
                val songs = result.getOrNull()?.songs.orEmpty()
                if (songs.isNotEmpty()) {
                    playerController.playSongs(songs.shuffled(), startIndex = 0)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage.value = "Não foi possível reproduzir o álbum em modo aleatório. Tente novamente."
            }
        }
    }

    fun addAlbumToQueue(albumId: String) {
        viewModelScope.launch {
            try {
                val result = libraryRepository.getAlbumDetail(albumId)
                val songs = result.getOrNull()?.songs.orEmpty()
                songs.forEach { song -> playerController.addToQueue(song) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage.value = "Não foi possível adicionar o álbum à fila. Tente novamente."
            }
        }
    }

    fun downloadAlbum(albumId: String) {
        viewModelScope.launch {
            try {
                val result = offlineRepository.downloadAlbum(albumId)
                if (result.isFailure) {
                    errorMessage.value = "Não foi possível iniciar o download do álbum. Tente novamente."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage.value = "Não foi possível iniciar o download do álbum. Tente novamente."
            }
        }
    }

    fun playMix(mix: GeneratedMix) {
        if (mix.songs.isEmpty()) return
        playerController.playSongs(mix.songs)
    }

    fun dismissError() {
        errorMessage.value = null
    }

    fun dismissDiagnostic() {
        libraryRepository.clearSyncDiagnostic()
    }

    private fun buildQuickGridAlbums(feed: HomeFeed): List<Album> {
        val seenIds = LinkedHashSet<String>(MAX_QUICK_GRID_ITEMS)
        val result = ArrayList<Album>(MAX_QUICK_GRID_ITEMS)

        val sources = listOf(
            feed.recentlyPlayed,
            feed.mostPlayed,
            feed.recentlyAdded,
            feed.randomAlbums
        )

        for (source in sources) {
            for (album in source) {
                if (result.size >= MAX_QUICK_GRID_ITEMS) return result
                if (seenIds.add(album.id)) {
                    result.add(album)
                }
            }
        }
        return result
    }

    private companion object {
        const val MAX_QUICK_GRID_ITEMS = 6
        const val MAX_DISCOVER_PREVIEW_ITEMS = 4
    }
}
