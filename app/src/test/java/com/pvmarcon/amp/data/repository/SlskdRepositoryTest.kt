package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.remote.slskd.SlskdApi
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdConfig
import com.pvmarcon.amp.domain.model.SlskdConnectionResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdRemoteFile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class SlskdRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var api: SlskdApi

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SlskdApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun configuredSlskd(): SlskdConfig = SlskdConfig(
        baseUrl = server.url("/").toString().trimEnd('/'),
        apiKey = "test-api-key"
    )

    private fun kotlinx.coroutines.test.TestScope.createRepository(
        config: SlskdConfig = configuredSlskd(),
        isDemoMode: Boolean = false
    ): SlskdRepositoryImpl = SlskdRepositoryImpl(
        slskdApi = api,
        configProvider = { config },
        isDemoModeProvider = { isDemoMode },
        pollIntervalMs = 1L,
        maxPollDurationMs = 5_000L,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler)
    )

    @Test
    fun `testConnection returns Connected with version and server status`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "version": { "full": "0.21.2+abc", "current": "0.21.2" },
                      "server": { "state": "Connected, LoggedIn", "isConnected": true, "isLoggedIn": true }
                    }
                    """.trimIndent()
                )
        )

        val repo = createRepository()
        val result = repo.testConnection(configuredSlskd())

        assertTrue(result is SlskdConnectionResult.Connected)
        val connected = result as SlskdConnectionResult.Connected
        assertTrue(connected.serverConnected)
        assertEquals("0.21.2", connected.version)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v0/application", request.path)
        assertEquals("test-api-key", request.getHeader("X-API-Key"))
    }

    @Test
    fun `testConnection returns PT-BR error on HTTP 401`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        val repo = createRepository()
        val result = repo.testConnection(configuredSlskd())

        assertTrue(result is SlskdConnectionResult.Error)
        assertTrue((result as SlskdConnectionResult.Error).message.contains("401"))
    }

    @Test
    fun `searchAlbums executes POST then polls GET until complete and always DELETEs search`() = runTest {
        // 1. POST /api/v0/searches
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "id": "search-123",
                      "searchText": "Pink Floyd Dark Side",
                      "state": "InProgress",
                      "isComplete": false,
                      "responses": []
                    }
                    """.trimIndent()
                )
        )
        // 2. First poll GET -> still in progress
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "id": "search-123",
                      "searchText": "Pink Floyd Dark Side",
                      "state": "InProgress",
                      "isComplete": false,
                      "responses": []
                    }
                    """.trimIndent()
                )
        )
        // 3. Second poll GET -> complete with responses (including a locked file to ignore)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "id": "search-123",
                      "searchText": "Pink Floyd Dark Side",
                      "state": "Completed, TimedOut",
                      "isComplete": true,
                      "responses": [
                        {
                          "username": "hi_res_user",
                          "hasFreeUploadSlot": true,
                          "queueLength": 0,
                          "uploadSpeed": 3500000,
                          "files": [
                            {
                              "filename": "Music\\Pink Floyd\\1973 - Dark Side of the Moon [FLAC]\\01 - Speak to Me.flac",
                              "size": 42000000,
                              "bitRate": 2400,
                              "bitDepth": 24,
                              "sampleRate": 96000,
                              "isLocked": false
                            },
                            {
                              "filename": "Music\\Pink Floyd\\1973 - Dark Side of the Moon [FLAC]\\02 - Breathe.flac",
                              "size": 58000000,
                              "bitRate": 2450,
                              "bitDepth": 24,
                              "sampleRate": 96000,
                              "isLocked": false
                            },
                            {
                              "filename": "Music\\Pink Floyd\\1973 - Dark Side of the Moon [FLAC]\\03 - Locked.flac",
                              "size": 50000000,
                              "bitRate": 2400,
                              "bitDepth": 24,
                              "isLocked": true
                            }
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )
        // 4. DELETE /api/v0/searches/search-123
        server.enqueue(MockResponse().setResponseCode(204))

        val repo = createRepository()
        val result = repo.searchAlbums("Pink Floyd Dark Side", SlskdQualityFilter.FLAC_ONLY)

        assertTrue(result.isSuccess)
        val albums = result.getOrThrow()
        assertEquals(1, albums.size)
        assertEquals("Pink Floyd", albums[0].displayArtist)
        assertEquals("Dark Side of the Moon", albums[0].displayTitle)
        assertEquals("FLAC 24-bit", albums[0].formatLabel)
        assertEquals(2, albums[0].trackCount)

        val req1 = server.takeRequest()
        assertEquals("POST", req1.method)
        assertEquals("/api/v0/searches", req1.path)
        assertEquals("test-api-key", req1.getHeader("X-API-Key"))

        val req2 = server.takeRequest()
        assertEquals("GET", req2.method)
        assertEquals("/api/v0/searches/search-123?includeResponses=true", req2.path)

        val req3 = server.takeRequest()
        assertEquals("GET", req3.method)
        assertEquals("/api/v0/searches/search-123?includeResponses=true", req3.path)

        val req4 = server.takeRequest()
        assertEquals("DELETE", req4.method)
        assertEquals("/api/v0/searches/search-123", req4.path)
    }

    @Test
    fun `searchAlbums still cleans up via DELETE when polling fails`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"id":"search-err","isComplete":false,"responses":[]}""")
        )
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(204))

        val repo = createRepository()
        val result = repo.searchAlbums("Radiohead", SlskdQualityFilter.ANY)

        assertTrue(result.isFailure)
        assertEquals("POST", server.takeRequest().method)
        assertEquals("GET", server.takeRequest().method)
        val deleteReq = server.takeRequest()
        assertEquals("DELETE", deleteReq.method)
        assertEquals("/api/v0/searches/search-err", deleteReq.path)
    }

    @Test
    fun `enqueueAlbumDownload encodes username and posts file list`() = runTest {
        server.enqueue(MockResponse().setResponseCode(201))

        val album = SlskdAlbumResult(
            id = "vinyl fan::Music\\Album",
            username = "vinyl fan",
            folderPath = "Music\\Album",
            displayTitle = "Album",
            displayArtist = "Artist",
            formatLabel = "FLAC",
            isFlac = true,
            isLossless = true,
            avgBitRateKbps = 950,
            trackCount = 2,
            totalSizeBytes = 60_000_000L,
            hasFreeUploadSlot = true,
            queueLength = 0,
            uploadSpeedBytesPerSec = 2_000_000L,
            files = listOf(
                SlskdRemoteFile("Music\\Album\\01.flac", 30_000_000L),
                SlskdRemoteFile("Music\\Album\\02.flac", 30_000_000L)
            )
        )

        val repo = createRepository()
        val result = repo.enqueueAlbumDownload(album)

        assertTrue(result.isSuccess)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v0/transfers/downloads/vinyl%20fan", req.path)
        assertEquals("test-api-key", req.getHeader("X-API-Key"))
        val body = req.body.readUtf8()
        assertTrue(body.contains("01.flac"))
        assertTrue(body.contains("30000000"))
    }

    @Test
    fun `getActiveDownloads flattens nested directories and maps slskd compound states`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "username": "peer_a",
                        "directories": [
                          {
                            "directory": "Music\\Album",
                            "fileCount": 3,
                            "files": [
                              {
                                "id": "t1",
                                "username": "peer_a",
                                "filename": "Music\\Album\\01 - Done.flac",
                                "size": 1000,
                                "state": "Completed, Succeeded",
                                "bytesTransferred": 1000,
                                "percentComplete": 100.0
                              },
                              {
                                "id": "t2",
                                "username": "peer_a",
                                "filename": "Music\\Album\\02 - Active.flac",
                                "size": 2000,
                                "state": "InProgress",
                                "bytesTransferred": 1000,
                                "percentComplete": 50.0
                              },
                              {
                                "id": "t3",
                                "username": "peer_a",
                                "filename": "Music\\Album\\03 - Failed.flac",
                                "size": 2000,
                                "state": "Completed, Errored",
                                "bytesTransferred": 200,
                                "percentComplete": 10.0
                              },
                              {
                                "id": "t4",
                                "username": "peer_a",
                                "filename": "Music\\Album\\04 - Rejected.flac",
                                "size": 2000,
                                "state": "Completed, Rejected",
                                "bytesTransferred": 0,
                                "percentComplete": 0.0
                              }
                            ]
                          }
                        ]
                      }
                    ]
                    """.trimIndent()
                )
        )

        val repo = createRepository()
        val result = repo.getActiveDownloads()

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(4, items.size)

        val done = items[0]
        assertEquals("01 - Done.flac", done.displayName)
        assertTrue(done.isCompleted)
        assertFalse(done.isFailed)
        assertFalse(done.isInProgress)

        val active = items[1]
        assertEquals(50f, active.percentComplete, 0.01f)
        assertTrue(active.isInProgress)
        assertFalse(active.isCompleted)
        assertFalse(active.isFailed)

        val errored = items[2]
        assertTrue(errored.isFailed)
        assertFalse(errored.isCompleted)
        assertFalse(errored.isInProgress)

        val rejected = items[3]
        assertTrue(rejected.isFailed)
        assertFalse(rejected.isCompleted)
    }

    @Test
    fun `demo mode simulates search filtering and transfer progression without live slskd`() = runTest {
        val repo = createRepository(config = SlskdConfig(), isDemoMode = true)

        val flacResults = repo.searchAlbums("Daft Punk - Discovery", SlskdQualityFilter.FLAC_ONLY).getOrThrow()
        assertEquals(2, flacResults.size)
        assertTrue(flacResults.all { it.isFlac })

        val mp3PlusResults = repo.searchAlbums("Daft Punk - Discovery", SlskdQualityFilter.MP3_320_PLUS).getOrThrow()
        assertEquals(3, mp3PlusResults.size)

        val enqueueResult = repo.enqueueAlbumDownload(flacResults.first())
        assertTrue(enqueueResult.isSuccess)

        val firstPoll = repo.getActiveDownloads().getOrThrow()
        assertTrue(firstPoll.isNotEmpty())
        assertTrue(firstPoll.all { it.isInProgress })

        // Poll a few times until transfers reach 100% completion
        repeat(3) { repo.getActiveDownloads().getOrThrow() }
        val finalPoll = repo.getActiveDownloads().getOrThrow()
        assertTrue(finalPoll.all { it.isCompleted && it.percentComplete == 100f })
    }
}
