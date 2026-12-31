package com.pvmarcon.amp.ui.screens.discover

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdTransferItem
import com.pvmarcon.amp.domain.repository.DiscoveryRepository
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.SlskdRepository
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DiscoverTab(@StringRes val labelRes: Int) {
    FOR_YOU(R.string.disc_tab_for_you),
    SLSKD(R.string.disc_tab_soulseek)
}

data class DiscoverUiState(
    val selectedTab: DiscoverTab = DiscoverTab.FOR_YOU,
    val recommendations: List<ExternalRecommendation> = emptyList(),
    val isLoadingRecommendations: Boolean = false,
    val recommendationsError: String? = null,
    val slskdConfigured: Boolean = false,
    val isDemoMode: Boolean = false,
    val searchQuery: String = "",
    val qualityFilter: SlskdQualityFilter = SlskdQualityFilter.FLAC_ONLY,
    val slskdResults: List<SlskdAlbumResult> = emptyList(),
    val isSearchingSlskd: Boolean = false,
    val hasSearchedSlskd: Boolean = false,
    val slskdError: String? = null,
    val enqueuedAlbumIds: Set<String> = emptySet(),
    val transfers: List<SlskdTransferItem> = emptyList(),
    val isLoadingTransfers: Boolean = false,
    val isSyncingLibrary: Boolean = false,
    val snackbarMessage: String? = null
) {
    val canUseSlskd: Boolean
        get() = slskdConfigured || isDemoMode

    val activeTransferCount: Int
        get() = transfers.count { it.isInProgress }
}

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val discoveryRepository: DiscoveryRepository,
    private val slskdRepository: SlskdRepository,
    private val libraryRepository: LibraryRepository,
    private val serverRepository: ServerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DiscoverUiState(
            slskdConfigured = discoveryRepository.integrationsConfig.value.slskd.isConfigured
        )
    )
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var recommendationsJob: Job? = null
    private var slskdSearchJob: Job? = null
    private var transfersJob: Job? = null
    private var pendingSlskdQuery: String? = null

    init {
        observeRecommendations()
        observeIntegrationsConfig()
        observeServerConfig()
        refreshRecommendations(force = false)
        if (_uiState.value.canUseSlskd) {
            refreshTransfers()
        }
    }

    private fun observeRecommendations() {
        viewModelScope.launch {
            discoveryRepository.observeRecommendations().collect { list ->
                _uiState.update { it.copy(recommendations = list) }
            }
        }
    }

    private fun observeIntegrationsConfig() {
        viewModelScope.launch {
            discoveryRepository.integrationsConfig.collect { config ->
                val configured = config.slskd.isConfigured
                val wasUsable = _uiState.value.canUseSlskd
                _uiState.update { it.copy(slskdConfigured = configured) }
                if (configured && !wasUsable) {
                    onSlskdBecameUsable()
                }
            }
        }
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            serverRepository.serverConfig.collect { config ->
                val demo = config?.isDemoMode == true
                val wasUsable = _uiState.value.canUseSlskd
                _uiState.update { it.copy(isDemoMode = demo) }
                if (demo && !wasUsable) {
                    onSlskdBecameUsable()
                }
            }
        }
    }

    private fun onSlskdBecameUsable() {
        refreshTransfers()
        val pending = pendingSlskdQuery
        if (!pending.isNullOrBlank()) {
            pendingSlskdQuery = null
            executeSlskdSearch(pending, _uiState.value.qualityFilter)
        }
    }

    fun selectTab(tab: DiscoverTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == DiscoverTab.SLSKD && _uiState.value.canUseSlskd && _uiState.value.transfers.isEmpty()) {
            refreshTransfers()
        }
    }

    fun refreshRecommendations(force: Boolean = true) {
        recommendationsJob?.cancel()
        recommendationsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingRecommendations = true,
                    recommendationsError = null
                )
            }
            val result = try {
                discoveryRepository.refreshRecommendations(force = force)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            result
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            recommendations = list,
                            isLoadingRecommendations = false,
                            recommendationsError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingRecommendations = false,
                            recommendationsError = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: localizedString(R.string.disc_error_load_recommendations)
                        )
                    }
                }
        }
    }

    fun searchInSlskd(query: String) {
        val trimmed = query.trim()
        _uiState.update {
            it.copy(
                selectedTab = DiscoverTab.SLSKD,
                searchQuery = trimmed
            )
        }
        if (trimmed.isNotEmpty()) {
            executeSlskdSearch(trimmed, _uiState.value.qualityFilter)
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (query.isBlank()) {
            pendingSlskdQuery = null
            slskdSearchJob?.cancel()
            _uiState.update {
                it.copy(
                    isSearchingSlskd = false,
                    hasSearchedSlskd = false,
                    slskdResults = emptyList(),
                    slskdError = null
                )
            }
        }
    }

    fun selectQualityFilter(filter: SlskdQualityFilter) {
        if (_uiState.value.qualityFilter == filter) return
        _uiState.update { it.copy(qualityFilter = filter) }
        val currentQuery = _uiState.value.searchQuery.trim()
        if (currentQuery.isNotEmpty() && _uiState.value.canUseSlskd) {
            executeSlskdSearch(currentQuery, filter)
        }
    }

    fun submitSlskdSearch() {
        val trimmed = _uiState.value.searchQuery.trim()
        if (trimmed.isEmpty()) return
        executeSlskdSearch(trimmed, _uiState.value.qualityFilter)
    }

    private fun executeSlskdSearch(query: String, filter: SlskdQualityFilter) {
        if (!_uiState.value.canUseSlskd) {
            pendingSlskdQuery = query
            return
        }
        pendingSlskdQuery = null
        slskdSearchJob?.cancel()
        slskdSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingSlskd = true,
                    slskdError = null
                )
            }
            val result = try {
                slskdRepository.searchAlbums(query = query, qualityFilter = filter)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            result
                .onSuccess { albums ->
                    _uiState.update {
                        it.copy(
                            slskdResults = albums,
                            isSearchingSlskd = false,
                            hasSearchedSlskd = true,
                            slskdError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSearchingSlskd = false,
                            hasSearchedSlskd = true,
                            slskdError = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: localizedString(R.string.disc_error_slskd_search)
                        )
                    }
                }
        }
    }

    fun downloadAlbum(album: SlskdAlbumResult) {
        if (album.id in _uiState.value.enqueuedAlbumIds) return
        viewModelScope.launch {
            val result = try {
                slskdRepository.enqueueAlbumDownload(album)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            result
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            enqueuedAlbumIds = state.enqueuedAlbumIds + album.id,
                            snackbarMessage = localizedString(R.string.disc_msg_download_enqueued)
                        )
                    }
                    refreshTransfers()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            snackbarMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: localizedString(R.string.disc_error_download_enqueue)
                        )
                    }
                }
        }
    }

    fun refreshTransfers() {
        if (!_uiState.value.canUseSlskd) return
        transfersJob?.cancel()
        transfersJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTransfers = true) }
            val result = try {
                slskdRepository.getActiveDownloads()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            result
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            transfers = items,
                            isLoadingTransfers = false
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingTransfers = false) }
                }
        }
    }

    fun syncNavidromeLibrary() {
        if (_uiState.value.isSyncingLibrary) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingLibrary = true) }
            val result = try {
                libraryRepository.syncLibrary()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            result
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSyncingLibrary = false,
                            snackbarMessage = localizedString(R.string.disc_msg_library_synced)
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSyncingLibrary = false,
                            snackbarMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: localizedString(R.string.disc_error_library_sync)
                        )
                    }
                }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun localizedString(@StringRes resId: Int, vararg formatArgs: Any): String {
        val localized = AppLocaleHelper.localizedContext(appContext)
        return if (formatArgs.isEmpty()) {
            localized.getString(resId)
        } else {
            localized.getString(resId, *formatArgs)
        }
    }
}
