package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.db.AlbumDao
import com.pvmarcon.amp.data.local.db.AlbumEntity
import com.pvmarcon.amp.data.local.db.ArtistDao
import com.pvmarcon.amp.data.local.db.ArtistEntity
import com.pvmarcon.amp.data.local.db.GenreDao
import com.pvmarcon.amp.data.local.db.GenreEntity
import com.pvmarcon.amp.data.local.db.PlaylistDao
import com.pvmarcon.amp.data.local.db.PlaylistEntity
import com.pvmarcon.amp.data.local.db.SongDao
import com.pvmarcon.amp.data.local.db.SongEntity
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.domain.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class LibraryRepositoryShareTest {

    private lateinit var server: MockWebServer
    private lateinit var subsonicApi: SubsonicApi

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        subsonicApi = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SubsonicApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createRepository(isDemoMode: Boolean = false): LibraryRepositoryImpl {
        val config = ServerConfig(
            baseUrl = server.url("/").toString().trimEnd('/'),
            username = "tester",
            passwordOrApiKey = "secret",
            authMode = AuthMode.SUBSONIC_TOKEN,
            isDemoMode = isDemoMode
        )
        return LibraryRepositoryImpl(
            serverConfigFlow = flowOf(config),
            subsonicApi = subsonicApi,
            songDao = NoOpSongDao(),
            albumDao = NoOpAlbumDao(),
            artistDao = NoOpArtistDao(),
            playlistDao = NoOpPlaylistDao(),
            genreDao = NoOpGenreDao(),
            ioDispatcher = Dispatchers.IO
        )
    }

    @Test
    fun `createSongShareUrl returns url when server responds ok`() = runTest {
        val expectedUrl = "https://music.example.com/share/abc123"
        server.enqueue(
            okJson(
                """
                {
                  "status": "ok",
                  "version": "1.16.1",
                  "shares": {
                    "share": [
                      {
                        "id": "share-1",
                        "url": " $expectedUrl ",
                        "description": "Shared from amp"
                      }
                    ]
                  }
                }
                """.trimIndent()
            )
        )

        val repo = createRepository(isDemoMode = false)
        val result = repo.createSongShareUrl(songId = "song-42", description = "Shared from amp")

        assertTrue("Expected Result.success", result.isSuccess)
        assertEquals(expectedUrl, result.getOrNull())
        assertEquals(1, server.requestCount)

        val recorded = server.takeRequest()
        assertEquals("/rest/createShare", recorded.requestUrl?.encodedPath)
        assertEquals("song-42", recorded.requestUrl?.queryParameter("id"))
        assertEquals("Shared from amp", recorded.requestUrl?.queryParameter("description"))
    }

    @Test
    fun `createSongShareUrl returns friendly PT-BR error when sharing is disabled with code 50`() = runTest {
        server.enqueue(
            okJson(
                """
                {
                  "status": "failed",
                  "version": "1.16.1",
                  "error": {
                    "code": 50,
                    "message": "User is not authorized for sharing"
                  }
                }
                """.trimIndent()
            )
        )

        val repo = createRepository(isDemoMode = false)
        val result = repo.createSongShareUrl(songId = "song-42", description = null)

        assertTrue("Expected Result.failure", result.isFailure)
        assertEquals(
            "O compartilhamento por link está desativado no seu servidor Navidrome.",
            result.exceptionOrNull()?.message
        )
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `createSongShareUrl fails in Demo Mode without making HTTP calls`() = runTest {
        val repo = createRepository(isDemoMode = true)
        val result = repo.createSongShareUrl(songId = "demo-song-1", description = "Demo")

        assertTrue("Expected Result.failure in Demo Mode", result.isFailure)
        assertEquals(
            "Links compartilháveis requerem um servidor Navidrome conectado.",
            result.exceptionOrNull()?.message
        )
        assertEquals(0, server.requestCount)
    }

    private fun okJson(subsonicResponseBody: String): MockResponse {
        return MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/json")
            .setBody("""{"subsonic-response":$subsonicResponseBody}""")
    }

    private class NoOpSongDao : SongDao {
        override fun observeAll(): Flow<List<SongEntity>> = flowOf(emptyList())
        override fun observeByAlbumId(albumId: String): Flow<List<SongEntity>> = flowOf(emptyList())
        override fun observeStarred(): Flow<List<SongEntity>> = flowOf(emptyList())
        override fun observeDownloaded(): Flow<List<SongEntity>> = flowOf(emptyList())
        override fun observeDownloadStatus(songId: String): Flow<String?> = flowOf(null)
        override fun observeById(songId: String): Flow<SongEntity?> = flowOf(null)
        override suspend fun getById(songId: String): SongEntity? = null
        override suspend fun getByIds(songIds: List<String>): List<SongEntity> = emptyList()
        override suspend fun getByAlbumId(albumId: String): List<SongEntity> = emptyList()
        override suspend fun search(query: String, limit: Int): List<SongEntity> = emptyList()
        override suspend fun upsertAll(songs: List<SongEntity>) = Unit
        override suspend fun updateStarred(songId: String, isStarred: Boolean) = Unit
        override suspend fun updateDownloadState(
            songId: String,
            status: String,
            localPath: String?,
            downloadedAt: Long?
        ) = Unit
        override suspend fun clearAllDownloads() = Unit
        override suspend fun deleteAll() = Unit
    }

    private class NoOpAlbumDao : AlbumDao {
        override fun observeAll(): Flow<List<AlbumEntity>> = flowOf(emptyList())
        override fun observeByArtistId(artistId: String): Flow<List<AlbumEntity>> = flowOf(emptyList())
        override suspend fun getById(albumId: String): AlbumEntity? = null
        override suspend fun getByArtistId(artistId: String): List<AlbumEntity> = emptyList()
        override suspend fun search(query: String, limit: Int): List<AlbumEntity> = emptyList()
        override suspend fun upsertAll(albums: List<AlbumEntity>) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class NoOpArtistDao : ArtistDao {
        override fun observeAll(): Flow<List<ArtistEntity>> = flowOf(emptyList())
        override suspend fun getById(artistId: String): ArtistEntity? = null
        override suspend fun search(query: String, limit: Int): List<ArtistEntity> = emptyList()
        override suspend fun upsertAll(artists: List<ArtistEntity>) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class NoOpPlaylistDao : PlaylistDao {
        override fun observeAll(): Flow<List<PlaylistEntity>> = flowOf(emptyList())
        override suspend fun getById(playlistId: String): PlaylistEntity? = null
        override suspend fun upsertAll(playlists: List<PlaylistEntity>) = Unit
        override suspend fun deleteById(playlistId: String) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class NoOpGenreDao : GenreDao {
        override fun observeAll(): Flow<List<GenreEntity>> = flowOf(emptyList())
        override suspend fun upsertAll(genres: List<GenreEntity>) = Unit
        override suspend fun deleteAll() = Unit
    }
}
