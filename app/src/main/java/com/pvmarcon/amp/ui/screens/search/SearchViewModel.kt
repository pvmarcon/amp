package com.pvmarcon.amp.ui.screens.search

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.data.local.prefs.SearchHistoryStore
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.player.AmpPlayerController
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val results: SearchResults = SearchResults(),
    val recentSearches: List<String> = emptyList(),
    val genres: List<Genre> = emptyList(),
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
    @ApplicationContext private val appContext: Context,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository,
    private val offlineRepository: OfflineRepository,
    private val playerController: AmpPlayerController,
    private val searchHistoryStore: SearchHistoryStore
) : ViewModel() {

    private fun localizedString(@StringRes resId: Int): String =
        AppLocaleHelper.localizedContext(appContext).getString(resId)

    private data class QueryRequest(
        val text: String,
        val immediate: Boolean = false
    )

    private val queryFlow = MutableStateFlow(QueryRequest(""))
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        observePlaybackState()
        observeRecentSearches()
        observeGenres()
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

    private fun observeRecentSearches() {
        viewModelScope.launch {
            searchHistoryStore.recentSearches.collect { recent ->
                _uiState.update { it.copy(recentSearches = recent) }
            }
        }
    }

    private fun observeGenres() {
        viewModelScope.launch {
            libraryRepository.observeGenres().collect { genres ->
                val sorted = genres.sortedWith(
                    compareByDescending<Genre> { it.songCount }.thenBy { it.name.lowercase() }
                )
                _uiState.update { it.copy(genres = sorted) }
            }
        }
    }

    private fun observeDebouncedQueries() {
        viewModelScope.launch {
            queryFlow
                .map { it.copy(text = it.text.trim()) }
                .debounce { request ->
                    if (request.immediate || request.text.isBlank()) 0L else SEARCH_DEBOUNCE_MS
                }
                .distinctUntilChangedBy { it.text }
                .collectLatest { request ->
                    if (request.text.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                hasSearched = false,
                                results = SearchResults(),
                                errorMessage = null
                            )
                        }
                    } else {
                        executeSearch(request.text)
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
        queryFlow.value = QueryRequest(newQuery, immediate = false)
    }

    fun submitSearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isBlank()) return
        searchHistoryStore.add(trimmed)
        queryFlow.value = QueryRequest(trimmed, immediate = true)
    }

    fun selectRecentSearch(query: String) {
        triggerImmediateSearch(query)
    }

    fun removeRecentSearch(query: String) {
        searchHistoryStore.remove(query)
    }

    fun clearRecentSearches() {
        searchHistoryStore.clear()
    }

    fun selectGenre(genreName: String) {
        triggerImmediateSearch(genreName)
    }

    fun recordCurrentQuery() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotBlank()) {
            searchHistoryStore.add(trimmed)
        }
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
        recordCurrentQuery()
        playerController.playSongs(songs, startIndex = index)
    }

    fun playAlbum(albumId: String, shuffle: Boolean = false) {
        viewModelScope.launch {
            try {
                val result = libraryRepository.getAlbumDetail(albumId)
                val songs = result.getOrNull()?.songs.orEmpty()
                if (songs.isNotEmpty()) {
                    recordCurrentQuery()
                    val playbackSongs = if (shuffle) songs.shuffled() else songs
                    playerController.playSongs(playbackSongs, startIndex = 0)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(errorMessage = localizedString(R.string.cat_error_play_album))
                }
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
                _uiState.update {
                    it.copy(errorMessage = localizedString(R.string.cat_error_add_album_queue))
                }
            }
        }
    }

    fun downloadAlbum(albumId: String) {
        viewModelScope.launch {
            try {
                val result = offlineRepository.downloadAlbum(albumId)
                if (result.isFailure) {
                    _uiState.update {
                        it.copy(errorMessage = localizedString(R.string.cat_error_download_album))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(errorMessage = localizedString(R.string.cat_error_download_album))
                }
            }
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

    private fun triggerImmediateSearch(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return
        searchHistoryStore.add(trimmed)
        _uiState.update {
            it.copy(
                query = trimmed,
                errorMessage = null
            )
        }
        queryFlow.value = QueryRequest(trimmed, immediate = true)
    }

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
                        errorMessage = localizedString(R.string.cat_search_error_generic)
                    )
                }
            }
        )
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
