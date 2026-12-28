package com.pvmarcon.amp.data.network

import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActiveServerUrlResolver internal constructor(
    private val probeReachable: suspend (String) -> Boolean,
    private val networkTypeProvider: () -> NetworkType,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        networkMonitor: NetworkMonitor
    ) : this(
        probeReachable = createDefaultProbe(okHttpClient),
        networkTypeProvider = { networkMonitor.networkType.value }
    )

    private data class ProbeCacheEntry(
        val localBaseUrl: String,
        val isReachable: Boolean,
        val checkedAtMs: Long
    )

    private val probeMutex = Mutex()
    private var cachedProbe: ProbeCacheEntry? = null

    private val _activeEndpointInfo = MutableStateFlow<ActiveEndpointInfo?>(null)
    val activeEndpointInfo: StateFlow<ActiveEndpointInfo?> = _activeEndpointInfo.asStateFlow()

    suspend fun resolveActiveBaseUrl(
        config: ServerConfig,
        forceRefresh: Boolean = false
    ): String {
        val externalUrl = SubsonicAuth.normalizeBaseUrl(config.baseUrl)
        val localUrl = config.localBaseUrl
            ?.let { SubsonicAuth.normalizeBaseUrl(it) }
            ?.takeIf { it.isNotBlank() }

        if (config.isDemoMode || localUrl == null || !config.autoSwitchLocalUrl) {
            updateActiveEndpoint(activeUrl = externalUrl, isUsingLocal = false)
            return externalUrl
        }

        if (networkTypeProvider() != NetworkType.WIFI) {
            updateActiveEndpoint(activeUrl = externalUrl, isUsingLocal = false)
            return externalUrl
        }

        val isLocalReachable = checkLocalReachable(localUrl = localUrl, forceRefresh = forceRefresh)
        return if (isLocalReachable) {
            updateActiveEndpoint(activeUrl = localUrl, isUsingLocal = true)
            localUrl
        } else {
            updateActiveEndpoint(activeUrl = externalUrl, isUsingLocal = false)
            externalUrl
        }
    }

    fun clearCache() {
        cachedProbe = null
    }

    fun reset() {
        cachedProbe = null
        _activeEndpointInfo.value = null
    }

    private suspend fun checkLocalReachable(
        localUrl: String,
        forceRefresh: Boolean
    ): Boolean = probeMutex.withLock {
        val now = clockMs()
        val cached = cachedProbe
        if (!forceRefresh &&
            cached != null &&
            cached.localBaseUrl == localUrl &&
            (now - cached.checkedAtMs) < CACHE_TTL_MS
        ) {
            return@withLock cached.isReachable
        }

        val pingUrl = SubsonicAuth.endpointUrl(localUrl, "ping")
        val reachable = runCatching { probeReachable(pingUrl) }.getOrDefault(false)
        cachedProbe = ProbeCacheEntry(
            localBaseUrl = localUrl,
            isReachable = reachable,
            checkedAtMs = clockMs()
        )
        return@withLock reachable
    }

    private fun updateActiveEndpoint(activeUrl: String, isUsingLocal: Boolean) {
        val next = ActiveEndpointInfo(activeUrl = activeUrl, isUsingLocal = isUsingLocal)
        if (_activeEndpointInfo.value != next) {
            _activeEndpointInfo.value = next
        }
    }

    companion object {
        internal const val PROBE_TIMEOUT_MS = 1_500L
        internal const val CACHE_TTL_MS = 30_000L

        private fun createDefaultProbe(okHttpClient: OkHttpClient): suspend (String) -> Boolean {
            val fastClient = okHttpClient.newBuilder()
                .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .writeTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .callTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .build()

            return { pingUrl ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        val request = Request.Builder()
                            .url(pingUrl)
                            .get()
                            .build()
                        fastClient.newCall(request).execute().use { response ->
                            response.isSuccessful
                        }
                    }.getOrDefault(false)
                }
            }
        }
    }
}
