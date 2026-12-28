package com.pvmarcon.amp.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.pvmarcon.amp.domain.model.NetworkType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkType = MutableStateFlow(resolveCurrentNetworkType())
    val networkType: StateFlow<NetworkType> = _networkType.asStateFlow()

    init {
        registerCallback()
    }

    private fun registerCallback() {
        val cm = connectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        val capabilities = runCatching {
                            cm.getNetworkCapabilities(network)
                        }.getOrNull()
                        _networkType.value = resolveFromCapabilities(capabilities)
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities
                    ) {
                        _networkType.value = resolveFromCapabilities(networkCapabilities)
                    }

                    override fun onLost(network: Network) {
                        _networkType.value = resolveCurrentNetworkType()
                    }
                }
            )
        }
    }

    private fun resolveCurrentNetworkType(): NetworkType {
        val cm = connectivityManager ?: return NetworkType.WIFI
        val capabilities = runCatching {
            cm.getNetworkCapabilities(cm.activeNetwork)
        }.getOrNull()
        return resolveFromCapabilities(capabilities)
    }

    private fun resolveFromCapabilities(capabilities: NetworkCapabilities?): NetworkType {
        if (capabilities == null) return NetworkType.WIFI
        val isUnmeteredLocalTransport =
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return if (isUnmeteredLocalTransport) {
            NetworkType.WIFI
        } else {
            NetworkType.CELLULAR
        }
    }
}
