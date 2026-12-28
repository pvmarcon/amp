package com.pvmarcon.amp.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val serverRepository: ServerRepository,
    private val libraryRepository: LibraryRepository,
    private val updateRepository: UpdateRepository
) : ViewModel() {

    val serverConfig: StateFlow<ServerConfig?> = serverRepository.serverConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val streamQuality: StateFlow<StreamQualitySettings> = serverRepository.streamQualitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StreamQualitySettings())

    val updateState: StateFlow<UpdateState> = updateRepository.updateState

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun syncLibrary() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            _syncMessage.value = null
            libraryRepository.syncLibrary()
                .onSuccess {
                    _syncMessage.value = "Biblioteca sincronizada."
                }
                .onFailure {
                    _syncMessage.value = "Não foi possível sincronizar a biblioteca. Tente novamente."
                }
            _isSyncing.value = false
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

    fun checkForUpdates(onUpdateAvailable: () -> Unit) {
        viewModelScope.launch {
            val result = updateRepository.checkForUpdate(force = true)
            if (result is UpdateState.Available || result is UpdateState.ReadyToInstall) {
                onUpdateAvailable()
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
