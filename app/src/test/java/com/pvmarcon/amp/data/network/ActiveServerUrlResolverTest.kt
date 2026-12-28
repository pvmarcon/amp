package com.pvmarcon.amp.data.network

import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.ServerConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveServerUrlResolverTest {

    private val baseConfig = ServerConfig(
        baseUrl = "https://music.example.com",
        username = "pedro",
        passwordOrApiKey = "secret",
        authMode = AuthMode.SUBSONIC_TOKEN,
        isDemoMode = false,
        localBaseUrl = "http://192.168.1.50:4533",
        autoSwitchLocalUrl = true
    )

    @Test
    fun `uses local URL on Wi-Fi when local server is reachable and caches probe result`() = runTest {
        var probeCount = 0
        var lastProbedUrl: String? = null
        var nowMs = 1_000L

        val resolver = ActiveServerUrlResolver(
            probeReachable = { url ->
                probeCount++
                lastProbedUrl = url
                true
            },
            networkTypeProvider = { NetworkType.WIFI },
            clockMs = { nowMs }
        )

        val first = resolver.resolveActiveBaseUrl(baseConfig)
        assertEquals("http://192.168.1.50:4533", first)
        assertEquals("http://192.168.1.50:4533/rest/ping", lastProbedUrl)
        assertEquals(1, probeCount)
        assertEquals(
            ActiveEndpointInfo(activeUrl = "http://192.168.1.50:4533", isUsingLocal = true),
            resolver.activeEndpointInfo.value
        )

        // Within 30s cache window -> should not probe again
        nowMs += 10_000L
        val cached = resolver.resolveActiveBaseUrl(baseConfig)
        assertEquals("http://192.168.1.50:4533", cached)
        assertEquals(1, probeCount)

        // Force refresh bypasses cache
        val refreshed = resolver.resolveActiveBaseUrl(baseConfig, forceRefresh = true)
        assertEquals("http://192.168.1.50:4533", refreshed)
        assertEquals(2, probeCount)
    }

    @Test
    fun `falls back to external URL on Wi-Fi when local server is unreachable`() = runTest {
        var probeCount = 0
        val resolver = ActiveServerUrlResolver(
            probeReachable = {
                probeCount++
                false
            },
            networkTypeProvider = { NetworkType.WIFI }
        )

        val resolved = resolver.resolveActiveBaseUrl(baseConfig)

        assertEquals("https://music.example.com", resolved)
        assertEquals(1, probeCount)
        val info = resolver.activeEndpointInfo.value
        assertEquals("https://music.example.com", info?.activeUrl)
        assertFalse(info?.isUsingLocal ?: true)
    }

    @Test
    fun `uses external URL on cellular without probing local URL`() = runTest {
        var probeCount = 0
        val resolver = ActiveServerUrlResolver(
            probeReachable = {
                probeCount++
                true
            },
            networkTypeProvider = { NetworkType.CELLULAR }
        )

        val resolved = resolver.resolveActiveBaseUrl(baseConfig)

        assertEquals("https://music.example.com", resolved)
        assertEquals(0, probeCount)
        val info = resolver.activeEndpointInfo.value
        assertEquals("https://music.example.com", info?.activeUrl)
        assertFalse(info?.isUsingLocal ?: true)
    }

    @Test
    fun `uses external URL when autoSwitchLocalUrl is disabled without probing`() = runTest {
        var probeCount = 0
        val resolver = ActiveServerUrlResolver(
            probeReachable = {
                probeCount++
                true
            },
            networkTypeProvider = { NetworkType.WIFI }
        )

        val resolved = resolver.resolveActiveBaseUrl(baseConfig.copy(autoSwitchLocalUrl = false))

        assertEquals("https://music.example.com", resolved)
        assertEquals(0, probeCount)
        val info = resolver.activeEndpointInfo.value
        assertEquals("https://music.example.com", info?.activeUrl)
        assertFalse(info?.isUsingLocal ?: true)
    }

    @Test
    fun `uses external URL when localBaseUrl is blank or in demo mode without probing`() = runTest {
        var probeCount = 0
        val resolver = ActiveServerUrlResolver(
            probeReachable = {
                probeCount++
                true
            },
            networkTypeProvider = { NetworkType.WIFI }
        )

        val noLocal = resolver.resolveActiveBaseUrl(baseConfig.copy(localBaseUrl = "   "))
        assertEquals("https://music.example.com", noLocal)
        assertEquals(0, probeCount)

        val demo = resolver.resolveActiveBaseUrl(baseConfig.copy(isDemoMode = true))
        assertEquals("https://music.example.com", demo)
        assertEquals(0, probeCount)
        assertTrue(resolver.activeEndpointInfo.value?.isUsingLocal == false)
    }
}
