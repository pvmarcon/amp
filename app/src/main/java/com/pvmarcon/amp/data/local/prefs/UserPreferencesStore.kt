package com.pvmarcon.amp.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pvmarcon.amp.domain.model.AppLanguage
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ReplayGainMode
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
        val LOCAL_BASE_URL = stringPreferencesKey("server_local_base_url")
        val AUTO_SWITCH_LOCAL_URL = booleanPreferencesKey("server_auto_switch_local_url")
        val USERNAME = stringPreferencesKey("server_username")
        val PASSWORD_OR_API_KEY = stringPreferencesKey("server_password_or_api_key")
        val AUTH_MODE = stringPreferencesKey("server_auth_mode")
        val IS_DEMO_MODE = booleanPreferencesKey("server_is_demo_mode")

        val WIFI_FORMAT = stringPreferencesKey("stream_wifi_format")
        val WIFI_MAX_BITRATE = intPreferencesKey("stream_wifi_max_bitrate")
        val CELLULAR_FORMAT = stringPreferencesKey("stream_cellular_format")
        val CELLULAR_MAX_BITRATE = intPreferencesKey("stream_cellular_max_bitrate")
        val DOWNLOAD_FORMAT = stringPreferencesKey("stream_download_format")
        val DOWNLOAD_MAX_BITRATE = intPreferencesKey("stream_download_max_bitrate")
        val OFFLINE_ONLY_MODE = booleanPreferencesKey("stream_offline_only_mode")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("stream_download_wifi_only")
        val STREAM_CACHE_LIMIT_MB = intPreferencesKey("stream_cache_limit_mb")
        val REPLAY_GAIN_MODE = stringPreferencesKey("stream_replay_gain_mode")
        val AUDIO_ENHANCEMENT_MODE = stringPreferencesKey("audio_enhancement_mode")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")

        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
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
                    isDemoMode = false,
                    localBaseUrl = prefs[Keys.LOCAL_BASE_URL]?.takeIf { it.isNotBlank() },
                    autoSwitchLocalUrl = prefs[Keys.AUTO_SWITCH_LOCAL_URL] ?: true
                )
            }
        }
    }

    val streamQualitySettings: Flow<StreamQualitySettings> = context.ampUserPrefsDataStore.data.map { prefs ->
        val replayGainMode = prefs[Keys.REPLAY_GAIN_MODE]
            ?.let { runCatching { ReplayGainMode.valueOf(it) }.getOrNull() }
            ?: ReplayGainMode.OFF
        val audioEnhancementMode = prefs[Keys.AUDIO_ENHANCEMENT_MODE]
            ?.let { runCatching { AudioEnhancementMode.valueOf(it) }.getOrNull() }
            ?: AudioEnhancementMode.DYNAMIC
        StreamQualitySettings(
            wifiProfile = TranscodingProfile(
                format = prefs[Keys.WIFI_FORMAT] ?: "raw",
                maxBitRateKbps = prefs[Keys.WIFI_MAX_BITRATE] ?: 0
            ),
            cellularProfile = TranscodingProfile(
                format = prefs[Keys.CELLULAR_FORMAT] ?: "opus",
                maxBitRateKbps = prefs[Keys.CELLULAR_MAX_BITRATE] ?: 192
            ),
            downloadProfile = TranscodingProfile(
                format = prefs[Keys.DOWNLOAD_FORMAT] ?: "opus",
                maxBitRateKbps = prefs[Keys.DOWNLOAD_MAX_BITRATE] ?: 192
            ),
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY_MODE] ?: false,
            downloadWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
            streamCacheLimitMb = prefs[Keys.STREAM_CACHE_LIMIT_MB] ?: 1024,
            replayGainMode = replayGainMode,
            audioEnhancementMode = audioEnhancementMode,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 10)
        )
    }

    val dismissedUpdateTag: Flow<String?> = context.ampUserPrefsDataStore.data.map { prefs ->
        prefs[Keys.DISMISSED_UPDATE_TAG]
    }

    val appLanguage: Flow<AppLanguage> = context.ampUserPrefsDataStore.data.map { prefs ->
        AppLanguage.fromTag(prefs[Keys.APP_LANGUAGE])
    }

    suspend fun saveServerConfig(config: ServerConfig) {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs[Keys.BASE_URL] = config.baseUrl
            if (config.localBaseUrl.isNullOrBlank()) {
                prefs.remove(Keys.LOCAL_BASE_URL)
            } else {
                prefs[Keys.LOCAL_BASE_URL] = config.localBaseUrl
            }
            prefs[Keys.AUTO_SWITCH_LOCAL_URL] = config.autoSwitchLocalUrl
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
            prefs.remove(Keys.LOCAL_BASE_URL)
            prefs.remove(Keys.AUTO_SWITCH_LOCAL_URL)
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
            prefs[Keys.DOWNLOAD_FORMAT] = settings.downloadProfile.format
            prefs[Keys.DOWNLOAD_MAX_BITRATE] = settings.downloadProfile.maxBitRateKbps
            prefs[Keys.OFFLINE_ONLY_MODE] = settings.offlineOnlyMode
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = settings.downloadWifiOnly
            prefs[Keys.STREAM_CACHE_LIMIT_MB] = settings.streamCacheLimitMb
            prefs[Keys.REPLAY_GAIN_MODE] = settings.replayGainMode.name
            prefs[Keys.AUDIO_ENHANCEMENT_MODE] = settings.audioEnhancementMode.name
            prefs[Keys.CROSSFADE_SECONDS] = settings.crossfadeSeconds.coerceIn(0, 10)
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

    suspend fun setAppLanguage(language: AppLanguage) {
        context.ampUserPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.tag
        }
    }
}
