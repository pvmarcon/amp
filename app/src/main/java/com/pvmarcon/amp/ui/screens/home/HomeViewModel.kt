package com.pvmarcon.amp.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val feed: HomeFeed = HomeFeed(),
    val isSyncing: Boolean = false,
    val isDemoMode: Boolean = false,
    val errorMessage: String? = null,
    val syncDiagnostic: LibrarySyncDiagnostic? = null
) {
    val isEmpty: Boolean
        get() = feed.recentlyPlayed.isEmpty() &&
            feed.recentlyAdded.isEmpty() &&
            feed.mostPlayed.isEmpty() &&
            feed.randomAlbums.isEmpty()
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        libraryRepository.observeHomeFeed(),
        serverRepository.serverConfig,
        isSyncing,
        errorMessage,
        libraryRepository.observeSyncDiagnostic()
    ) { feed, config, syncing, error, diagnostic ->
        HomeUiState(
            feed = feed,
            isSyncing = syncing,
            isDemoMode = config?.isDemoMode == true,
            errorMessage = error,
            syncDiagnostic = diagnostic
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun coverArtUrl(coverArtId: String?): String? =
        serverRepository.buildCoverArtUrl(coverArtId)

    fun syncLibrary() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            errorMessage.value = null
            val result = libraryRepository.syncLibrary()
            if (result.isFailure) {
                errorMessage.value = "Não foi possível sincronizar a biblioteca. Verifique sua conexão e tente novamente."
            }
            isSyncing.value = false
        }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    fun dismissDiagnostic() {
        libraryRepository.clearSyncDiagnostic()
    }
}
