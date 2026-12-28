package com.pvmarcon.amp.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ampUserPrefsDataStore by preferencesDataStore(name = "amp_user_prefs")

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private object Keys {
        val BASE_URL = stringPreferencesKey("server_base_url")
        val USERNAME = stringPreferencesKey("server_username")
        val PASSWORD_OR_API_KEY = stringPreferencesKey("server_password_or_api_key")
        val AUTH_MODE = stringPreferencesKey("server_auth_mode")
        val IS_DEMO_MODE = booleanPreferencesKey("server_is_demo_mode")

        val WIFI_FORMAT = stringPreferencesKey("stream_wifi_format")
        val WIFI_MAX_BITRATE = intPreferencesKey("stream_wifi_max_bitrate")
        val CELLULAR_FORMAT = stringPreferencesKey("stream_cellular_format")
        val CELLULAR_MAX_BITRATE = intPreferencesKey("stream_cellular_max_bitrate")
        val OFFLINE_ONLY_MODE = booleanPreferencesKey("stream_offline_only_mode")

        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val serverConfig: Flow<ServerConfig?> = context.ampUserPrefsDataStore.data.map { prefs ->
        val isDemo = prefs[Keys.IS_DEMO_MODE] ?: false
        if (isDemo) {
            ServerConfig(
                baseUrl = "https://demo.amp.local",
                username = "demo",
                passwordOrApiKey = "",
                authMode = AuthMode.SUBSONIC_TOKEN,
                isDemoMode = true
            )
        } else {
            val baseUrl = prefs[Keys.BASE_URL].orEmpty()
            if (baseUrl.isBlank()) {
                null
            } else {
                val authMode = prefs[Keys.AUTH_MODE]
                    ?.let { runCatching { AuthMode.valueOf(it) }.getOrNull() }
                    ?: AuthMode.SUBSONIC_TOKEN
                ServerConfig(
                    baseUrl = baseUrl,
                    username = prefs[Keys.USERNAME].orEmpty(),
                    passwordOrApiKey = prefs[Keys.PASSWORD_OR_API_KEY].orEmpty(),
                    authMode = authMode,
                    isDemoMode = false
                )
            }
        }
    }

    val streamQualitySettings: Flow<StreamQualitySettings> = context.ampUserPrefsDataStore.data.map { prefs ->
        StreamQualitySettings(
            wifiProfile = TranscodingProfile(
                format = prefs[Keys.WIFI_FORMAT] ?: "raw",
                maxBitRateKbps = prefs[Keys.WIFI_MAX_BITRATE] ?: 0
            ),
            cellularProfile = TranscodingProfile(
                format = prefs[Keys.CELLULAR_FORMAT] ?: "opus",
                maxBitRateKbps = prefs[Keys.CELLULAR_MAX_BITRATE] ?: 192
            ),
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY_MODE] ?: false
        )
    }

    val dismissedUpdateTag: Flow<String?> = context.ampUserPrefsDataStore.data.map { prefs ->
        prefs[Keys.DISMISSED_UPDATE_TAG]
    }

    suspend fun saveServerConfig(config: ServerConfig) {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs[Keys.BASE_URL] = config.baseUrl
            prefs[Keys.USERNAME] = config.username
            prefs[Keys.PASSWORD_OR_API_KEY] = config.passwordOrApiKey
            prefs[Keys.AUTH_MODE] = config.authMode.name
            prefs[Keys.IS_DEMO_MODE] = config.isDemoMode
        }
    }

    suspend fun enableDemoMode() {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs[Keys.IS_DEMO_MODE] = true
        }
    }

    suspend fun clearServerConfig() {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.BASE_URL)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.PASSWORD_OR_API_KEY)
            prefs.remove(Keys.AUTH_MODE)
            prefs[Keys.IS_DEMO_MODE] = false
        }
    }

    suspend fun updateStreamQuality(settings: StreamQualitySettings) {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs[Keys.WIFI_FORMAT] = settings.wifiProfile.format
            prefs[Keys.WIFI_MAX_BITRATE] = settings.wifiProfile.maxBitRateKbps
            prefs[Keys.CELLULAR_FORMAT] = settings.cellularProfile.format
            prefs[Keys.CELLULAR_MAX_BITRATE] = settings.cellularProfile.maxBitRateKbps
            prefs[Keys.OFFLINE_ONLY_MODE] = settings.offlineOnlyMode
        }
    }

    suspend fun setDismissedUpdateTag(tagName: String?) {
        context.ampUserPrefsDataStore.edit { prefs ->
            if (tagName.isNullOrBlank()) {
                prefs.remove(Keys.DISMISSED_UPDATE_TAG)
            } else {
                prefs[Keys.DISMISSED_UPDATE_TAG] = tagName
            }
        }
    }
}
