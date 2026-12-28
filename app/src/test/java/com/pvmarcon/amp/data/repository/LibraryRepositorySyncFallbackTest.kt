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
import com.pvmarcon.amp.domain.model.LibraryDiagnosticSeverity
import com.pvmarcon.amp.domain.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class LibraryRepositorySyncFallbackTest {

    private lateinit var server: MockWebServer
    private lateinit var subsonicApi: SubsonicApi
    private lateinit var songDao: FakeSongDao
    private lateinit var albumDao: FakeAlbumDao
    private lateinit var artistDao: FakeArtistDao
    private lateinit var playlistDao: FakePlaylistDao
    private lateinit var genreDao: FakeGenreDao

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

        songDao = FakeSongDao()
        albumDao = FakeAlbumDao()
        artistDao = FakeArtistDao()
        playlistDao = FakePlaylistDao()
        genreDao = FakeGenreDao()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createRepository(): LibraryRepositoryImpl {
        val config = ServerConfig(
            baseUrl = server.url("/").toString().trimEnd('/'),
            username = "tester",
            passwordOrApiKey = "secret",
            authMode = AuthMode.SUBSONIC_TOKEN,
            isDemoMode = false
        )
        return LibraryRepositoryImpl(
            serverConfigFlow = flowOf(config),
            subsonicApi = subsonicApi,
            songDao = songDao,
            albumDao = albumDao,
            artistDao = artistDao,
            playlistDao = playlistDao,
            genreDao = genreDao,
            ioDispatcher = Dispatchers.IO
        )
    }

    @Test
    fun `healthy server loads albums and artists with null diagnostic`() = runTest {
        server.dispatcher = subsonicDispatcher { path, _ ->
            when (path) {
                "/rest/ping" -> okJson("""{"status":"ok","version":"1.16.1","type":"navidrome","openSubsonic":true}""")
                "/rest/getMusicFolders" -> okJson(
                    """{"status":"ok","musicFolders":{"musicFolder":[{"id":1,"name":"Music"}]}}"""
                )
                "/rest/getAlbumList2" -> okJson(
                    """
                    {
                      "status": "ok",
                      "albumList2": {
                        "album": [
                          {
                            "id": "al-1",
                            "name": "Discovery",
                            "artist": "Daft Punk",
                            "artistId": "ar-1",
                            "coverArt": "cov-1",
                            "songCount": 14,
                            "duration": 3660,
                            "year": 2001
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
                "/rest/getArtists" -> okJson(
                    """
                    {
                      "status": "ok",
                      "artists": {
                        "index": [
                          {
                            "name": "D",
                            "artist": [
                              {"id": "ar-1", "name": "Daft Punk", "albumCount": 1, "coverArt": "ar-cov-1"}
                            ]
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
                "/rest/getPlaylists" -> okJson("""{"status":"ok","playlists":{"playlist":[]}}""")
                "/rest/getGenres" -> okJson("""{"status":"ok","genres":{"genre":[{"value":"Electronic","songCount":14,"albumCount":1}]}}""")
                else -> okJson("""{"status":"ok"}""")
            }
        }

        val repo = createRepository()
        val result = repo.syncLibrary()

        assertTrue("Expected syncLibrary to succeed", result.isSuccess)
        assertEquals(1, albumDao.items.value.size)
        assertEquals("Discovery", albumDao.items.value.first().title)
        assertEquals(1, artistDao.items.value.size)
        assertEquals("Daft Punk", artistDao.items.value.first().name)
        assertNull(repo.observeSyncDiagnostic().first())
    }

    @Test
    fun `navidrome 0_6x quirk derives artists from albums and emits warning diagnostic`() = runTest {
        server.dispatcher = subsonicDispatcher { path, _ ->
            when (path) {
                "/rest/ping" -> okJson("""{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.63.2","openSubsonic":true}""")
                "/rest/getMusicFolders" -> okJson("""{"status":"ok","musicFolders":{}}""")
                "/rest/getArtists",
                "/rest/getIndexes",
                "/rest/getArtist",
                "/rest/getPlaylists",
                "/rest/getGenres" -> okJson(
                    """{"status":"failed","error":{"code":70,"message":"Library not found or empty"}}"""
                )
                "/rest/search3" -> okJson(
                    """{"status":"failed","error":{"code":70,"message":"Library not found or empty"}}"""
                )
                "/rest/getAlbumList2" -> okJson(
                    """
                    {
                      "status": "ok",
                      "albumList2": {
                        "album": [
                          {
                            "id": "al-1",
                            "name": "Random Access Memories",
                            "artist": "Daft Punk",
                            "artistId": "ar-daft",
                            "coverArt": "cov-ram",
                            "songCount": 13,
                            "duration": 4464,
                            "year": 2013
                          },
                          {
                            "id": "al-2",
                            "name": "Homework",
                            "artist": "Daft Punk",
                            "artistId": "ar-daft",
                            "coverArt": "cov-hw",
                            "songCount": 16,
                            "duration": 4433,
                            "year": 1997
                          },
                          {
                            "id": "al-3",
                            "name": "In Rainbows",
                            "artist": "Radiohead",
                            "coverArt": "cov-ir",
                            "songCount": 10,
                            "duration": 2559,
                            "year": 2007
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
                else -> okJson("""{"status":"ok"}""")
            }
        }

        val repo = createRepository()
        val result = repo.syncLibrary()

        assertTrue("Expected syncLibrary to succeed in fallback mode", result.isSuccess)
        assertEquals(3, albumDao.items.value.size)

        val derivedArtists = artistDao.items.value
        assertEquals(2, derivedArtists.size)

        val daftPunk = derivedArtists.first { it.name == "Daft Punk" }
        assertEquals("ar-daft", daftPunk.id)
        assertEquals(2, daftPunk.albumCount)
        assertEquals("cov-ram", daftPunk.coverArtId)

        val radiohead = derivedArtists.first { it.name == "Radiohead" }
        assertEquals("radiohead", radiohead.id)
        assertEquals(1, radiohead.albumCount)
        assertEquals("cov-ir", radiohead.coverArtId)

        val diagnostic = repo.observeSyncDiagnostic().first()
        assertNotNull(diagnostic)
        assertEquals(LibraryDiagnosticSeverity.WARNING, diagnostic!!.severity)
        assertTrue(diagnostic.usedFallback)
        assertEquals(70, diagnostic.errorCode)

        // Verify local fallback for getArtistDetail matches albums by artist name even when artistId is null
        val radioheadDetail = repo.getArtistDetail("radiohead")
        assertTrue(radioheadDetail.isSuccess)
        assertEquals(1, radioheadDetail.getOrThrow().albums.size)
        assertEquals("In Rainbows", radioheadDetail.getOrThrow().albums.first().title)
    }

    @Test
    fun `total code 70 empty library emits error diagnostic mentioning user_library`() = runTest {
        server.dispatcher = subsonicDispatcher { path, _ ->
            when (path) {
                "/rest/ping" -> okJson("""{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.63.2","openSubsonic":true}""")
                "/rest/getMusicFolders" -> okJson("""{"status":"ok","musicFolders":{}}""")
                "/rest/getArtists",
                "/rest/getIndexes",
                "/rest/getAlbumList2",
                "/rest/search3",
                "/rest/getPlaylists",
                "/rest/getGenres" -> okJson(
                    """{"status":"failed","error":{"code":70,"message":"Library not found or empty"}}"""
                )
                else -> okJson("""{"status":"ok"}""")
            }
        }

        val repo = createRepository()
        val result = repo.syncLibrary()

        assertTrue("Expected syncLibrary to complete gracefully", result.isSuccess)
        assertTrue(albumDao.items.value.isEmpty())
        assertTrue(artistDao.items.value.isEmpty())

        val diagnostic = repo.observeSyncDiagnostic().first()
        assertNotNull(diagnostic)
        assertEquals(LibraryDiagnosticSeverity.ERROR, diagnostic!!.severity)
        assertFalse(diagnostic.usedFallback)
        assertEquals(70, diagnostic.errorCode)
        assertTrue(
            "Expected diagnostic message to mention user_library",
            diagnostic.message.contains("user_library", ignoreCase = true)
        )
        assertTrue(
            "Expected diagnostic message to mention permissões de biblioteca",
            diagnostic.message.contains("permissões de biblioteca", ignoreCase = true)
        )
    }

    private fun subsonicDispatcher(handler: (String, RecordedRequest) -> MockResponse): Dispatcher {
        return object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return handler(path, request)
            }
        }
    }

    private fun okJson(subsonicResponseBody: String): MockResponse {
        return MockResponse()
            .setResponseCode(200)
            .addHeader("Content-Type", "application/json")
            .setBody("""{"subsonic-response":$subsonicResponseBody}""")
    }

    private class FakeSongDao : SongDao {
        val items = MutableStateFlow<List<SongEntity>>(emptyList())

        override fun observeAll(): Flow<List<SongEntity>> = items
        override fun observeByAlbumId(albumId: String): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.albumId == albumId } }
        override fun observeStarred(): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.isStarred } }
        override fun observeDownloaded(): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.downloadStatus == "DOWNLOADED" } }
        override fun observeDownloadStatus(songId: String): Flow<String?> =
            items.map { list -> list.firstOrNull { it.id == songId }?.downloadStatus }
        override fun observeById(songId: String): Flow<SongEntity?> =
            items.map { list -> list.firstOrNull { it.id == songId } }
        override suspend fun getById(songId: String): SongEntity? =
            items.value.firstOrNull { it.id == songId }
        override suspend fun getByIds(songIds: List<String>): List<SongEntity> =
            items.value.filter { it.id in songIds }
        override suspend fun getByAlbumId(albumId: String): List<SongEntity> =
            items.value.filter { it.albumId == albumId }
        override suspend fun search(query: String, limit: Int): List<SongEntity> =
            items.value.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true) ||
                    it.album.contains(query, ignoreCase = true)
            }.take(limit)
        override suspend fun upsertAll(songs: List<SongEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            songs.forEach { map[it.id] = it }
            items.value = map.values.toList()
        }
        override suspend fun updateStarred(songId: String, isStarred: Boolean) {
            items.value = items.value.map { if (it.id == songId) it.copy(isStarred = isStarred) else it }
        }
        override suspend fun updateDownloadState(
            songId: String,
            status: String,
            localPath: String?,
            downloadedAt: Long?
        ) {
            items.value = items.value.map {
                if (it.id == songId) it.copy(downloadStatus = status, localPath = localPath, downloadedAt = downloadedAt)
                else it
            }
        }
        override suspend fun clearAllDownloads() {
            items.value = items.value.map {
                it.copy(downloadStatus = "NOT_DOWNLOADED", localPath = null, downloadedAt = null)
            }
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeAlbumDao : AlbumDao {
        val items = MutableStateFlow<List<AlbumEntity>>(emptyList())

        override fun observeAll(): Flow<List<AlbumEntity>> = items
        override fun observeByArtistId(artistId: String): Flow<List<AlbumEntity>> =
            items.map { list -> list.filter { it.artistId == artistId } }
        override suspend fun getById(albumId: String): AlbumEntity? =
            items.value.firstOrNull { it.id == albumId }
        override suspend fun getByArtistId(artistId: String): List<AlbumEntity> =
            items.value.filter { it.artistId == artistId }
        override suspend fun search(query: String, limit: Int): List<AlbumEntity> =
            items.value.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true)
            }.take(limit)
        override suspend fun upsertAll(albums: List<AlbumEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            albums.forEach { map[it.id] = it }
            items.value = map.values.toList()
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeArtistDao : ArtistDao {
        val items = MutableStateFlow<List<ArtistEntity>>(emptyList())

        override fun observeAll(): Flow<List<ArtistEntity>> = items
        override suspend fun getById(artistId: String): ArtistEntity? =
            items.value.firstOrNull { it.id == artistId }
        override suspend fun search(query: String, limit: Int): List<ArtistEntity> =
            items.value.filter { it.name.contains(query, ignoreCase = true) }.take(limit)
        override suspend fun upsertAll(artists: List<ArtistEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            artists.forEach { map[it.id] = it }
            items.value = map.values.toList()
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakePlaylistDao : PlaylistDao {
        val items = MutableStateFlow<List<PlaylistEntity>>(emptyList())

        override fun observeAll(): Flow<List<PlaylistEntity>> = items
        override suspend fun getById(playlistId: String): PlaylistEntity? =
            items.value.firstOrNull { it.id == playlistId }
        override suspend fun upsertAll(playlists: List<PlaylistEntity>) {
            val map = items.value.associateBy { it.id }.toMutableMap()
            playlists.forEach { map[it.id] = it }
            items.value = map.values.toList()
        }
        override suspend fun deleteById(playlistId: String) {
            items.value = items.value.filterNot { it.id == playlistId }
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakeGenreDao : GenreDao {
        val items = MutableStateFlow<List<GenreEntity>>(emptyList())

        override fun observeAll(): Flow<List<GenreEntity>> = items
        override suspend fun upsertAll(genres: List<GenreEntity>) {
            val map = items.value.associateBy { it.name }.toMutableMap()
            genres.forEach { map[it.name] = it }
            items.value = map.values.toList()
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }
}
