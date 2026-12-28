package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlaybackSourceResolverTest {

    private val baseSong = Song(
        id = "song-7",
        title = "Neon na Avenida",
        artist = "Noite Elétrica",
        artistId = "ar-1",
        album = "Frequência Noturna",
        albumId = "al-1",
        trackNumber = 1,
        durationSeconds = 218,
        year = 2024,
        genre = "Synthwave",
        coverArtId = "cov-1"
    )

    private val remoteConfig = ServerConfig(
        baseUrl = "https://navidrome.local",
        username = "pedro",
        passwordOrApiKey = "secret",
        authMode = AuthMode.SUBSONIC_TOKEN,
        isDemoMode = false
    )

    private val demoConfig = ServerConfig(
        baseUrl = "https://demo.amp.local",
        username = "demo",
        passwordOrApiKey = "",
        isDemoMode = true
    )

    private val defaultQuality = StreamQualitySettings(
        wifiProfile = TranscodingProfile(format = "raw", maxBitRateKbps = 0),
        cellularProfile = TranscodingProfile(format = "opus", maxBitRateKbps = 192),
        offlineOnlyMode = false
    )

    @Test
    fun `prefers local downloaded file over remote stream or demo mode`() {
        val offlineSong = baseSong.copy(
            downloadStatus = DownloadStatus.DOWNLOADED,
            localPath = "/data/user/0/com.pvmarcon.amp/files/offline/song-7.flac"
        )

        val resolved = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = offlineSong,
            config = remoteConfig,
            settings = defaultQuality.copy(offlineOnlyMode = true),
            networkType = NetworkType.CELLULAR
        )

        assertNotNull(resolved)
        assertTrue(resolved!!.startsWith("file://"))
        assertTrue(resolved.endsWith("/song-7.flac"))
    }

    @Test
    fun `returns amp-demo URI in Demo Mode`() {
        val resolved = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = baseSong,
            config = demoConfig,
            settings = defaultQuality,
            networkType = NetworkType.WIFI
        )

        assertEquals("amp-demo://song-7", resolved)
    }

    @Test
    fun `returns null when offlineOnlyMode is enabled and song is not downloaded`() {
        val resolved = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = baseSong,
            config = remoteConfig,
            settings = defaultQuality.copy(offlineOnlyMode = true),
            networkType = NetworkType.WIFI
        )

        assertNull(resolved)
    }

    @Test
    fun `uses raw Wi-Fi profile and opus 192 cellular profile`() {
        val wifiUrl = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = baseSong,
            config = remoteConfig,
            settings = defaultQuality,
            networkType = NetworkType.WIFI
        )!!.toHttpUrl()

        assertEquals("song-7", wifiUrl.queryParameter("id"))
        assertNull(wifiUrl.queryParameter("format"))
        assertNull(wifiUrl.queryParameter("maxBitRate"))

        val cellularUrl = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = baseSong,
            config = remoteConfig,
            settings = defaultQuality,
            networkType = NetworkType.CELLULAR
        )!!.toHttpUrl()

        assertEquals("song-7", cellularUrl.queryParameter("id"))
        assertEquals("opus", cellularUrl.queryParameter("format"))
        assertEquals("192", cellularUrl.queryParameter("maxBitRate"))
    }

    @Test
    fun `returns null when no server is configured and song has no local file`() {
        val resolved = DefaultPlaybackSourceResolver.resolveMediaUrl(
            song = baseSong,
            config = null,
            settings = defaultQuality,
            networkType = NetworkType.WIFI
        )

        assertNull(resolved)
    }
}
