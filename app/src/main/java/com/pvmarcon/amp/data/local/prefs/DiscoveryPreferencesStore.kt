package com.pvmarcon.amp.data.local.prefs

import android.content.Context
import com.pvmarcon.amp.domain.model.DiscoveryIntegrationsConfig
import com.pvmarcon.amp.domain.model.SlskdConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiscoveryPreferencesStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _config = MutableStateFlow(loadPersisted())
    val config: StateFlow<DiscoveryIntegrationsConfig> = _config.asStateFlow()

    fun updateSlskdConfig(slskdConfig: SlskdConfig) {
        synchronized(lock) {
            val normalized = SlskdConfig(
                baseUrl = normalizeBaseUrl(slskdConfig.baseUrl),
                apiKey = slskdConfig.apiKey.trim()
            )
            val updated = _config.value.copy(slskd = normalized)
            if (updated == _config.value) return
            _config.value = updated
            prefs.edit().apply {
                if (normalized.baseUrl.isBlank()) {
                    remove(KEY_SLSKD_BASE_URL)
                } else {
                    putString(KEY_SLSKD_BASE_URL, normalized.baseUrl)
                }
                if (normalized.apiKey.isBlank()) {
                    remove(KEY_SLSKD_API_KEY)
                } else {
                    putString(KEY_SLSKD_API_KEY, normalized.apiKey)
                }
            }.apply()
        }
    }

    fun updateLastFmApiKey(apiKey: String) {
        synchronized(lock) {
            val normalizedKey = apiKey.trim()
            val updated = _config.value.copy(lastFmApiKey = normalizedKey)
            if (updated == _config.value) return
            _config.value = updated
            prefs.edit().apply {
                if (normalizedKey.isBlank()) {
                    remove(KEY_LASTFM_API_KEY)
                } else {
                    putString(KEY_LASTFM_API_KEY, normalizedKey)
                }
            }.apply()
        }
    }

    private fun loadPersisted(): DiscoveryIntegrationsConfig {
        val baseUrl = normalizeBaseUrl(prefs.getString(KEY_SLSKD_BASE_URL, "").orEmpty())
        val slskdApiKey = prefs.getString(KEY_SLSKD_API_KEY, "").orEmpty().trim()
        val lastFmApiKey = prefs.getString(KEY_LASTFM_API_KEY, "").orEmpty().trim()
        return DiscoveryIntegrationsConfig(
            slskd = SlskdConfig(
                baseUrl = baseUrl,
                apiKey = slskdApiKey
            ),
            lastFmApiKey = lastFmApiKey
        )
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/')

    private companion object {
        const val PREFS_NAME = "amp_discovery_integrations"
        const val KEY_SLSKD_BASE_URL = "slskd_base_url"
        const val KEY_SLSKD_API_KEY = "slskd_api_key"
        const val KEY_LASTFM_API_KEY = "lastfm_api_key"
    }
}
