package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.remote.discovery.DeezerApi
import com.pvmarcon.amp.data.remote.discovery.LastFmApi
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.DiscoveryIntegrationsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class DiscoveryRepositoryTest {

    private lateinit var deezerServer: MockWebServer
    private lateinit var lastFmServer: MockWebServer
    private lateinit var deezerApi: DeezerApi
    private lateinit var lastFmApi: LastFmApi

    private var currentTimeMs: Long = 1_700_000_000_000L

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        deezerServer = MockWebServer().apply { start() }
        lastFmServer = MockWebServer().apply { start() }

        val client = OkHttpClient.Builder().build()
        val converter = json.asConverterFactory("application/json".toMediaType())

        deezerApi = Retrofit.Builder()
            .baseUrl(deezerServer.url("/"))
            .client(client)
            .addConverterFactory(converter)
            .build()
            .create(DeezerApi::class.java)

        lastFmApi = Retrofit.Builder()
            .baseUrl(lastFmServer.url("/"))
            .client(client)
            .addConverterFactory(converter)
            .build()
            .create(LastFmApi::class.java)
    }

    @After
    fun tearDown() {
        deezerServer.shutdown()
        lastFmServer.shutdown()
    }

    private fun createRepository(
        albums: List<Album> = defaultLocalAlbums(),
        artists: List<Artist> = defaultLocalArtists(),
        isDemoMode: Boolean = false,
        lastFmApiKey: String = ""
    ): DiscoveryRepositoryImpl {
        val configFlow = MutableStateFlow(
            DiscoveryIntegrationsConfig(lastFmApiKey = lastFmApiKey)
        )
        return DiscoveryRepositoryImpl(
            integrationsConfigFlow = configFlow,
            onUpdateSlskdConfig = { slskd -> configFlow.value = configFlow.value.copy(slskd = slskd) },
            onUpdateLastFmApiKey = { key -> configFlow.value = configFlow.value.copy(lastFmApiKey = key.trim()) },
            deezerApi = deezerApi,
            lastFmApi = lastFmApi,
            albumsProvider = { albums },
            artistsProvider = { artists },
            isDemoModeProvider = { isDemoMode },
            clockMs = { currentTimeMs },
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    private fun defaultLocalArtists(): List<Artist> = listOf(
        Artist(
            id = "ar-daft",
            name = "Daft Punk",
            albumCount = 3,
            coverArtId = "cov-daft"
        )
    )

    private fun defaultLocalAlbums(): List<Album> = listOf(
        Album(
            id = "al-cross",
            title = "Cross",
            artist = "Justice",
            artistId = "ar-justice",
            year = 2007,
            genre = "Electronic",
            songCount = 12,
            durationSeconds = 2880,
            coverArtId = "cov-cross"
        )
    )

    private fun installStandardDeezerDispatcher() {
        deezerServer.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when (path) {
                    "/search/artist" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {
                              "data": [
                                { "id": 27, "name": "Daft Punk" }
                              ]
                            }
                            """.trimIndent()
                        )
                    "/artist/27/related" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {
                              "data": [
                                { "id": 100, "name": "Justice" },
                                { "id": 200, "name": "Air" }
                              ]
                            }
                            """.trimIndent()
                        )
                    "/artist/100/albums" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {
                              "data": [
                                {
                                  "id": 1001,
                                  "title": "Cross",
                                  "cover_xl": "https://cdn.example/cross-xl.jpg",
                                  "release_date": "2007-06-11",
                                  "record_type": "album"
                                },
                                {
                                  "id": 1002,
                                  "title": "Audio, Video, Disco",
                                  "cover_big": "https://cdn.example/avd-big.jpg",
                                  "release_date": "2011-10-24",
                                  "record_type": "album"
                                }
                              ]
                            }
                            """.trimIndent()
                        )
                    "/artist/200/albums" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {
                              "data": [
                                {
                                  "id": 2001,
                                  "title": "Moon Safari",
                                  "cover_medium": "https://cdn.example/moon-med.jpg",
                                  "release_date": "1998-01-16",
                                  "record_type": "album"
                                }
                              ]
                            }
                            """.trimIndent()
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
    }

    @Test
    fun `deezer seed resolves related artists albums and cross-references local library prioritizing missing albums`() = runTest {
        installStandardDeezerDispatcher()
        val repository = createRepository()

        val result = repository.refreshRecommendations(force = true)

        assertTrue(result.isSuccess)
        val recommendations = result.getOrThrow()
        assertEquals(3, recommendations.size)

        // Missing albums must appear before albums already in the local library.
        assertFalse(recommendations[0].inLibrary)
        assertNull(recommendations[0].localAlbumId)
        assertEquals("Audio, Video, Disco", recommendations[0].albumTitle)
        assertEquals("Justice", recommendations[0].artistName)
        assertEquals("https://cdn.example/avd-big.jpg", recommendations[0].coverArtUrl)
        assertEquals(2011, recommendations[0].year)
        assertEquals(DiscoveryRepositoryImpl.SOURCE_DEEZER, recommendations[0].source)

        assertFalse(recommendations[1].inLibrary)
        assertEquals("Moon Safari", recommendations[1].albumTitle)
        assertEquals("Air", recommendations[1].artistName)
        assertEquals("https://cdn.example/moon-med.jpg", recommendations[1].coverArtUrl)
        assertEquals(1998, recommendations[1].year)

        // Album already in Navidrome library is marked inLibrary = true with localAlbumId and sorted after missing ones.
        assertTrue(recommendations[2].inLibrary)
        assertEquals("al-cross", recommendations[2].localAlbumId)
        assertEquals("Cross", recommendations[2].albumTitle)
        assertEquals("Justice", recommendations[2].artistName)

        // Flow reflects the refreshed list.
        assertEquals(recommendations, repository.observeRecommendations().first())
        assertEquals(0, lastFmServer.requestCount)
    }

    @Test
    fun `in-memory cache avoids duplicate HTTP calls within TTL unless force is true`() = runTest {
        installStandardDeezerDispatcher()
        val repository = createRepository()

        val first = repository.refreshRecommendations(force = false)
        assertTrue(first.isSuccess)
        val initialRequestCount = deezerServer.requestCount
        assertTrue(initialRequestCount > 0)

        // Advance 10 minutes (within 30-min TTL) -> cache hit, 0 new HTTP requests.
        currentTimeMs += 10L * 60L * 1000L
        val second = repository.refreshRecommendations(force = false)
        assertTrue(second.isSuccess)
        assertEquals(first.getOrThrow(), second.getOrThrow())
        assertEquals(initialRequestCount, deezerServer.requestCount)

        // Force refresh bypasses cache and performs HTTP requests again.
        val forced = repository.refreshRecommendations(force = true)
        assertTrue(forced.isSuccess)
        assertEquals(initialRequestCount * 2, deezerServer.requestCount)
    }

    @Test
    fun `demo mode returns curated recommendations with zero HTTP requests`() = runTest {
        val repository = createRepository(isDemoMode = true)

        val result = repository.refreshRecommendations(force = true)

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(6, items.size)
        assertTrue(items.any { !it.inLibrary })
        assertTrue(items.all { it.source == DiscoveryRepositoryImpl.SOURCE_DEMO })
        assertEquals(0, deezerServer.requestCount)
        assertEquals(0, lastFmServer.requestCount)
        assertEquals(items, repository.observeRecommendations().first())
    }
}
