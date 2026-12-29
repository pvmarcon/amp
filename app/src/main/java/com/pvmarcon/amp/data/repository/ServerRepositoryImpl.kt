package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.db.AmpDatabase
import com.pvmarcon.amp.data.local.prefs.PlaybackSessionStore
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.network.ActiveServerUrlResolver
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
import com.pvmarcon.amp.domain.model.ConnectionResult
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerRepositoryImpl @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore,
    private val playbackSessionStore: PlaybackSessionStore,
    private val subsonicApi: SubsonicApi,
    private val database: AmpDatabase,
    private val activeServerUrlResolver: ActiveServerUrlResolver
) : ServerRepository {

    private data class CoverArtUrlKey(
        val activeUrl: String,
        val coverArtId: String,
        val sizePx: Int
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cachedConfig = AtomicReference<ServerConfig?>(null)
    private val coverArtUrlCache = ConcurrentHashMap<CoverArtUrlKey, String>()

    init {
        scope.launch {
            userPreferencesStore.serverConfig.collect { config ->
                val previous = cachedConfig.getAndSet(config)
                if (previous != config) {
                    coverArtUrlCache.clear()
                }
                if (config == null) {
                    activeServerUrlResolver.reset()
                } else {
                    activeServerUrlResolver.resolveActiveBaseUrl(config)
                }
            }
        }
    }

    override val serverConfig: Flow<ServerConfig?> = userPreferencesStore.serverConfig

    override val streamQualitySettings: Flow<StreamQualitySettings> =
        userPreferencesStore.streamQualitySettings

    override val activeEndpointInfo: StateFlow<ActiveEndpointInfo?> =
        activeServerUrlResolver.activeEndpointInfo

    override suspend fun resolveActiveBaseUrl(forceRefresh: Boolean): String? {
        val config = cachedConfig.get() ?: userPreferencesStore.serverConfig.first() ?: return null
        return activeServerUrlResolver.resolveActiveBaseUrl(
            config = config,
            forceRefresh = forceRefresh
        )
    }

    override suspend fun testConnection(config: ServerConfig): ConnectionResult {
        if (config.isDemoMode) {
            return ConnectionResult.Success(
                serverVersion = "Demo 1.0",
                isOpenSubsonic = true
            )
        }

        val normalizedUrl = SubsonicAuth.normalizeBaseUrl(config.baseUrl)
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            return ConnectionResult.Error("Informe uma URL válida começando com http:// ou https://.")
        }

        val normalizedConfig = config.copy(baseUrl = normalizedUrl)
        return withContext(Dispatchers.IO) {
            try {
                val url = SubsonicAuth.endpointUrl(normalizedConfig.baseUrl, "ping")
                val auth = SubsonicAuth.buildAuthQueryMap(normalizedConfig)
                val envelope = subsonicApi.ping(url = url, auth = auth)
                val response = envelope.response

                if (response.isOk) {
                    ConnectionResult.Success(
                        serverVersion = response.serverVersion ?: response.version,
                        isOpenSubsonic = response.openSubsonic
                    )
                } else {
                    val serverMsg = response.error?.message?.takeIf { it.isNotBlank() }
                        ?: "Credenciais inválidas ou servidor indisponível."
                    ConnectionResult.Error(serverMsg)
                }
            } catch (e: IOException) {
                ConnectionResult.Error("Não foi possível alcançar o servidor. Verifique a URL e a conexão.")
            } catch (e: Exception) {
                ConnectionResult.Error(e.message ?: "Erro ao conectar ao servidor.")
            }
        }
    }

    override suspend fun saveServerConfig(config: ServerConfig) {
        val normalizedLocal = config.localBaseUrl
            ?.let { SubsonicAuth.normalizeBaseUrl(it) }
            ?.takeIf { it.isNotBlank() }
        val normalized = config.copy(
            baseUrl = SubsonicAuth.normalizeBaseUrl(config.baseUrl),
            localBaseUrl = normalizedLocal,
            isDemoMode = false
        )
        cachedConfig.set(normalized)
        coverArtUrlCache.clear()
        activeServerUrlResolver.clearCache()
        userPreferencesStore.saveServerConfig(normalized)
        activeServerUrlResolver.resolveActiveBaseUrl(normalized, forceRefresh = true)
    }

    override suspend fun enableDemoMode() {
        coverArtUrlCache.clear()
        activeServerUrlResolver.clearCache()
        userPreferencesStore.enableDemoMode()
    }

    override suspend fun disconnect() {
        cachedConfig.set(null)
        coverArtUrlCache.clear()
        activeServerUrlResolver.reset()
        userPreferencesStore.clearServerConfig()
        playbackSessionStore.clear()
        withContext(Dispatchers.IO) {
            database.songDao().deleteAll()
            database.albumDao().deleteAll()
            database.artistDao().deleteAll()
            database.playlistDao().deleteAll()
            database.genreDao().deleteAll()
        }
    }

    override suspend fun updateStreamQuality(settings: StreamQualitySettings) {
        userPreferencesStore.updateStreamQuality(settings)
    }

    override fun buildCoverArtUrl(coverArtId: String?, sizePx: Int): String? {
        if (coverArtId.isNullOrBlank()) return null
        val config = cachedConfig.get() ?: return null
        if (config.isDemoMode || coverArtId.startsWith("demo-")) return null
        val activeUrl = activeEndpointInfo.value?.activeUrl?.takeIf { it.isNotBlank() } ?: config.baseUrl
        val cacheKey = CoverArtUrlKey(activeUrl = activeUrl, coverArtId = coverArtId, sizePx = sizePx)
        coverArtUrlCache[cacheKey]?.let { return it }

        val effectiveConfig = if (activeUrl != config.baseUrl) {
            config.copy(baseUrl = activeUrl)
        } else {
            config
        }
        val builtUrl = runCatching {
            SubsonicAuth.buildCoverArtUrl(
                config = effectiveConfig,
                coverArtId = coverArtId,
                sizePx = sizePx
            )
        }.getOrNull() ?: return null

        return coverArtUrlCache.putIfAbsent(cacheKey, builtUrl) ?: builtUrl
    }
}
