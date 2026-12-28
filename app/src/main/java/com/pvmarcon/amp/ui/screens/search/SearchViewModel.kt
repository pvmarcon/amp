package com.pvmarcon.amp.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val results: SearchResults = SearchResults(),
    val errorMessage: String? = null,
    val currentSongId: String? = null,
    val isPlaying: Boolean = false
) {
    val isEmptyResults: Boolean
        get() = results.artists.isEmpty() && results.albums.isEmpty() && results.songs.isEmpty()
}

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val playerController: AmpPlayerController
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        observePlaybackState()
        observeDebouncedQueries()
    }

    private fun observePlaybackState() {
        viewModelScope.launch {
            playerController.playbackState.collect { playback ->
                _uiState.update {
                    it.copy(
                        currentSongId = playback.currentSong?.id,
                        isPlaying = playback.isPlaying
                    )
                }
            }
        }
    }

    private fun observeDebouncedQueries() {
        viewModelScope.launch {
            queryFlow
                .map { it.trim() }
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { trimmed ->
                    if (trimmed.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                hasSearched = false,
                                results = SearchResults(),
                                errorMessage = null
                            )
                        }
                    } else {
                        executeSearch(trimmed)
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update {
            if (newQuery.isBlank()) {
                it.copy(
                    query = newQuery,
                    isSearching = false,
                    hasSearched = false,
                    results = SearchResults(),
                    errorMessage = null
                )
            } else {
                it.copy(query = newQuery, errorMessage = null)
            }
        }
        queryFlow.value = newQuery
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            executeSearch(trimmed)
        }
    }

    fun playSongAt(index: Int) {
        val songs = _uiState.value.results.songs
        if (index !in songs.indices) return
        playerController.playSongs(songs, startIndex = index)
    }

    fun toggleStar(song: Song) {
        viewModelScope.launch {
            val result = libraryRepository.toggleStar(song.id, song.isStarred)
            if (result.isSuccess) {
                val updatedStar = result.getOrDefault(!song.isStarred)
                _uiState.update { state ->
                    val updatedSongs = state.results.songs.map { item ->
                        if (item.id == song.id) item.copy(isStarred = updatedStar) else item
                    }
                    state.copy(results = state.results.copy(songs = updatedSongs))
                }
            }
        }
    }

    fun coverArtUrl(coverArtId: String?): String? =
        serverRepository.buildCoverArtUrl(coverArtId)

    private suspend fun executeSearch(query: String) {
        _uiState.update { it.copy(isSearching = true, errorMessage = null) }
        val result = libraryRepository.search(query)
        result.fold(
            onSuccess = { results ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        hasSearched = true,
                        results = results,
                        errorMessage = null
                    )
                }
            },
            onFailure = {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        hasSearched = true,
                        errorMessage = "Não foi possível concluir a busca. Verifique sua conexão e tente novamente."
                    )
                }
            }
        )
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
