package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.demo.DemoCatalog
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
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.StreamQualitySettings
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.nio.file.Files

class OfflinePolicyAndStorageTest {

    private lateinit var tempRoot: File
    private lateinit var offlineDir: File
    private lateinit var streamCacheDir: File
    private lateinit var songDao: InMemorySongDao
    private lateinit var dummyApi: SubsonicApi

    @Before
    fun setUp() {
        tempRoot = Files.createTempDirectory("amp-offline-test").toFile()
        offlineDir = File(tempRoot, "offline").apply { mkdirs() }
        streamCacheDir = File(tempRoot, "media_cache").apply { mkdirs() }
        songDao = InMemorySongDao()

        val json = Json { ignoreUnknownKeys = true }
        dummyApi = Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SubsonicApi::class.java)
    }

    @After
    fun tearDown() {
        tempRoot.deleteRecursively()
    }

    private fun createDemoLibraryRepository(): LibraryRepositoryImpl {
        val demoConfig = ServerConfig(
            baseUrl = "https://demo.amp.local",
            username = "demo",
            passwordOrApiKey = "",
            isDemoMode = true
        )
        return LibraryRepositoryImpl(
            serverConfigFlow = flowOf(demoConfig),
            subsonicApi = dummyApi,
            songDao = songDao,
            albumDao = InMemoryAlbumDao(),
            artistDao = InMemoryArtistDao(),
            playlistDao = InMemoryPlaylistDao(),
            genreDao = InMemoryGenreDao(),
            ioDispatcher = Dispatchers.IO
        )
    }

    @Test
    fun `demo mode download remove clear and stream cache cleanup work`() = runTest {
        val demoConfig = ServerConfig(
            baseUrl = "https://demo.amp.local",
            username = "demo",
            passwordOrApiKey = "",
            isDemoMode = true
        )
        val libraryRepo = createDemoLibraryRepository()
        val offlineRepo = OfflineRepositoryImpl(
            serverConfigFlow = flowOf(demoConfig),
            streamQualityFlow = flowOf(StreamQualitySettings()),
            songDao = songDao,
            libraryRepository = libraryRepo,
            offlineDir = offlineDir,
            streamCacheDir = streamCacheDir,
            enqueueWork = { _, _ -> },
            ioDispatcher = Dispatchers.IO
        )

        val firstSong = DemoCatalog.songs.first()
        val secondSong = DemoCatalog.songs[1]

        assertEquals(DownloadStatus.NOT_DOWNLOADED, offlineRepo.observeDownloadStatus(firstSong.id).first())
        assertTrue(offlineRepo.observeDownloadedSongs().first().isEmpty())

        assertTrue(offlineRepo.requestDownload(listOf(firstSong.id, secondSong.id)).isSuccess)
        assertEquals(DownloadStatus.DOWNLOADED, offlineRepo.observeDownloadStatus(firstSong.id).first())
        assertEquals(2, offlineRepo.observeDownloadedSongs().first().size)

        val cacheFile = File(streamCacheDir, "chunk.exo").apply { writeBytes(ByteArray(2048)) }
        val statsBefore = offlineRepo.observeStorageStats().first()
        assertEquals(2, statsBefore.downloadedCount)
        assertTrue(statsBefore.downloadedBytes > 0L)
        assertEquals(2048L, statsBefore.streamCacheBytes)

        assertTrue(offlineRepo.removeDownload(listOf(firstSong.id)).isSuccess)
        assertEquals(DownloadStatus.NOT_DOWNLOADED, offlineRepo.observeDownloadStatus(firstSong.id).first())
        assertEquals(1, offlineRepo.observeDownloadedSongs().first().size)

        assertTrue(offlineRepo.clearStreamCache().isSuccess)
        assertFalse(cacheFile.exists())
        assertEquals(0L, offlineRepo.observeStorageStats().first().streamCacheBytes)

        assertTrue(offlineRepo.clearAllDownloads().isSuccess)
        assertTrue(offlineRepo.observeDownloadedSongs().first().isEmpty())
        assertEquals(0, offlineRepo.observeStorageStats().first().downloadedCount)
    }

    @Test
    fun `real mode requestDownload marks songs queued and respects downloadWifiOnly policy`() = runTest {
        val realConfig = ServerConfig(
            baseUrl = "https://music.example.com",
            username = "user",
            passwordOrApiKey = "pass",
            isDemoMode = false
        )
        songDao.upsertAll(
            listOf(
                SongEntity(
                    id = "s-1",
                    title = "Track 1",
                    artist = "Artist",
                    artistId = "ar-1",
                    album = "Album",
                    albumId = "al-1",
                    trackNumber = 1,
                    durationSeconds = 200,
                    year = 2024,
                    genre = "Rock",
                    coverArtId = null
                )
            )
        )

        var enqueuedIds: List<String> = emptyList()
        var enqueuedWifiOnly: Boolean? = null

        val offlineRepo = OfflineRepositoryImpl(
            serverConfigFlow = flowOf(realConfig),
            streamQualityFlow = flowOf(StreamQualitySettings(downloadWifiOnly = true)),
            songDao = songDao,
            libraryRepository = createDemoLibraryRepository(),
            offlineDir = offlineDir,
            streamCacheDir = streamCacheDir,
            enqueueWork = { ids, wifiOnly ->
                enqueuedIds = ids
                enqueuedWifiOnly = wifiOnly
            },
            ioDispatcher = Dispatchers.IO
        )

        val result = offlineRepo.requestDownload(listOf("s-1"))
        assertTrue(result.isSuccess)
        assertEquals(listOf("s-1"), enqueuedIds)
        assertEquals(true, enqueuedWifiOnly)
        assertEquals(DownloadStatus.QUEUED, offlineRepo.observeDownloadStatus("s-1").first())
    }

    @Test
    fun `demo mode playlist CRUD and favorites and similar songs work`() = runTest {
        val repo = createDemoLibraryRepository()
        val initialCount = repo.observePlaylists().first().size
        val songA = DemoCatalog.songs[0]
        val songB = DemoCatalog.songs[1]

        // Create playlist
        val created = repo.createPlaylist("Noite Lo-Fi", listOf(songA.id)).getOrThrow()
        assertEquals("Noite Lo-Fi", created.name)
        assertEquals(1, created.songCount)
        assertEquals(initialCount + 1, repo.observePlaylists().first().size)

        // Rename playlist
        assertTrue(repo.renamePlaylist(created.id, "Sessão Noturna").isSuccess)
        assertEquals("Sessão Noturna", repo.getPlaylistDetail(created.id).getOrThrow().name)

        // Add song
        assertTrue(repo.addSongsToPlaylist(created.id, listOf(songB.id)).isSuccess)
        val afterAdd = repo.getPlaylistDetail(created.id).getOrThrow()
        assertEquals(2, afterAdd.songs.size)
        assertEquals(songB.id, afterAdd.songs[1].id)

        // Remove song by index
        assertTrue(repo.removeSongFromPlaylist(created.id, 0).isSuccess)
        val afterRemove = repo.getPlaylistDetail(created.id).getOrThrow()
        assertEquals(1, afterRemove.songs.size)
        assertEquals(songB.id, afterRemove.songs.first().id)

        // Delete playlist
        assertTrue(repo.deletePlaylist(created.id).isSuccess)
        assertEquals(initialCount, repo.observePlaylists().first().size)

        // Favorites observe & toggle
        val initialFavorites = repo.observeFavorites().first()
        assertTrue(initialFavorites.isNotEmpty())
        val unstarredSong = DemoCatalog.songs.first { !it.isStarred }
        assertTrue(repo.toggleStar(unstarredSong.id, currentlyStarred = false).isSuccess)
        assertTrue(repo.observeFavorites().first().any { it.id == unstarredSong.id })

        // Similar songs excludes seed and prioritizes same genre
        val similar = repo.getSimilarSongs(songA.id, count = 5).getOrThrow()
        assertEquals(5, similar.size)
        assertTrue(similar.none { it.id == songA.id })
        assertEquals(songA.genre, similar.first().genre)
    }

    private class InMemorySongDao : SongDao {
        val items = MutableStateFlow<List<SongEntity>>(emptyList())

        override fun observeAll(): Flow<List<SongEntity>> = items
        override fun observeByAlbumId(albumId: String): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.albumId == albumId } }
        override fun observeStarred(): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.isStarred } }
        override fun observeDownloaded(): Flow<List<SongEntity>> =
            items.map { list -> list.filter { it.downloadStatus == DownloadStatus.DOWNLOADED.name } }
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
        override suspend fun search(query: String, limit: Int): List<SongEntity> = emptyList()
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
                it.copy(downloadStatus = DownloadStatus.NOT_DOWNLOADED.name, localPath = null, downloadedAt = null)
            }
        }
        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class InMemoryAlbumDao : AlbumDao {
        private val items = MutableStateFlow<List<AlbumEntity>>(emptyList())
        override fun observeAll(): Flow<List<AlbumEntity>> = items
        override fun observeByArtistId(artistId: String): Flow<List<AlbumEntity>> = flowOf(emptyList())
        override suspend fun getById(albumId: String): AlbumEntity? = null
        override suspend fun getByArtistId(artistId: String): List<AlbumEntity> = emptyList()
        override suspend fun search(query: String, limit: Int): List<AlbumEntity> = emptyList()
        override suspend fun upsertAll(albums: List<AlbumEntity>) {}
        override suspend fun deleteAll() {}
    }

    private class InMemoryArtistDao : ArtistDao {
        private val items = MutableStateFlow<List<ArtistEntity>>(emptyList())
        override fun observeAll(): Flow<List<ArtistEntity>> = items
        override suspend fun getById(artistId: String): ArtistEntity? = null
        override suspend fun search(query: String, limit: Int): List<ArtistEntity> = emptyList()
        override suspend fun upsertAll(artists: List<ArtistEntity>) {}
        override suspend fun deleteAll() {}
    }

    private class InMemoryPlaylistDao : PlaylistDao {
        private val items = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        override fun observeAll(): Flow<List<PlaylistEntity>> = items
        override suspend fun getById(playlistId: String): PlaylistEntity? = null
        override suspend fun upsertAll(playlists: List<PlaylistEntity>) {}
        override suspend fun deleteById(playlistId: String) {}
        override suspend fun deleteAll() {}
    }

    private class InMemoryGenreDao : GenreDao {
        private val items = MutableStateFlow<List<GenreEntity>>(emptyList())
        override fun observeAll(): Flow<List<GenreEntity>> = items
        override suspend fun upsertAll(genres: List<GenreEntity>) {}
        override suspend fun deleteAll() {}
    }
}
