package com.pvmarcon.amp.data.remote.subsonic

import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.TranscodingProfile
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubsonicAuthTest {

    @Test
    fun `normalizeBaseUrl trims whitespace and trailing slashes`() {
        assertEquals(
            "https://music.example.com",
            SubsonicAuth.normalizeBaseUrl("  https://music.example.com///  ")
        )
        assertEquals(
            "https://music.example.com/rest/ping",
            SubsonicAuth.endpointUrl("https://music.example.com/", "/ping")
        )
    }

    @Test
    fun `buildAuthQueryMap computes valid MD5 token for SUBSONIC_TOKEN mode`() {
        val config = ServerConfig(
            baseUrl = "https://music.example.com",
            username = "pedro",
            passwordOrApiKey = "sesame",
            authMode = AuthMode.SUBSONIC_TOKEN
        )

        val query = SubsonicAuth.buildAuthQueryMap(config = config, salt = "c19b2d")

        assertEquals("1.16.1", query["v"])
        assertEquals("amp", query["c"])
        assertEquals("json", query["f"])
        assertEquals("pedro", query["u"])
        assertEquals("c19b2d", query["s"])
        // MD5("sesamec19b2d") = 26719a1196d2a940705a59634eb18eab
        assertEquals("26719a1196d2a940705a59634eb18eab", query["t"])
        assertNull(query["apiKey"])
    }

    @Test
    fun `buildAuthQueryMap uses apiKey for API_KEY mode`() {
        val config = ServerConfig(
            baseUrl = "https://music.example.com",
            username = "pedro",
            passwordOrApiKey = "nd-secret-api-key",
            authMode = AuthMode.API_KEY
        )

        val query = SubsonicAuth.buildAuthQueryMap(config = config)

        assertEquals("1.16.1", query["v"])
        assertEquals("amp", query["c"])
        assertEquals("json", query["f"])
        assertEquals("nd-secret-api-key", query["apiKey"])
        assertNull(query["t"])
        assertNull(query["s"])
    }

    @Test
    fun `buildStreamUrl omits format and maxBitRate for raw unlimited profile`() {
        val config = ServerConfig(
            baseUrl = "https://music.example.com/",
            username = "pedro",
            passwordOrApiKey = "secret",
            authMode = AuthMode.SUBSONIC_TOKEN
        )

        val url = SubsonicAuth.buildStreamUrl(
            config = config,
            songId = "song-99",
            profile = TranscodingProfile(format = "raw", maxBitRateKbps = 0),
            salt = "fixedsalt"
        ).toHttpUrl()

        assertEquals("/rest/stream", url.encodedPath)
        assertEquals("song-99", url.queryParameter("id"))
        assertNull(url.queryParameter("format"))
        assertNull(url.queryParameter("maxBitRate"))
    }

    @Test
    fun `buildStreamUrl includes format and maxBitRate for transcoding profile`() {
        val config = ServerConfig(
            baseUrl = "https://music.example.com",
            username = "pedro",
            passwordOrApiKey = "api-key-123",
            authMode = AuthMode.API_KEY
        )

        val url = SubsonicAuth.buildStreamUrl(
            config = config,
            songId = "song-42",
            profile = TranscodingProfile(format = "OPUS", maxBitRateKbps = 192)
        ).toHttpUrl()

        assertEquals("song-42", url.queryParameter("id"))
        assertEquals("opus", url.queryParameter("format"))
        assertEquals("192", url.queryParameter("maxBitRate"))
        assertEquals("api-key-123", url.queryParameter("apiKey"))
    }

    @Test
    fun `buildCoverArtUrl is deterministic for caching and includes size`() {
        val config = ServerConfig(
            baseUrl = "https://music.example.com",
            username = "pedro",
            passwordOrApiKey = "secret",
            authMode = AuthMode.SUBSONIC_TOKEN
        )

        val url1 = SubsonicAuth.buildCoverArtUrl(config, "al-123", sizePx = 600)
        val url2 = SubsonicAuth.buildCoverArtUrl(config, "al-123", sizePx = 600)

        assertEquals(url1, url2)
        val parsed = url1.toHttpUrl()
        assertEquals("/rest/getCoverArt", parsed.encodedPath)
        assertEquals("al-123", parsed.queryParameter("id"))
        assertEquals("600", parsed.queryParameter("size"))
    }
}
