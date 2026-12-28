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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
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
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LibraryRepository {

    @Inject
    constructor(
        userPreferencesStore: UserPreferencesStore,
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
        ioDispatcher = Dispatchers.IO
    )

    private val demoStarredOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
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

    override fun observePlaylists(): Flow<List<Playlist>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoStarredOverrides.map { overrides ->
                    DemoCatalog.playlists.map { playlist ->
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
        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            syncDiagnostic.value = null
            return@withContext Result.success(Unit)
        }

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

                // Step 3: Playlists & Genres (isolated so code 70 never cancels albums/artists)
                val playlistsDeferred = async { runCatchingNonCancellation { fetchPlaylists(config) } }
                val genresDeferred = async { runCatchingNonCancellation { fetchGenres(config) } }

                val pingResult = pingDeferred.await()
                val musicFoldersResult = musicFoldersDeferred.await()
                val recentResult = recentDeferred.await()
                val newestResult = newestDeferred.await()
                val frequentResult = frequentDeferred.await()
                val allAlbumsResult = allAlbumsDeferred.await()
                val artistsPrimaryResult = artistsPrimaryDeferred.await()
                val playlistsResult = playlistsDeferred.await()
                val genresResult = genresDeferred.await()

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
                        ?: IllegalStateException("Não foi possível conectar ao servidor.")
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

                // Step 5: Clear diagnostic state
                val usedFallback = (primaryArtistsFailed || primaryArtists.isEmpty()) && hasLibraryData
                syncDiagnostic.value = when {
                    !usedFallback && hasLibraryData -> null
                    usedFallback && hasLibraryData -> LibrarySyncDiagnostic(
                        title = "Modo de compatibilidade ativo",
                        message = "Conectado ao servidor, mas o endpoint de artistas retornou erro 70 (biblioteca não associada ao usuário). A biblioteca foi carregada em modo de fallback. Em servidores Navidrome 0.6x migrados, verifique as permissões de biblioteca ou a tabela user_library.",
                        severity = LibraryDiagnosticSeverity.WARNING,
                        usedFallback = true,
                        errorCode = if (artistsCode70) SUBSONIC_ERROR_DATA_NOT_FOUND else null
                    )
                    !hasLibraryData && pingOk && (musicFoldersEmpty || artistsCode70) -> LibrarySyncDiagnostic(
                        title = "Nenhuma biblioteca associada ao usuário",
                        message = "Conectado ao servidor, mas nenhuma biblioteca está associada ao seu usuário${if (isNavidrome) " no Navidrome" else ""}. Verifique as permissões de biblioteca no painel do servidor — em versões 0.6x migradas, a tabela user_library pode estar vazia.",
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
        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val album = DemoCatalog.albums.firstOrNull { it.id == albumId }
                ?.applyDemoStars(overrides)
                ?: return@withContext Result.failure(NoSuchElementException("Álbum não encontrado."))
            return@withContext Result.success(album)
        }

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getAlbum(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getAlbum"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = albumId
            )
            val response = envelope.response
            if (!response.isOk || response.album == null) {
                throw response.toApiException("Erro ao carregar álbum.")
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
        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val artist = DemoCatalog.artists.firstOrNull { it.id == artistId }?.let { found ->
                found.copy(albums = found.albums.map { it.applyDemoStars(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Artista não encontrado."))
            return@withContext Result.success(artist)
        }

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getArtist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = artistId
            )
            val response = envelope.response
            if (!response.isOk || response.artist == null) {
                throw response.toApiException("Erro ao carregar artista.")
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
        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val playlist = DemoCatalog.playlists.firstOrNull { it.id == playlistId }?.let { found ->
                found.copy(songs = found.songs.map { it.applyDemoStar(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Playlist não encontrada."))
            return@withContext Result.success(playlist)
        }

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.getPlaylist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = playlistId
            )
            val response = envelope.response
            if (!response.isOk || response.playlist == null) {
                throw response.toApiException("Erro ao carregar playlist.")
            }
            val playlist = response.playlist.toDomain()
            upsertSongsPreservingDownloads(playlist.songs)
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

    override suspend fun search(query: String): Result<SearchResults> = withContext(ioDispatcher) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.success(SearchResults())
        }

        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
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

        val remoteResult = runCatchingNonCancellation {
            val envelope = subsonicApi.search3(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "search3"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                query = trimmed
            )
            val response = envelope.response
            if (!response.isOk) {
                throw response.toApiException("Erro ao buscar.")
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
            val config = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

            if (config.isDemoMode) {
                demoStarredOverrides.update { current -> current + (songId to newStarred) }
                return@withContext Result.success(newStarred)
            }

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
                    throw envelope.response.toApiException("Erro ao atualizar favorito.")
                }
                songDao.updateStarred(songId = songId, isStarred = newStarred)
                newStarred
            }
        }

    override suspend fun scrobble(songId: String, submission: Boolean): Result<Unit> =
        withContext(ioDispatcher) {
            val config = serverConfigFlow.first()
                ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

            if (config.isDemoMode) {
                return@withContext Result.success(Unit)
            }

            runCatchingNonCancellation {
                val envelope = subsonicApi.scrobble(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "scrobble"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = songId,
                    submission = submission
                )
                if (!envelope.response.isOk) {
                    throw envelope.response.toApiException("Erro ao registrar reprodução.")
                }
            }
        }

    private suspend fun fetchPing(config: ServerConfig): SubsonicResponseDto {
        val envelope = subsonicApi.ping(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "ping"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Erro ao verificar servidor.")
        }
        return envelope.response
    }

    private suspend fun fetchMusicFolders(config: ServerConfig): List<String> {
        val envelope = subsonicApi.getMusicFolders(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getMusicFolders"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Erro ao buscar pastas de música.")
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
            throw envelope.response.toApiException("Erro ao buscar álbuns.")
        }
        return envelope.response.albumList2?.album.orEmpty()
    }

    private suspend fun fetchArtists(config: ServerConfig): List<Artist> {
        val envelope = subsonicApi.getArtists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Erro ao buscar artistas.")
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
            throw envelope.response.toApiException("Erro ao buscar índice de artistas.")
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
            throw envelope.response.toApiException("Erro ao buscar biblioteca via search3.")
        }
        return envelope.response.searchResult3 ?: SearchResult3Dto()
    }

    private suspend fun fetchPlaylists(config: ServerConfig): List<Playlist> {
        val envelope = subsonicApi.getPlaylists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Erro ao buscar playlists.")
        }
        return envelope.response.playlists?.playlist.orEmpty().map { it.toDomain() }
    }

    private suspend fun fetchGenres(config: ServerConfig): List<Genre> {
        val envelope = subsonicApi.getGenres(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getGenres"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw envelope.response.toApiException("Erro ao buscar gêneros.")
        }
        return envelope.response.genres?.genre.orEmpty()
            .filter { it.value.isNotBlank() }
            .map { it.toDomain() }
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
        val existingMap = songDao.getByIds(songs.map { it.id }).associateBy { it.id }
        val merged = songs.map { song -> song.toEntity(existing = existingMap[song.id]) }
        songDao.upsertAll(merged)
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
        const val SUBSONIC_ERROR_DATA_NOT_FOUND = 70
    }
}
