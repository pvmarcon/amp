package com.pvmarcon.amp.ui.screens.connect

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pvmarcon.amp.R
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.domain.model.AppLanguage
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ConnectionResult
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectUiState(
    val url: String = "",
    val localUrl: String = "",
    val autoSwitchLocalUrl: Boolean = true,
    val username: String = "",
    val passwordOrApiKey: String = "",
    val authMode: AuthMode = AuthMode.SUBSONIC_TOKEN,
    val isPasswordVisible: Boolean = false,
    val isConnecting: Boolean = false,
    val isEnablingDemo: Boolean = false,
    val errorMessage: String? = null,
    val isConnected: Boolean = false
) {
    val isBusy: Boolean
        get() = isConnecting || isEnablingDemo
}

@HiltViewModel
class ConnectViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val userPreferencesStore: UserPreferencesStore,
    private val serverRepository: ServerRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConnectUiState())
    val uiState: StateFlow<ConnectUiState> = _uiState.asStateFlow()

    private val _appLanguage = MutableStateFlow(AppLocaleHelper.loadSync(appContext))
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    fun setAppLanguage(language: AppLanguage) {
        if (_appLanguage.value == language) return
        AppLocaleHelper.saveSync(appContext, language)
        _appLanguage.value = language
        viewModelScope.launch {
            userPreferencesStore.setAppLanguage(language)
        }
    }

    fun onUrlChange(value: String) {
        _uiState.update { it.copy(url = value, errorMessage = null) }
    }

    fun onLocalUrlChange(value: String) {
        _uiState.update { it.copy(localUrl = value, errorMessage = null) }
    }

    fun onAutoSwitchLocalUrlChange(enabled: Boolean) {
        _uiState.update { it.copy(autoSwitchLocalUrl = enabled, errorMessage = null) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(passwordOrApiKey = value, errorMessage = null) }
    }

    fun onAuthModeChange(mode: AuthMode) {
        _uiState.update { it.copy(authMode = mode, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun connect() {
        val current = _uiState.value
        if (current.isBusy) return

        val localized = AppLocaleHelper.localizedContext(appContext)
        val trimmedUrl = current.url.trim()
        val trimmedLocalUrl = current.localUrl.trim().takeIf { it.isNotBlank() }
        val trimmedUser = current.username.trim()
        val secret = current.passwordOrApiKey

        val validationError = when {
            trimmedUrl.isBlank() ->
                localized.getString(R.string.connect_error_url_required)
            !trimmedUrl.startsWith("http://", ignoreCase = true) &&
                !trimmedUrl.startsWith("https://", ignoreCase = true) ->
                localized.getString(R.string.connect_error_url_scheme)
            trimmedLocalUrl != null &&
                !trimmedLocalUrl.startsWith("http://", ignoreCase = true) &&
                !trimmedLocalUrl.startsWith("https://", ignoreCase = true) ->
                localized.getString(R.string.connect_error_local_url_scheme)
            current.authMode == AuthMode.SUBSONIC_TOKEN && trimmedUser.isBlank() ->
                localized.getString(R.string.connect_error_username_required)
            secret.isBlank() ->
                if (current.authMode == AuthMode.API_KEY) {
                    localized.getString(R.string.connect_error_api_key_required)
                } else {
                    localized.getString(R.string.connect_error_password_required)
                }
            else -> null
        }

        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        val config = ServerConfig(
            baseUrl = trimmedUrl,
            username = trimmedUser,
            passwordOrApiKey = secret,
            authMode = current.authMode,
            isDemoMode = false,
            localBaseUrl = trimmedLocalUrl,
            autoSwitchLocalUrl = current.autoSwitchLocalUrl
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, errorMessage = null) }
            when (val result = serverRepository.testConnection(config)) {
                is ConnectionResult.Success -> {
                    serverRepository.saveServerConfig(config)
                    libraryRepository.syncLibrary()
                    _uiState.update { it.copy(isConnecting = false, isConnected = true) }
                }
                is ConnectionResult.Error -> {
                    val fallbackError = AppLocaleHelper.localizedContext(appContext)
                        .getString(R.string.connect_error_failed)
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            errorMessage = result.message.ifBlank { fallbackError }
                        )
                    }
                }
            }
        }
    }

    fun enableDemoMode() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isEnablingDemo = true, errorMessage = null) }
            serverRepository.enableDemoMode()
            _uiState.update { it.copy(isEnablingDemo = false, isConnected = true) }
        }
    }

    fun onConnectedHandled() {
        _uiState.update { it.copy(isConnected = false) }
    }
}
