package com.pvmarcon.amp.ui.screens.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
import com.pvmarcon.amp.domain.model.AppLanguage
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import com.pvmarcon.amp.domain.model.ReplayGainMode
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.SlskdConfig
import com.pvmarcon.amp.domain.model.SlskdConnectionResult
import com.pvmarcon.amp.domain.model.StorageStats
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.domain.repository.DiscoveryRepository
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.SlskdRepository
import com.pvmarcon.amp.domain.repository.UpdateRepository
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val slskdUrlInput: String = "",
    val slskdApiKeyInput: String = "",
    val lastFmApiKeyInput: String = "",
    val isTestingSlskd: Boolean = false,
    val slskdStatusMessage: String? = null,
    val slskdConnected: Boolean? = null,
    val lastFmStatusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val userPreferencesStore: UserPreferencesStore,
    private val serverRepository: ServerRepository,
    private val libraryRepository: LibraryRepository,
    private val offlineRepository: OfflineRepository,
    private val updateRepository: UpdateRepository,
    private val discoveryRepository: DiscoveryRepository,
    private val slskdRepository: SlskdRepository
) : ViewModel() {

    private val _appLanguage = MutableStateFlow(AppLocaleHelper.loadSync(appContext))
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    val serverConfig: StateFlow<ServerConfig?> = serverRepository.serverConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeEndpointInfo: StateFlow<ActiveEndpointInfo?> = serverRepository.activeEndpointInfo

    val streamQuality: StateFlow<StreamQualitySettings> = serverRepository.streamQualitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StreamQualitySettings())

    val storageStats: StateFlow<StorageStats> = offlineRepository.observeStorageStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorageStats())

    val updateState: StateFlow<UpdateState> = updateRepository.updateState

    private var slskdUrlDirty = false
    private var slskdApiKeyDirty = false
    private var lastFmApiKeyDirty = false

    private val _uiState = MutableStateFlow(
        discoveryRepository.integrationsConfig.value.let { config ->
            SettingsUiState(
                slskdUrlInput = config.slskd.baseUrl,
                slskdApiKeyInput = config.slskd.apiKey,
                lastFmApiKeyInput = config.lastFmApiKey
            )
        }
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isCheckingLocalConnection = MutableStateFlow(false)
    val isCheckingLocalConnection: StateFlow<Boolean> = _isCheckingLocalConnection.asStateFlow()

    private val _endpointMessage = MutableStateFlow<String?>(null)
    val endpointMessage: StateFlow<String?> = _endpointMessage.asStateFlow()

    private val _isClearingStorage = MutableStateFlow(false)
    val isClearingStorage: StateFlow<Boolean> = _isClearingStorage.asStateFlow()

    private val _storageMessage = MutableStateFlow<String?>(null)
    val storageMessage: StateFlow<String?> = _storageMessage.asStateFlow()

    init {
        viewModelScope.launch {
            discoveryRepository.integrationsConfig.collect { config ->
                _uiState.update { current ->
                    current.copy(
                        slskdUrlInput = if (slskdUrlDirty) current.slskdUrlInput else config.slskd.baseUrl,
                        slskdApiKeyInput = if (slskdApiKeyDirty) current.slskdApiKeyInput else config.slskd.apiKey,
                        lastFmApiKeyInput = if (lastFmApiKeyDirty) current.lastFmApiKeyInput else config.lastFmApiKey
                    )
                }
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        if (_appLanguage.value == language) return
        AppLocaleHelper.saveSync(appContext, language)
        _appLanguage.value = language
        viewModelScope.launch {
            userPreferencesStore.setAppLanguage(language)
        }
    }

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String =
        AppLocaleHelper.localizedContext(appContext).getString(resId, *args)

    fun syncLibrary() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            libraryRepository.syncLibrary()
                .onSuccess {
                    _syncMessage.value = localizedString(R.string.ps_settings_sync_success)
                }
                .onFailure {
                    _syncMessage.value = localizedString(R.string.ps_settings_sync_error)
                }
            _isSyncing.value = false
        }
    }

    fun saveLocalBaseUrl(rawUrl: String) {
        val current = serverConfig.value ?: return
        val trimmed = rawUrl.trim().takeIf { it.isNotBlank() }
        if (trimmed != null &&
            !trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            _endpointMessage.value = localizedString(R.string.ps_settings_local_url_invalid)
            return
        }

        viewModelScope.launch {
            _endpointMessage.value = null
            serverRepository.saveServerConfig(current.copy(localBaseUrl = trimmed))
            serverRepository.resolveActiveBaseUrl(forceRefresh = true)
            _endpointMessage.value = if (trimmed != null) {
                localizedString(R.string.ps_settings_local_url_saved)
            } else {
                localizedString(R.string.ps_settings_local_url_removed)
            }
        }
    }

    fun updateAutoSwitchLocalUrl(enabled: Boolean) {
        val current = serverConfig.value ?: return
        viewModelScope.launch {
            _endpointMessage.value = null
            serverRepository.saveServerConfig(current.copy(autoSwitchLocalUrl = enabled))
            serverRepository.resolveActiveBaseUrl(forceRefresh = true)
        }
    }

    fun verifyLocalConnection() {
        if (_isCheckingLocalConnection.value) return
        viewModelScope.launch {
            _isCheckingLocalConnection.value = true
            _endpointMessage.value = null
            val resolved = serverRepository.resolveActiveBaseUrl(forceRefresh = true)
            val info = serverRepository.activeEndpointInfo.value
            _endpointMessage.value = when {
                resolved.isNullOrBlank() -> localizedString(R.string.ps_settings_local_check_failed)
                info?.isUsingLocal == true -> localizedString(R.string.ps_settings_local_check_active)
                else -> localizedString(R.string.ps_settings_local_check_unavailable)
            }
            _isCheckingLocalConnection.value = false
        }
    }

    fun disconnect(onDisconnected: () -> Unit) {
        viewModelScope.launch {
            serverRepository.disconnect()
            onDisconnected()
        }
    }

    fun updateWifiProfile(profile: TranscodingProfile) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(wifiProfile = profile)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateCellularProfile(profile: TranscodingProfile) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(cellularProfile = profile)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateDownloadProfile(profile: TranscodingProfile) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(downloadProfile = profile)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun setAudioEnhancementMode(mode: AudioEnhancementMode) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(audioEnhancementMode = mode)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateReplayGainMode(mode: ReplayGainMode) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(replayGainMode = mode)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch {
            val clamped = seconds.coerceIn(0, 10)
            val updated = streamQuality.value.copy(crossfadeSeconds = clamped)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(offlineOnlyMode = enabled)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateDownloadWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(downloadWifiOnly = enabled)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun updateStreamCacheLimitMb(limitMb: Int) {
        viewModelScope.launch {
            val updated = streamQuality.value.copy(streamCacheLimitMb = limitMb)
            serverRepository.updateStreamQuality(updated)
        }
    }

    fun clearStreamCache() {
        if (_isClearingStorage.value) return
        viewModelScope.launch {
            _isClearingStorage.value = true
            _storageMessage.value = null
            offlineRepository.clearStreamCache()
                .onSuccess { _storageMessage.value = localizedString(R.string.ps_settings_cache_cleared) }
                .onFailure { _storageMessage.value = localizedString(R.string.ps_settings_cache_clear_failed) }
            _isClearingStorage.value = false
        }
    }

    fun clearAllDownloads() {
        if (_isClearingStorage.value) return
        viewModelScope.launch {
            _isClearingStorage.value = true
            _storageMessage.value = null
            offlineRepository.clearAllDownloads()
                .onSuccess { _storageMessage.value = localizedString(R.string.ps_settings_downloads_cleared) }
                .onFailure { _storageMessage.value = localizedString(R.string.ps_settings_downloads_clear_failed) }
            _isClearingStorage.value = false
        }
    }

    fun checkForUpdates(onUpdateAvailable: () -> Unit) {
        viewModelScope.launch {
            val result = updateRepository.checkForUpdate(force = true)
            if (result is UpdateState.Available || result is UpdateState.ReadyToInstall) {
                onUpdateAvailable()
            }
        }
    }

    fun onSlskdUrlChange(url: String) {
        slskdUrlDirty = true
        _uiState.update {
            it.copy(
                slskdUrlInput = url,
                slskdStatusMessage = null,
                slskdConnected = null
            )
        }
    }

    fun onSlskdApiKeyChange(apiKey: String) {
        slskdApiKeyDirty = true
        _uiState.update {
            it.copy(
                slskdApiKeyInput = apiKey,
                slskdStatusMessage = null,
                slskdConnected = null
            )
        }
    }

    fun saveSlskdConfig() {
        val current = _uiState.value
        val normalizedUrl = current.slskdUrlInput.trim().trimEnd('/')
        val trimmedKey = current.slskdApiKeyInput.trim()

        if (normalizedUrl.isNotEmpty() &&
            !normalizedUrl.startsWith("http://", ignoreCase = true) &&
            !normalizedUrl.startsWith("https://", ignoreCase = true)
        ) {
            _uiState.update {
                it.copy(
                    slskdConnected = false,
                    slskdStatusMessage = localizedString(R.string.ps_settings_slskd_url_invalid)
                )
            }
            return
        }

        viewModelScope.launch {
            val config = SlskdConfig(
                baseUrl = normalizedUrl,
                apiKey = trimmedKey
            )
            discoveryRepository.updateSlskdConfig(config)
            slskdUrlDirty = false
            slskdApiKeyDirty = false
            _uiState.update {
                it.copy(
                    slskdUrlInput = normalizedUrl,
                    slskdApiKeyInput = trimmedKey,
                    slskdStatusMessage = when {
                        config.isConfigured -> localizedString(R.string.ps_settings_slskd_saved)
                        normalizedUrl.isBlank() && trimmedKey.isBlank() -> localizedString(R.string.ps_settings_slskd_removed)
                        else -> localizedString(R.string.ps_settings_slskd_saved_incomplete)
                    }
                )
            }
        }
    }

    fun testSlskdConnection() {
        val current = _uiState.value
        if (current.isTestingSlskd) return

        val normalizedUrl = current.slskdUrlInput.trim().trimEnd('/')
        val trimmedKey = current.slskdApiKeyInput.trim()

        if (normalizedUrl.isBlank() || trimmedKey.isBlank()) {
            _uiState.update {
                it.copy(
                    slskdConnected = false,
                    slskdStatusMessage = localizedString(R.string.ps_settings_slskd_test_missing)
                )
            }
            return
        }

        if (!normalizedUrl.startsWith("http://", ignoreCase = true) &&
            !normalizedUrl.startsWith("https://", ignoreCase = true)
        ) {
            _uiState.update {
                it.copy(
                    slskdConnected = false,
                    slskdStatusMessage = localizedString(R.string.ps_settings_slskd_url_invalid)
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingSlskd = true,
                    slskdStatusMessage = null,
                    slskdConnected = null
                )
            }
            val result = slskdRepository.testConnection(
                SlskdConfig(baseUrl = normalizedUrl, apiKey = trimmedKey)
            )
            when (result) {
                is SlskdConnectionResult.Connected -> {
                    val versionSuffix = result.version?.takeIf { it.isNotBlank() }?.let { " (v$it)" }.orEmpty()
                    val message = if (result.serverConnected) {
                        localizedString(R.string.ps_settings_slskd_connected, versionSuffix)
                    } else {
                        localizedString(R.string.ps_settings_slskd_connected_server_offline, versionSuffix)
                    }
                    _uiState.update {
                        it.copy(
                            isTestingSlskd = false,
                            slskdConnected = true,
                            slskdStatusMessage = message
                        )
                    }
                }
                is SlskdConnectionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTestingSlskd = false,
                            slskdConnected = false,
                            slskdStatusMessage = result.message.ifBlank {
                                localizedString(R.string.ps_settings_slskd_connect_failed)
                            }
                        )
                    }
                }
            }
        }
    }

    fun onLastFmApiKeyChange(apiKey: String) {
        lastFmApiKeyDirty = true
        _uiState.update {
            it.copy(
                lastFmApiKeyInput = apiKey,
                lastFmStatusMessage = null
            )
        }
    }

    fun saveLastFmApiKey() {
        val trimmedKey = _uiState.value.lastFmApiKeyInput.trim()
        viewModelScope.launch {
            discoveryRepository.updateLastFmApiKey(trimmedKey)
            lastFmApiKeyDirty = false
            _uiState.update {
                it.copy(
                    lastFmApiKeyInput = trimmedKey,
                    lastFmStatusMessage = if (trimmedKey.isNotBlank()) {
                        localizedString(R.string.ps_settings_lastfm_saved)
                    } else {
                        localizedString(R.string.ps_settings_lastfm_removed)
                    }
                )
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
