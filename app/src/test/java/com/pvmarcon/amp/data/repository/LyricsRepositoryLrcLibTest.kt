package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.db.LyricsDao
import com.pvmarcon.amp.data.local.db.LyricsEntity
import com.pvmarcon.amp.data.remote.lyrics.LrcLibApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class LyricsRepositoryLrcLibTest {

    private lateinit var navidromeServer: MockWebServer
    private lateinit var lrcLibServer: MockWebServer
    private lateinit var subsonicApi: SubsonicApi
    private lateinit var lrcLibApi: LrcLibApi
    private lateinit var lyricsDao: FakeLyricsDao

    private var currentTimeMs: Long = 1_700_000_000_000L

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        navidromeServer = MockWebServer().apply { start() }
        lrcLibServer = MockWebServer().apply { start() }

        val client = OkHttpClient.Builder().build()
        val converter = json.asConverterFactory("application/json".toMediaType())

        subsonicApi = Retrofit.Builder()
            .baseUrl(navidromeServer.url("/"))
            .client(client)
            .addConverterFactory(converter)
            .build()
            .create(SubsonicApi::class.java)

        lrcLibApi = Retrofit.Builder()
            .baseUrl(lrcLibServer.url("/"))
            .client(client)
            .addConverterFactory(converter)
            .build()
            .create(LrcLibApi::class.java)

        lyricsDao = FakeLyricsDao()
    }

    @After
    fun tearDown() {
        navidromeServer.shutdown()
        lrcLibServer.shutdown()
    }

    private fun createRepository(offlineOnly: Boolean = false): LyricsRepositoryImpl {
        val config = ServerConfig(
            baseUrl = navidromeServer.url("/").toString().trimEnd('/'),
            username = "tester",
            passwordOrApiKey = "secret",
            authMode = AuthMode.SUBSONIC_TOKEN,
            isDemoMode = false
        )
        return LyricsRepositoryImpl(
            configProvider = { config },
            offlineOnlyProvider = { offlineOnly },
            activeBaseUrlProvider = { it.baseUrl },
            subsonicApi = subsonicApi,
            lrcLibApi = lrcLibApi,
            lyricsDao = lyricsDao,
            json = json,
            clockMs = { currentTimeMs }
        )
    }

    private fun sampleSong(
        id: String = "song-1",
        title: String = "Instant Crush",
        artist: String = "Daft Punk",
        album: String = "Random Access Memories",
        durationSeconds: Int = 337
    ): Song = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = "ar-1",
        album = album,
        albumId = "al-1",
        trackNumber = 5,
        durationSeconds = durationSeconds,
        year = 2013,
        genre = "Electronic",
        coverArtId = "cov-1"
    )

    @Test
    fun `cache hit returns cached lyrics with zero HTTP requests`() = runTest {
        val song = sampleSong()
        lyricsDao.upsert(
            LyricsEntity(
                songId = song.id,
                isSynced = true,
                rawLinesJson = """[{"timeMs":12000,"text":"I didn't want to be the one to forget"}]""",
                source = LyricsRepositoryImpl.LRCLIB_SOURCE,
                cachedAt = currentTimeMs - 1_000L
            )
        )

        val repository = createRepository()
        val result = repository.getLyrics(song)

        assertTrue(result.isSuccess)
        val lyrics = result.getOrNull()
        assertNotNull(lyrics)
        assertEquals(LyricsRepositoryImpl.LRCLIB_SOURCE, lyrics?.source)
        assertTrue(lyrics?.isSynced == true)
        assertEquals(1, lyrics?.lines?.size)
        assertEquals(12_000L, lyrics?.lines?.first()?.timeMs)
        assertEquals(0, navidromeServer.requestCount)
        assertEquals(0, lrcLibServer.requestCount)
    }

    @Test
    fun `navidrome empty falls back to lrclib get parses synced lyrics and caches`() = runTest {
        val song = sampleSong()

        navidromeServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"subsonic-response":{"status":"ok","version":"1.16.1","lyricsList":{"structuredLyrics":[]}}}""")
        )
        lrcLibServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "id": 42,
                      "trackName": "Instant Crush",
                      "artistName": "Daft Punk",
                      "albumName": "Random Access Memories",
                      "duration": 337.0,
                      "instrumental": false,
                      "syncedLyrics": "[00:12.50] I didn't want to be the one to forget\n[00:18.00] I thought of everything I'd never regret"
                    }
                    """.trimIndent()
                )
        )

        val repository = createRepository()
        val firstResult = repository.getLyrics(song)

        assertTrue(firstResult.isSuccess)
        val lyrics = firstResult.getOrNull()
        assertNotNull(lyrics)
        assertEquals(LyricsRepositoryImpl.LRCLIB_SOURCE, lyrics?.source)
        assertTrue(lyrics?.isSynced == true)
        assertEquals(2, lyrics?.lines?.size)
        assertEquals(12_500L, lyrics?.lines?.get(0)?.timeMs)
        assertEquals("I didn't want to be the one to forget", lyrics?.lines?.get(0)?.text)
        assertEquals(18_000L, lyrics?.lines?.get(1)?.timeMs)
        assertEquals(1, navidromeServer.requestCount)
        assertEquals(1, lrcLibServer.requestCount)

        val lrcRequest = lrcLibServer.takeRequest()
        assertEquals("Amp/0.3 (https://github.com/pvmarcon/amp)", lrcRequest.getHeader("User-Agent"))
        assertTrue(lrcRequest.path?.startsWith("/api/get") == true)

        val cachedEntity = lyricsDao.getBySongId(song.id)
        assertNotNull(cachedEntity)
        assertEquals(LyricsRepositoryImpl.LRCLIB_SOURCE, cachedEntity?.source)

        // Second call must be served purely from Room cache with 0 extra HTTP requests.
        val secondResult = repository.getLyrics(song)
        assertTrue(secondResult.isSuccess)
        assertEquals(lyrics, secondResult.getOrNull())
        assertEquals(1, navidromeServer.requestCount)
        assertEquals(1, lrcLibServer.requestCount)
    }

    @Test
    fun `lrclib get 404 falls back to search picks best synced match within duration tolerance and caches`() = runTest {
        val song = sampleSong(durationSeconds = 200)

        navidromeServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"subsonic-response":{"status":"ok","version":"1.16.1","lyricsList":{"structuredLyrics":[]}}}""")
        )

        lrcLibServer.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when (path) {
                    "/api/get" -> MockResponse().setResponseCode(404)
                    "/api/search" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            [
                              {
                                "id": 1,
                                "trackName": "Instant Crush",
                                "artistName": "Daft Punk",
                                "duration": 200.0,
                                "plainLyrics": "Plain lyrics only"
                              },
                              {
                                "id": 2,
                                "trackName": "Instant Crush (Extended)",
                                "artistName": "Daft Punk",
                                "duration": 260.0,
                                "syncedLyrics": "[00:05.00] Wrong extended version"
                              },
                              {
                                "id": 3,
                                "trackName": "Instant Crush",
                                "artistName": "Daft Punk",
                                "duration": 203.0,
                                "syncedLyrics": "[00:10.00] Best duration match"
                              }
                            ]
                            """.trimIndent()
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repository = createRepository()
        val result = repository.getLyrics(song)

        assertTrue(result.isSuccess)
        val lyrics = result.getOrNull()
        assertNotNull(lyrics)
        assertEquals(LyricsRepositoryImpl.LRCLIB_SOURCE, lyrics?.source)
        assertTrue(lyrics?.isSynced == true)
        assertEquals(1, lyrics?.lines?.size)
        assertEquals("Best duration match", lyrics?.lines?.first()?.text)
        assertEquals(10_000L, lyrics?.lines?.first()?.timeMs)
        assertEquals(1, navidromeServer.requestCount)
        assertEquals(2, lrcLibServer.requestCount)
        assertNotNull(lyricsDao.getBySongId(song.id))
    }

    @Test
    fun `navidrome and lrclib 404 write negative cache and skip network within 7 days`() = runTest {
        val song = sampleSong(id = "song-not-found")

        navidromeServer.enqueue(MockResponse().setResponseCode(404))
        lrcLibServer.enqueue(MockResponse().setResponseCode(404))
        lrcLibServer.enqueue(MockResponse().setResponseCode(404))

        val repository = createRepository()
        val firstResult = repository.getLyrics(song)

        assertTrue(firstResult.isSuccess)
        assertNull(firstResult.getOrNull())
        assertEquals(1, navidromeServer.requestCount)
        assertEquals(2, lrcLibServer.requestCount)

        val negativeEntity = lyricsDao.getBySongId(song.id)
        assertNotNull(negativeEntity)
        assertEquals(LyricsRepositoryImpl.NEGATIVE_CACHE_SOURCE, negativeEntity?.source)
        assertEquals("[]", negativeEntity?.rawLinesJson)
        assertEquals(currentTimeMs, negativeEntity?.cachedAt)

        // Advance clock by 6 days (still within 7-day TTL) -> 0 extra HTTP requests.
        currentTimeMs += 6L * 24 * 60 * 60 * 1000
        val secondResult = repository.getLyrics(song)

        assertTrue(secondResult.isSuccess)
        assertNull(secondResult.getOrNull())
        assertEquals(1, navidromeServer.requestCount)
        assertEquals(2, lrcLibServer.requestCount)
    }

    private class FakeLyricsDao : LyricsDao {
        private val store = LinkedHashMap<String, LyricsEntity>()

        override suspend fun getBySongId(songId: String): LyricsEntity? = store[songId]

        override suspend fun upsert(lyrics: LyricsEntity) {
            store[lyrics.songId] = lyrics
        }

        override suspend fun deleteAll() {
            store.clear()
        }
    }
}
