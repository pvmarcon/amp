package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.demo.DemoCatalog
import com.pvmarcon.amp.data.local.db.AlbumDao
import com.pvmarcon.amp.data.local.db.ArtistDao
import com.pvmarcon.amp.data.local.db.GenreDao
import com.pvmarcon.amp.data.local.db.PlaylistDao
import com.pvmarcon.amp.data.local.db.SongDao
import com.pvmarcon.amp.data.local.db.toDomain
import com.pvmarcon.amp.data.local.db.toEntity
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.AlbumDto
import com.pvmarcon.amp.data.remote.subsonic.SearchResult3Dto
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApiException
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.data.remote.subsonic.SubsonicResponseDto
import com.pvmarcon.amp.data.remote.subsonic.toDomain
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.LibraryDiagnosticSeverity
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LibraryRepositoryImpl internal constructor(
    private val serverConfigFlow: Flow<ServerConfig?>,
    private val subsonicApi: SubsonicApi,
    private val songDao: SongDao,
    private val albumDao: AlbumDao,
    private val artistDao: ArtistDao,
    private val playlistDao: PlaylistDao,
    private val genreDao: GenreDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val resolveBaseUrl: suspend (ServerConfig) -> String = { it.baseUrl }
) : LibraryRepository {

    @Inject
    constructor(
        userPreferencesStore: UserPreferencesStore,
        serverRepository: ServerRepository,
        subsonicApi: SubsonicApi,
        songDao: SongDao,
        albumDao: AlbumDao,
        artistDao: ArtistDao,
        playlistDao: PlaylistDao,
        genreDao: GenreDao
    ) : this(
        serverConfigFlow = userPreferencesStore.serverConfig,
        subsonicApi = subsonicApi,
        songDao = songDao,
        albumDao = albumDao,
        artistDao = artistDao,
        playlistDao = playlistDao,
        genreDao = genreDao,
        ioDispatcher = Dispatchers.IO,
        resolveBaseUrl = { config -> serverRepository.resolveActiveBaseUrl() ?: config.baseUrl }
    )

    private val demoStarredOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val demoPlaylists = MutableStateFlow<List<Playlist>>(DemoCatalog.playlists)
    private val syncDiagnostic = MutableStateFlow<LibrarySyncDiagnostic?>(null)

    override fun observeSyncDiagnostic(): Flow<LibrarySyncDiagnostic?> = syncDiagnostic.asStateFlow()

    override fun clearSyncDiagnostic() {
        syncDiagnostic.value = null
    }

    override fun observeHomeFeed(): Flow<HomeFeed> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoStarredOverrides.map { overrides ->
                    DemoCatalog.homeFeed.copy(
                        recentlyPlayed = DemoCatalog.homeFeed.recentlyPlayed.map { it.applyDemoStars(overrides) },
                        recentlyAdded = DemoCatalog.homeFeed.recentlyAdded.map { it.applyDemoStars(overrides) },
                        mostPlayed = DemoCatalog.homeFeed.mostPlayed.map { it.applyDemoStars(overrides) },
                        randomAlbums = DemoCatalog.homeFeed.randomAlbums.map { it.applyDemoStars(overrides) }
                    )
                }
            } else {
                albumDao.observeAll().map { entities ->
                    val recentlyPlayed = entities
                        .filter { it.recentOrder < Int.MAX_VALUE }
                        .sortedBy { it.recentOrder }
                        .take(12)
                        .map { it.toDomain() }
                    val recentlyAdded = entities
                        .filter { it.addedOrder < Int.MAX_VALUE }
                        .sortedBy { it.addedOrder }
                        .take(12)
                        .map { it.toDomain() }
                    val mostPlayed = entities
                        .sortedByDescending { it.playCount }
                        .take(12)
                        .map { it.toDomain() }
                    val fallback = entities.take(12).map { it.toDomain() }

                    HomeFeed(
                        recentlyPlayed = recentlyPlayed.ifEmpty { fallback },
                        recentlyAdded = recentlyAdded.ifEmpty { fallback },
                        mostPlayed = mostPlayed.ifEmpty { fallback },
                        randomAlbums = entities.sortedBy { it.id.hashCode() }.take(12).map { it.toDomain() }
                    )
                }
            }
        }
    }

    override fun observeAlbums(): Flow<List<Album>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoStarredOverrides.map { overrides ->
                    DemoCatalog.albums.map { it.applyDemoStars(overrides) }
                }
            } else {
                albumDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observeArtists(): Flow<List<Artist>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                flowOf(DemoCatalog.artists)
            } else {
                artistDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observeSongs(): Flow<List<Song>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoStarredOverrides.map { overrides ->
                    DemoCatalog.songs.map { it.applyDemoStar(overrides) }
                }
            } else {
                songDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observeFavorites(): Flow<List<Song>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoStarredOverrides.map { overrides ->
                    DemoCatalog.songs
                        .map { it.applyDemoStar(overrides) }
                        .filter { it.isStarred }
                }
            } else {
                songDao.observeStarred().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observePlaylists(): Flow<List<Playlist>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                combine(demoPlaylists, demoStarredOverrides) { playlists, overrides ->
                    playlists.map { playlist ->
                        playlist.copy(songs = playlist.songs.map { it.applyDemoStar(overrides) })
                    }
                }
            } else {
                playlistDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observeGenres(): Flow<List<Genre>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                flowOf(DemoCatalog.genres)
            } else {
                genreDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override suspend fun syncLibrary(): Result<Unit> = withContext(ioDispatcher) {
        val rawConfig = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

        if (rawConfig.isDemoMode) {
            syncDiagnostic.value = null
            return@withContext Result.success(Unit)
        }

        val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

        runCatchingNonCancellation {
            coroutineScope {
                // Step 0: Non-blocking server probe (never aborts sync on empty musicFolders)
                val pingDeferred = async { runCatchingNonCancellation { fetchPing(config) } }
                val musicFoldersDeferred = async { runCatchingNonCancellation { fetchMusicFolders(config) } }

                // Step 1: Albums (with pagination for alphabeticalByName)
                val recentDeferred = async { runCatchingNonCancellation { fetchAlbumList(config, "recent", 20) } }
                val newestDeferred = async { runCatchingNonCancellation { fetchAlbumList(config, "newest", 20) } }
                val frequentDeferred = async { runCatchingNonCancellation { fetchAlbumList(config, "frequent", 20) } }
                val allAlbumsDeferred = async { runCatchingNonCancellation { fetchAllAlbumsPaginated(config) } }

                // Step 2 (Attempt 1): Artists
                val artistsPrimaryDeferred = async { runCatchingNonCancellation { fetchArtists(config) } }

                // Step 3: Playlists, Genres, Starred & Random Sample (isolated so code 70 never cancels albums/artists)
                val playlistsDeferred = async { runCatchingNonCancellation { fetchPlaylists(config) } }
                val genresDeferred = async { runCatchingNonCancellation { fetchGenres(config) } }
                val starredSongsDeferred = async { runCatchingNonCancellation { fetchStarredSongs(config) } }
                val randomSongsDeferred = async {
                    runCatchingNonCancellation { fetchRandomSongs(config, size = RANDOM_SONGS_SYNC_COUNT) }
                }

                val pingResult = pingDeferred.await()
                val musicFoldersResult = musicFoldersDeferred.await()
                val recentResult = recentDeferred.await()
                val newestResult = newestDeferred.await()
                val frequentResult = frequentDeferred.await()
                val allAlbumsResult = allAlbumsDeferred.await()
                val artistsPrimaryResult = artistsPrimaryDeferred.await()
                val playlistsResult = playlistsDeferred.await()
                val genresResult = genresDeferred.await()
                val starredSongsResult = starredSongsDeferred.await()
                val randomSongsResult = randomSongsDeferred.await()

                val pingResponse = pingResult.getOrNull()
                val pingOk = pingResponse?.isOk == true
                val isNavidrome = pingResponse?.type.equals("navidrome", ignoreCase = true)
                val musicFoldersEmpty = musicFoldersResult.getOrNull()?.isEmpty() ?: true

                val recentAlbums = recentResult.getOrDefault(emptyList())
                val newestAlbums = newestResult.getOrDefault(emptyList())
                val frequentAlbums = frequentResult.getOrDefault(emptyList())
                val allAlbums = allAlbumsResult.getOrDefault(emptyList())

                val primaryArtistsFailed = artistsPrimaryResult.isFailure
                var artistsCode70 = artistsPrimaryResult.exceptionOrNull().isSubsonicCode(SUBSONIC_ERROR_DATA_NOT_FOUND)
                val primaryArtists = artistsPrimaryResult.getOrDefault(emptyList())
                var artists = primaryArtists

                // Step 2 (Attempt 2): Fallback to getIndexes.view if getArtists failed or returned empty
                if (primaryArtistsFailed || artists.isEmpty()) {
                    val indexesResult = runCatchingNonCancellation { fetchIndexesArtists(config) }
                    if (indexesResult.exceptionOrNull().isSubsonicCode(SUBSONIC_ERROR_DATA_NOT_FOUND)) {
                        artistsCode70 = true
                    }
                    val indexesArtists = indexesResult.getOrDefault(emptyList())
                    if (indexesArtists.isNotEmpty()) {
                        artists = indexesArtists
                    }
                }

                // Step 2 (Fallback 1): OpenSubsonic empty-query search3 if still empty or code 70
                var search3Albums = emptyList<AlbumDto>()
                if (artists.isEmpty() || artistsCode70) {
                    val search3Result = runCatchingNonCancellation { fetchSearch3Fallback(config) }
                    if (search3Result.exceptionOrNull().isSubsonicCode(SUBSONIC_ERROR_DATA_NOT_FOUND)) {
                        artistsCode70 = true
                    }
                    val search3 = search3Result.getOrNull()
                    if (search3 != null) {
                        search3Albums = search3.album
                        val search3Artists = search3.artist.map { it.toDomain() }
                        if (search3Artists.isNotEmpty()) {
                            artists = mergeArtists(artists, search3Artists)
                        }
                    }
                }

                val recentOrderMap = recentAlbums.mapIndexed { idx, dto -> dto.id to idx }.toMap()
                val newestOrderMap = newestAlbums.mapIndexed { idx, dto -> dto.id to idx }.toMap()
                val mergedAlbums = linkedMapOf<String, AlbumDto>()
                (allAlbums + recentAlbums + newestAlbums + frequentAlbums + search3Albums).forEach { dto ->
                    if (dto.id.isNotBlank()) {
                        val existing = mergedAlbums[dto.id]
                        mergedAlbums[dto.id] = if (existing == null) {
                            dto
                        } else {
                            existing.copy(playCount = maxOf(existing.playCount, dto.playCount))
                        }
                    }
                }

                // Step 2 (Fallback 2): Derive Artist entries from merged albums if still empty or missing
                if (mergedAlbums.isNotEmpty() && (artists.isEmpty() || primaryArtistsFailed || artistsCode70)) {
                    val derivedArtists = deriveArtistsFromAlbums(mergedAlbums.values)
                    artists = mergeArtists(artists, derivedArtists)
                }

                val hasLibraryData = mergedAlbums.isNotEmpty() || artists.isNotEmpty()
                if (!pingOk && !hasLibraryData && !artistsCode70) {
                    throw pingResult.exceptionOrNull()
                        ?: IllegalStateException("Could not connect to the server.")
                }

                val albumEntities = mergedAlbums.values.map { dto ->
                    dto.toDomain().toEntity(
                        playCount = dto.playCount,
                        recentOrder = recentOrderMap[dto.id] ?: Int.MAX_VALUE,
                        addedOrder = newestOrderMap[dto.id] ?: Int.MAX_VALUE
                    )
                }

                albumDao.replaceAll(albumEntities)
                artistDao.replaceAll(artists.map { it.toEntity() })
                if (playlistsResult.isSuccess) {
                    playlistDao.replaceAll(playlistsResult.getOrDefault(emptyList()).map { it.toEntity() })
                }
                if (genresResult.isSuccess) {
                    genreDao.replaceAll(genresResult.getOrDefault(emptyList()).map { it.toEntity() })
                }
                val starredSongs = starredSongsResult.getOrDefault(emptyList())
                val randomSongs = randomSongsResult.getOrDefault(emptyList())
                if (starredSongs.isNotEmpty() || randomSongs.isNotEmpty()) {
                    val starredIds = starredSongs.mapTo(hashSetOf()) { it.id }
                    val mergedSongs = linkedMapOf<String, Song>()
                    randomSongs.forEach { song ->
                        if (song.id.isNotBlank()) {
                            mergedSongs[song.id] = if (song.id in starredIds) {
                                song.copy(isStarred = true)
                            } else {
                                song
                            }
                        }
                    }
                    starredSongs.forEach { song ->
                        if (song.id.isNotBlank()) {
                            mergedSongs[song.id] = song.copy(isStarred = true)
                        }
                    }
                    if (mergedSongs.isNotEmpty()) {
                        upsertSongsPreservingDownloads(mergedSongs.values.toList())
                    }
                }

                // Step 5: Clear diagnostic state
                val usedFallback = (primaryArtistsFailed || primaryArtists.isEmpty()) && hasLibraryData
                syncDiagnostic.value = when {
                    !usedFallback && hasLibraryData -> null
                    usedFallback && hasLibraryData -> LibrarySyncDiagnostic(
                        title = "Compatibility mode active",
                        message = "Connected to the server, but the artists endpoint returned error 70 (no library assigned to user). The library was loaded in fallback mode. On migrated Navidrome 0.6x servers, check library permissions or the user_library table.",
                        severity = LibraryDiagnosticSeverity.WARNING,
                        usedFallback = true,
                        errorCode = if (artistsCode70) SUBSONIC_ERROR_DATA_NOT_FOUND else null
                    )
                    !hasLibraryData && pingOk && (musicFoldersEmpty || artistsCode70) -> LibrarySyncDiagnostic(
                        title = "No library assigned to user",
                        message = "Connected to the server, but no library is assigned to your user${if (isNavidrome) " in Navidrome" else ""}. Check library permissions in the server panel — on migrated 0.6x versions, the user_library table may be empty.",
                        severity = LibraryDiagnosticSeverity.ERROR,
                        usedFallback = false,
                        errorCode = if (artistsCode70) SUBSONIC_ERROR_DATA_NOT_FOUND else null
                    )
                    else -> null
                }
            }
        }
    }

    override suspend fun getAlbumDetail(albumId: String): Result<Album> = withContext(ioDispatcher) {
        val rawConfig = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

        if (rawConfig.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val album = DemoCatalog.albums.firstOrNull { it.id == albumId }
                ?.applyDemoStars(overrides)
                ?: return@withContext Result.failure(NoSuchElementException("Album not found."))
            return@withContext Result.success(album)
        }

        val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getAlbum(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getAlbum"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = albumId
            )
            val response = envelope.response
            if (!response.isOk || response.album == null) {
                throw response.toApiException("Failed to load album.")
            }
            val album = response.album.toDomain()
            upsertSongsPreservingDownloads(album.songs)
            album
        }

        if (remoteResult.isSuccess) return@withContext remoteResult

        val cachedAlbum = albumDao.getById(albumId)
        if (cachedAlbum != null) {
            val cachedSongs = songDao.getByAlbumId(albumId).map { it.toDomain() }
            Result.success(cachedAlbum.toDomain(songs = cachedSongs))
        } else {
            remoteResult
        }
    }

    override suspend fun getArtistDetail(artistId: String): Result<Artist> = withContext(ioDispatcher) {
        val rawConfig = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

        if (rawConfig.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val artist = DemoCatalog.artists.firstOrNull { it.id == artistId }?.let { found ->
                found.copy(albums = found.albums.map { it.applyDemoStars(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Artist not found."))
            return@withContext Result.success(artist)
        }

        val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getArtist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = artistId
            )
            val response = envelope.response
            if (!response.isOk || response.artist == null) {
                throw response.toApiException("Failed to load artist.")
            }
            val artist = response.artist.toDomain()
            if (artist.albums.isNotEmpty()) {
                albumDao.upsertAll(artist.albums.map { it.toEntity() })
            }
            artist
        }

        if (remoteResult.isSuccess) return@withContext remoteResult

        val cachedArtist = artistDao.getById(artistId)
        if (cachedArtist != null) {
            val matchedAlbums = albumDao.observeAll().first()
                .filter { entity ->
                    entity.artistId == artistId ||
                        entity.artist.equals(cachedArtist.name, ignoreCase = true)
                }
                .map { it.toDomain() }
                .ifEmpty { albumDao.getByArtistId(artistId).map { it.toDomain() } }
            Result.success(cachedArtist.toDomain(albums = matchedAlbums))
        } else {
            remoteResult
        }
    }

    override suspend fun getPlaylistDetail(playlistId: String): Result<Playlist> = withContext(ioDispatcher) {
        val rawConfig = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

        if (rawConfig.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val playlist = demoPlaylists.value.firstOrNull { it.id == playlistId }?.let { found ->
                found.copy(songs = found.songs.map { it.applyDemoStar(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Playlist not found."))
            return@withContext Result.success(playlist)
        }

        val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getPlaylist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = playlistId
            )
            val response = envelope.response
            if (!response.isOk || response.playlist == null) {
                throw response.toApiException("Failed to load playlist.")
            }
            val playlist = response.playlist.toDomain()
            upsertSongsPreservingDownloads(playlist.songs)
            playlistDao.upsertAll(listOf(playlist.toEntity()))
            playlist
        }

        if (remoteResult.isSuccess) return@withContext remoteResult

        val cachedPlaylist = playlistDao.getById(playlistId)
        if (cachedPlaylist != null) {
            Result.success(cachedPlaylist.toDomain())
        } else {
            remoteResult
        }
    }

    override suspend fun createPlaylist(name: String, songIds: List<String>): Result<Playlist> =
        withContext(ioDispatcher) {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Enter a playlist name."))
            }

            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val overrides = demoStarredOverrides.value
                val songMap = DemoCatalog.songs.associateBy { it.id }
                val songs = songIds.mapNotNull { id -> songMap[id]?.applyDemoStar(overrides) }
                val created = Playlist(
                    id = "demo-pl-${UUID.randomUUID().toString().take(8)}",
                    name = trimmedName,
                    comment = null,
                    songCount = songs.size,
                    durationSeconds = songs.sumOf { it.durationSeconds },
                    coverArtId = songs.firstOrNull()?.coverArtId,
                    isSmart = false,
                    songs = songs
                )
                demoPlaylists.update { current -> current + created }
                return@withContext Result.success(created)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.createPlaylist(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "createPlaylist"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    name = trimmedName,
                    songIds = songIds
                )
                val response = envelope.response
                if (!response.isOk) {
                    throw response.toApiException("Failed to create playlist.")
                }

                val returned = response.playlist?.toDomain()
                if (returned != null) {
                    upsertSongsPreservingDownloads(returned.songs)
                    playlistDao.upsertAll(listOf(returned.toEntity()))
                    returned
                } else {
                    val refreshed = fetchPlaylists(config)
                    playlistDao.replaceAll(refreshed.map { it.toEntity() })
                    refreshed.lastOrNull { it.name.equals(trimmedName, ignoreCase = true) }
                        ?: Playlist(
                            id = UUID.randomUUID().toString(),
                            name = trimmedName,
                            songCount = songIds.size,
                            durationSeconds = 0,
                            coverArtId = null
                        )
                }
            }
        }

    override suspend fun renamePlaylist(playlistId: String, newName: String): Result<Unit> =
        withContext(ioDispatcher) {
            val trimmedName = newName.trim()
            if (trimmedName.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid playlist name."))
            }

            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val exists = demoPlaylists.value.any { it.id == playlistId }
                if (!exists) {
                    return@withContext Result.failure(NoSuchElementException("Playlist not found."))
                }
                demoPlaylists.update { current ->
                    current.map { playlist ->
                        if (playlist.id == playlistId) playlist.copy(name = trimmedName) else playlist
                    }
                }
                return@withContext Result.success(Unit)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.updatePlaylist(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "updatePlaylist"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    playlistId = playlistId,
                    name = trimmedName
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to rename playlist.")
                }
                val existing = playlistDao.getById(playlistId)
                if (existing != null) {
                    playlistDao.upsertAll(listOf(existing.copy(name = trimmedName)))
                } else {
                    val refreshed = runCatchingNonCancellation { fetchPlaylists(config) }.getOrNull()
                    if (refreshed != null) {
                        playlistDao.replaceAll(refreshed.map { it.toEntity() })
                    }
                }
            }
        }

    override suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        withContext(ioDispatcher) {
            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val exists = demoPlaylists.value.any { it.id == playlistId }
                if (!exists) {
                    return@withContext Result.failure(NoSuchElementException("Playlist not found."))
                }
                demoPlaylists.update { current -> current.filterNot { it.id == playlistId } }
                return@withContext Result.success(Unit)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.deletePlaylist(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "deletePlaylist"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = playlistId
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to delete playlist.")
                }
                playlistDao.deleteById(playlistId)
            }
        }

    override suspend fun addSongsToPlaylist(playlistId: String, songIds: List<String>): Result<Unit> =
        withContext(ioDispatcher) {
            val cleanIds = songIds.filter { it.isNotBlank() }
            if (cleanIds.isEmpty()) {
                return@withContext Result.success(Unit)
            }

            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val exists = demoPlaylists.value.any { it.id == playlistId }
                if (!exists) {
                    return@withContext Result.failure(NoSuchElementException("Playlist not found."))
                }
                val overrides = demoStarredOverrides.value
                val songMap = DemoCatalog.songs.associateBy { it.id }
                val songsToAdd = cleanIds.mapNotNull { id -> songMap[id]?.applyDemoStar(overrides) }
                demoPlaylists.update { current ->
                    current.map { playlist ->
                        if (playlist.id == playlistId) {
                            val updatedSongs = playlist.songs + songsToAdd
                            playlist.copy(
                                songs = updatedSongs,
                                songCount = updatedSongs.size,
                                durationSeconds = updatedSongs.sumOf { it.durationSeconds },
                                coverArtId = playlist.coverArtId ?: updatedSongs.firstOrNull()?.coverArtId
                            )
                        } else {
                            playlist
                        }
                    }
                }
                return@withContext Result.success(Unit)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.updatePlaylist(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "updatePlaylist"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    playlistId = playlistId,
                    songIdsToAdd = cleanIds
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to add tracks to playlist.")
                }
                refreshSinglePlaylistInRoom(config, playlistId)
            }
        }

    override suspend fun removeSongFromPlaylist(playlistId: String, songIndex: Int): Result<Unit> =
        withContext(ioDispatcher) {
            if (songIndex < 0) {
                return@withContext Result.failure(IndexOutOfBoundsException("Invalid track index."))
            }

            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val target = demoPlaylists.value.firstOrNull { it.id == playlistId }
                    ?: return@withContext Result.failure(NoSuchElementException("Playlist not found."))
                if (songIndex !in target.songs.indices) {
                    return@withContext Result.failure(IndexOutOfBoundsException("Invalid track index."))
                }
                demoPlaylists.update { current ->
                    current.map { playlist ->
                        if (playlist.id == playlistId) {
                            val updatedSongs = playlist.songs.filterIndexed { index, _ -> index != songIndex }
                            playlist.copy(
                                songs = updatedSongs,
                                songCount = updatedSongs.size,
                                durationSeconds = updatedSongs.sumOf { it.durationSeconds },
                                coverArtId = updatedSongs.firstOrNull()?.coverArtId
                            )
                        } else {
                            playlist
                        }
                    }
                }
                return@withContext Result.success(Unit)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.updatePlaylist(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "updatePlaylist"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    playlistId = playlistId,
                    songIndicesToRemove = listOf(songIndex)
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to remove track from playlist.")
                }
                refreshSinglePlaylistInRoom(config, playlistId)
            }
        }

    override suspend fun getSimilarSongs(songId: String, count: Int): Result<List<Song>> =
        withContext(ioDispatcher) {
            val safeCount = count.coerceAtLeast(1)
            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                val overrides = demoStarredOverrides.value
                val catalog = DemoCatalog.songs.map { it.applyDemoStar(overrides) }
                val mix = buildLocalSimilarMix(
                    seedSongId = songId,
                    candidates = catalog,
                    count = safeCount
                )
                return@withContext Result.success(mix)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            val remoteResult = runCatchingNonCancellation {
                val envelope = subsonicApi.getSimilarSongs2(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "getSimilarSongs2"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = songId,
                    count = safeCount
                )
                val response = envelope.response
                if (!response.isOk) {
                    throw response.toApiException("Failed to load similar songs.")
                }
                val songs = response.similarSongs2?.song.orEmpty().map { it.toDomain() }
                if (songs.isNotEmpty()) {
                    upsertSongsPreservingDownloads(songs)
                }
                songs
            }

            val remoteSongs = remoteResult.getOrNull().orEmpty()
            if (remoteSongs.isNotEmpty()) {
                return@withContext Result.success(remoteSongs)
            }

            val localSongs = songDao.observeAll().first().map { it.toDomain() }
            if (localSongs.isNotEmpty()) {
                val fallbackMix = buildLocalSimilarMix(
                    seedSongId = songId,
                    candidates = localSongs,
                    count = safeCount
                )
                return@withContext Result.success(fallbackMix)
            }

            if (remoteResult.isSuccess) {
                Result.success(emptyList())
            } else {
                remoteResult
            }
        }

    override suspend fun createSongShareUrl(songId: String, description: String?): Result<String> =
        withContext(ioDispatcher) {
            if (songId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid track for sharing."))
            }

            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                return@withContext Result.failure(
                    IllegalStateException("Shareable links require a connected Navidrome server.")
                )
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.createShare(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "createShare"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = songId,
                    description = description?.trim()?.takeIf { it.isNotEmpty() }
                )
                val response = envelope.response
                if (!response.isOk) {
                    val errorCode = response.error?.code ?: 0
                    val errorMessage = response.error?.message.orEmpty()
                    val isSharingDisabled = errorCode == SUBSONIC_ERROR_NOT_AUTHORIZED ||
                        (
                            errorMessage.contains("shar", ignoreCase = true) &&
                                (
                                    errorMessage.contains("disabled", ignoreCase = true) ||
                                        errorMessage.contains("not enabled", ignoreCase = true)
                                    )
                            )
                    if (isSharingDisabled) {
                        throw SubsonicApiException(
                            code = errorCode,
                            message = "Link sharing is disabled on your Navidrome server."
                        )
                    }
                    throw response.toApiException("Could not generate the shareable link.")
                }

                response.shares?.share
                    ?.firstOrNull()
                    ?.url
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("The server did not return a shareable link.")
            }
        }

    override suspend fun search(query: String): Result<SearchResults> = withContext(ioDispatcher) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.success(SearchResults())
        }

        val rawConfig = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

        if (rawConfig.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val matchedArtists = DemoCatalog.artists.filter {
                it.name.contains(trimmed, ignoreCase = true)
            }
            val matchedAlbums = DemoCatalog.albums
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.artist.contains(trimmed, ignoreCase = true) ||
                        (it.genre?.contains(trimmed, ignoreCase = true) == true)
                }
                .map { it.applyDemoStars(overrides) }
            val matchedSongs = DemoCatalog.songs
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.artist.contains(trimmed, ignoreCase = true) ||
                        it.album.contains(trimmed, ignoreCase = true) ||
                        (it.genre?.contains(trimmed, ignoreCase = true) == true)
                }
                .map { it.applyDemoStar(overrides) }

            return@withContext Result.success(
                SearchResults(
                    artists = matchedArtists,
                    albums = matchedAlbums,
                    songs = matchedSongs
                )
            )
        }

        val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.search3(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "search3"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                query = trimmed
            )
            val response = envelope.response
            if (!response.isOk) {
                throw response.toApiException("Search failed.")
            }
            val results = response.searchResult3?.toDomain() ?: SearchResults()
            if (results.songs.isNotEmpty()) {
                upsertSongsPreservingDownloads(results.songs)
            }
            results
        }

        if (remoteResult.isSuccess) return@withContext remoteResult

        // Fallback to local Room cache
        Result.success(
            SearchResults(
                artists = artistDao.search(trimmed).map { it.toDomain() },
                albums = albumDao.search(trimmed).map { it.toDomain() },
                songs = songDao.search(trimmed).map { it.toDomain() }
            )
        )
    }

    override suspend fun toggleStar(songId: String, currentlyStarred: Boolean): Result<Boolean> =
        withContext(ioDispatcher) {
            val newStarred = !currentlyStarred
            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                demoStarredOverrides.update { current -> current + (songId to newStarred) }
                return@withContext Result.success(newStarred)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val endpoint = if (newStarred) "star" else "unstar"
                val url = SubsonicAuth.endpointUrl(config.baseUrl, endpoint)
                val auth = SubsonicAuth.buildAuthQueryMap(config)
                val envelope = if (newStarred) {
                    subsonicApi.star(url = url, auth = auth, id = songId)
                } else {
                    subsonicApi.unstar(url = url, auth = auth, id = songId)
                }
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to update favorite.")
                }
                songDao.updateStarred(songId = songId, isStarred = newStarred)
                newStarred
            }
        }

    override suspend fun scrobble(songId: String, submission: Boolean): Result<Unit> =
        withContext(ioDispatcher) {
            val rawConfig = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Server not configured."))

            if (rawConfig.isDemoMode) {
                return@withContext Result.success(Unit)
            }

            val config = rawConfig.copy(baseUrl = resolveBaseUrl(rawConfig))

            runCatchingNonCancellation {
                val envelope = subsonicApi.scrobble(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "scrobble"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = songId,
                    submission = submission
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Failed to submit scrobble.")
                }
            }
        }

    private suspend fun refreshSinglePlaylistInRoom(config: ServerConfig, playlistId: String) {
        val refreshed = runCatchingNonCancellation {
            val envelope = subsonicApi.getPlaylist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = playlistId
            )
            if (envelope.response.isOk) envelope.response.playlist?.toDomain() else null
        }.getOrNull()

        if (refreshed != null) {
            upsertSongsPreservingDownloads(refreshed.songs)
            playlistDao.upsertAll(listOf(refreshed.toEntity()))
        }
    }

    private fun buildLocalSimilarMix(
        seedSongId: String,
        candidates: List<Song>,
        count: Int
    ): List<Song> {
        val seed = candidates.firstOrNull { it.id == seedSongId }
        val pool = candidates.filterNot { it.id == seedSongId }
        if (pool.isEmpty()) return emptyList()

        val sameGenreAndArtist = mutableListOf<Song>()
        val sameGenre = mutableListOf<Song>()
        val sameArtist = mutableListOf<Song>()
        val others = mutableListOf<Song>()

        pool.forEach { song ->
            val matchesGenre = !seed?.genre.isNullOrBlank() &&
                song.genre.equals(seed?.genre, ignoreCase = true)
            val matchesArtist = seed != null && (
                (!seed.artistId.isNullOrBlank() && song.artistId == seed.artistId) ||
                    song.artist.equals(seed.artist, ignoreCase = true)
                )

            when {
                matchesGenre && matchesArtist -> sameGenreAndArtist += song
                matchesGenre -> sameGenre += song
                matchesArtist -> sameArtist += song
                else -> others += song
            }
        }

        val ordered = sameGenre + sameGenreAndArtist + sameArtist + others
        return ordered.distinctBy { it.id }.take(count)
    }

    private suspend fun fetchPing(config: ServerConfig): SubsonicResponseDto {
        val envelope = subsonicApi.ping(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "ping"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to ping server.")
        }
        return envelope.response
    }

    private suspend fun fetchMusicFolders(config: ServerConfig): List<String> {
        val envelope = subsonicApi.getMusicFolders(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getMusicFolders"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch music folders.")
        }
        return envelope.response.musicFolders?.musicFolder.orEmpty().map { it.id }
    }

    private suspend fun fetchAllAlbumsPaginated(config: ServerConfig): List<AlbumDto> {
        val collected = mutableListOf<AlbumDto>()
        var offset = 0
        for (page in 0 until MAX_ALBUM_PAGES) {
            val batch = fetchAlbumList(
                config = config,
                type = "alphabeticalByName",
                size = ALBUM_PAGE_SIZE,
                offset = offset
            )
            if (batch.isEmpty()) break
            collected += batch
            if (batch.size < ALBUM_PAGE_SIZE) break
            offset += ALBUM_PAGE_SIZE
        }
        return collected
    }

    private suspend fun fetchAlbumList(
        config: ServerConfig,
        type: String,
        size: Int,
        offset: Int = 0
    ): List<AlbumDto> {
        val envelope = subsonicApi.getAlbumList2(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getAlbumList2"),
            auth = SubsonicAuth.buildAuthQueryMap(config),
            type = type,
            size = size,
            offset = offset
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch albums.")
        }
        return envelope.response.albumList2?.album.orEmpty()
    }

    private suspend fun fetchArtists(config: ServerConfig): List<Artist> {
        val envelope = subsonicApi.getArtists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch artists.")
        }
        return envelope.response.artists?.index.orEmpty()
            .flatMap { it.artist }
            .map { it.toDomain() }
    }

    private suspend fun fetchIndexesArtists(config: ServerConfig): List<Artist> {
        val envelope = subsonicApi.getIndexes(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getIndexes"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch artist indexes.")
        }
        return envelope.response.indexes?.index.orEmpty()
            .flatMap { it.artist }
            .map { it.toDomain() }
    }

    private suspend fun fetchSearch3Fallback(config: ServerConfig): SearchResult3Dto {
        val envelope = subsonicApi.search3(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "search3"),
            auth = SubsonicAuth.buildAuthQueryMap(config),
            query = "",
            artistCount = SEARCH3_FALLBACK_COUNT,
            albumCount = SEARCH3_FALLBACK_COUNT,
            songCount = 0
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch library via search3.")
        }
        return envelope.response.searchResult3 ?: SearchResult3Dto()
    }

    private suspend fun fetchPlaylists(config: ServerConfig): List<Playlist> {
        val envelope = subsonicApi.getPlaylists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch playlists.")
        }
        return envelope.response.playlists?.playlist.orEmpty().map { it.toDomain() }
    }

    private suspend fun fetchGenres(config: ServerConfig): List<Genre> {
        val envelope = subsonicApi.getGenres(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getGenres"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch genres.")
        }
        return envelope.response.genres?.genre.orEmpty()
            .filter { it.value.isNotBlank() }
            .map { it.toDomain() }
    }

    private suspend fun fetchStarredSongs(config: ServerConfig): List<Song> {
        val envelope = subsonicApi.getStarred2(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getStarred2"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch favorites.")
        }
        return envelope.response.starred2?.song.orEmpty().map { it.toDomain() }
    }

    private suspend fun fetchRandomSongs(
        config: ServerConfig,
        size: Int = RANDOM_SONGS_SYNC_COUNT,
        musicFolderId: String? = null
    ): List<Song> {
        val envelope = subsonicApi.getRandomSongs(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getRandomSongs"),
            auth = SubsonicAuth.buildAuthQueryMap(config),
            size = size,
            musicFolderId = musicFolderId
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Failed to fetch random songs.")
        }
        return envelope.response.randomSongs?.song.orEmpty().map { it.toDomain() }
    }

    private fun deriveArtistsFromAlbums(albums: Collection<AlbumDto>): List<Artist> {
        val grouped = linkedMapOf<String, MutableList<AlbumDto>>()
        albums.forEach { album ->
            val artistName = album.artist.trim()
            if (artistName.isNotBlank()) {
                val key = album.artistId?.takeIf { it.isNotBlank() } ?: artistName.lowercase()
                grouped.getOrPut(key) { mutableListOf() }.add(album)
            }
        }
        return grouped.entries.map { (key, group) ->
            val firstAlbum = group.first()
            Artist(
                id = key,
                name = firstAlbum.artist.trim(),
                albumCount = group.size,
                coverArtId = firstAlbum.coverArt?.takeIf { it.isNotBlank() }
                    ?: group.firstNotNullOfOrNull { it.coverArt?.takeIf { c -> c.isNotBlank() } }
            )
        }.sortedBy { it.name.lowercase() }
    }

    private fun mergeArtists(primary: List<Artist>, additional: List<Artist>): List<Artist> {
        if (primary.isEmpty()) return additional
        if (additional.isEmpty()) return primary
        val merged = linkedMapOf<String, Artist>()
        val seenNames = hashSetOf<String>()
        primary.forEach { artist ->
            merged[artist.id] = artist
            seenNames.add(artist.name.trim().lowercase())
        }
        additional.forEach { artist ->
            val normalizedName = artist.name.trim().lowercase()
            if (!merged.containsKey(artist.id) && !seenNames.contains(normalizedName)) {
                merged[artist.id] = artist
                seenNames.add(normalizedName)
            }
        }
        return merged.values.sortedBy { it.name.lowercase() }
    }

    private fun SubsonicResponseDto.toApiException(fallbackMessage: String): SubsonicApiException {
        val code = error?.code ?: 0
        val message = error?.message?.takeIf { it.isNotBlank() } ?: fallbackMessage
        return SubsonicApiException(code = code, message = message)
    }

    private fun Throwable?.isSubsonicCode(code: Int): Boolean {
        return this is SubsonicApiException && this.code == code
    }

    private inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun upsertSongsPreservingDownloads(songs: List<Song>) {
        if (songs.isEmpty()) return
        songs.chunked(UPSERT_CHUNK_SIZE).forEach { chunk ->
            val existingMap = songDao.getByIds(chunk.map { it.id }).associateBy { it.id }
            val merged = chunk.map { song -> song.toEntity(existing = existingMap[song.id]) }
            songDao.upsertAll(merged)
        }
    }

    private fun Song.applyDemoStar(overrides: Map<String, Boolean>): Song {
        val overridden = overrides[id] ?: return this
        return copy(isStarred = overridden)
    }

    private fun Album.applyDemoStars(overrides: Map<String, Boolean>): Album {
        if (overrides.isEmpty() || songs.isEmpty()) return this
        return copy(songs = songs.map { it.applyDemoStar(overrides) })
    }

    private companion object {
        const val ALBUM_PAGE_SIZE = 500
        const val MAX_ALBUM_PAGES = 10
        const val SEARCH3_FALLBACK_COUNT = 500
        const val RANDOM_SONGS_SYNC_COUNT = 500
        const val UPSERT_CHUNK_SIZE = 500
        const val SUBSONIC_ERROR_NOT_AUTHORIZED = 50
        const val SUBSONIC_ERROR_DATA_NOT_FOUND = 70
    }
}
