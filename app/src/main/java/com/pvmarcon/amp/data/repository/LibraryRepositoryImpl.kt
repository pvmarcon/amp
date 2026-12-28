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
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.data.remote.subsonic.toDomain
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
class LibraryRepositoryImpl @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore,
    private val subsonicApi: SubsonicApi,
    private val songDao: SongDao,
    private val albumDao: AlbumDao,
    private val artistDao: ArtistDao,
    private val playlistDao: PlaylistDao,
    private val genreDao: GenreDao
) : LibraryRepository {

    private val demoStarredOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    override fun observeHomeFeed(): Flow<HomeFeed> {
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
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
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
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
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                flowOf(DemoCatalog.artists)
            } else {
                artistDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override fun observeSongs(): Flow<List<Song>> {
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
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
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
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
        return userPreferencesStore.serverConfig.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                flowOf(DemoCatalog.genres)
            } else {
                genreDao.observeAll().map { list -> list.map { it.toDomain() } }
            }
        }
    }

    override suspend fun syncLibrary(): Result<Unit> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            return@withContext Result.success(Unit)
        }

        runCatching {
            coroutineScope {
                val recentDeferred = async { fetchAlbumList(config, "recent", 20) }
                val newestDeferred = async { fetchAlbumList(config, "newest", 20) }
                val frequentDeferred = async { fetchAlbumList(config, "frequent", 20) }
                val allAlbumsDeferred = async { fetchAlbumList(config, "alphabeticalByName", 200) }
                val artistsDeferred = async { fetchArtists(config) }
                val playlistsDeferred = async { fetchPlaylists(config) }
                val genresDeferred = async { fetchGenres(config) }

                val recentAlbums = recentDeferred.await()
                val newestAlbums = newestDeferred.await()
                val frequentAlbums = frequentDeferred.await()
                val allAlbums = allAlbumsDeferred.await()
                val artists = artistsDeferred.await()
                val playlists = playlistsDeferred.await()
                val genres = genresDeferred.await()

                val recentOrderMap = recentAlbums.mapIndexed { idx, dto -> dto.id to idx }.toMap()
                val newestOrderMap = newestAlbums.mapIndexed { idx, dto -> dto.id to idx }.toMap()
                val mergedAlbums = linkedMapOf<String, AlbumDto>()
                (allAlbums + recentAlbums + newestAlbums + frequentAlbums).forEach { dto ->
                    if (dto.id.isNotBlank()) {
                        val existing = mergedAlbums[dto.id]
                        mergedAlbums[dto.id] = if (existing == null) {
                            dto
                        } else {
                            existing.copy(playCount = maxOf(existing.playCount, dto.playCount))
                        }
                    }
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
                playlistDao.replaceAll(playlists.map { it.toEntity() })
                genreDao.replaceAll(genres.map { it.toEntity() })
            }
        }
    }

    override suspend fun getAlbumDetail(albumId: String): Result<Album> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val album = DemoCatalog.albums.firstOrNull { it.id == albumId }
                ?.applyDemoStars(overrides)
                ?: return@withContext Result.failure(NoSuchElementException("Álbum não encontrado."))
            return@withContext Result.success(album)
        }

        val remoteResult = runCatching {
            val envelope = subsonicApi.getAlbum(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getAlbum"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = albumId
            )
            val response = envelope.response
            if (!response.isOk || response.album == null) {
                throw IllegalStateException(response.error?.message ?: "Erro ao carregar álbum.")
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

    override suspend fun getArtistDetail(artistId: String): Result<Artist> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val artist = DemoCatalog.artists.firstOrNull { it.id == artistId }?.let { found ->
                found.copy(albums = found.albums.map { it.applyDemoStars(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Artista não encontrado."))
            return@withContext Result.success(artist)
        }

        val remoteResult = runCatching {
            val envelope = subsonicApi.getArtist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = artistId
            )
            val response = envelope.response
            if (!response.isOk || response.artist == null) {
                throw IllegalStateException(response.error?.message ?: "Erro ao carregar artista.")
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
            val cachedAlbums = albumDao.getByArtistId(artistId).map { it.toDomain() }
            Result.success(cachedArtist.toDomain(albums = cachedAlbums))
        } else {
            remoteResult
        }
    }

    override suspend fun getPlaylistDetail(playlistId: String): Result<Playlist> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            val overrides = demoStarredOverrides.value
            val playlist = DemoCatalog.playlists.firstOrNull { it.id == playlistId }?.let { found ->
                found.copy(songs = found.songs.map { it.applyDemoStar(overrides) })
            } ?: return@withContext Result.failure(NoSuchElementException("Playlist não encontrada."))
            return@withContext Result.success(playlist)
        }

        val remoteResult = runCatching {
            val envelope = subsonicApi.getPlaylist(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylist"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = playlistId
            )
            val response = envelope.response
            if (!response.isOk || response.playlist == null) {
                throw IllegalStateException(response.error?.message ?: "Erro ao carregar playlist.")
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

    override suspend fun search(query: String): Result<SearchResults> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.success(SearchResults())
        }

        val config = userPreferencesStore.serverConfig.first()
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

        val remoteResult = runCatching {
            val envelope = subsonicApi.search3(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "search3"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                query = trimmed
            )
            val response = envelope.response
            if (!response.isOk) {
                throw IllegalStateException(response.error?.message ?: "Erro ao buscar.")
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
        withContext(Dispatchers.IO) {
            val newStarred = !currentlyStarred
            val config = userPreferencesStore.serverConfig.first()
                ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

            if (config.isDemoMode) {
                demoStarredOverrides.update { current -> current + (songId to newStarred) }
                return@withContext Result.success(newStarred)
            }

            runCatching {
                val endpoint = if (newStarred) "star" else "unstar"
                val url = SubsonicAuth.endpointUrl(config.baseUrl, endpoint)
                val auth = SubsonicAuth.buildAuthQueryMap(config)
                val envelope = if (newStarred) {
                    subsonicApi.star(url = url, auth = auth, id = songId)
                } else {
                    subsonicApi.unstar(url = url, auth = auth, id = songId)
                }
                if (!envelope.response.isOk) {
                    throw IllegalStateException(envelope.response.error?.message ?: "Erro ao atualizar favorito.")
                }
                songDao.updateStarred(songId = songId, isStarred = newStarred)
                newStarred
            }
        }

    override suspend fun scrobble(songId: String, submission: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val config = userPreferencesStore.serverConfig.first()
                ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

            if (config.isDemoMode) {
                return@withContext Result.success(Unit)
            }

            runCatching {
                val envelope = subsonicApi.scrobble(
                    url = SubsonicAuth.endpointUrl(config.baseUrl, "scrobble"),
                    auth = SubsonicAuth.buildAuthQueryMap(config),
                    id = songId,
                    submission = submission
                )
                if (!envelope.response.isOk) {
                    throw IllegalStateException(envelope.response.error?.message ?: "Erro ao registrar reprodução.")
                }
            }
        }

    private suspend fun fetchAlbumList(config: ServerConfig, type: String, size: Int): List<AlbumDto> {
        val envelope = subsonicApi.getAlbumList2(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getAlbumList2"),
            auth = SubsonicAuth.buildAuthQueryMap(config),
            type = type,
            size = size
        )
        if (!envelope.response.isOk) {
            throw IllegalStateException(envelope.response.error?.message ?: "Erro ao buscar álbuns.")
        }
        return envelope.response.albumList2?.album.orEmpty()
    }

    private suspend fun fetchArtists(config: ServerConfig): List<Artist> {
        val envelope = subsonicApi.getArtists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getArtists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw IllegalStateException(envelope.response.error?.message ?: "Erro ao buscar artistas.")
        }
        return envelope.response.artists?.index.orEmpty()
            .flatMap { it.artist }
            .map { it.toDomain() }
    }

    private suspend fun fetchPlaylists(config: ServerConfig): List<Playlist> {
        val envelope = subsonicApi.getPlaylists(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getPlaylists"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw IllegalStateException(envelope.response.error?.message ?: "Erro ao buscar playlists.")
        }
        return envelope.response.playlists?.playlist.orEmpty().map { it.toDomain() }
    }

    private suspend fun fetchGenres(config: ServerConfig): List<Genre> {
        val envelope = subsonicApi.getGenres(
            url = SubsonicAuth.endpointUrl(config.baseUrl, "getGenres"),
            auth = SubsonicAuth.buildAuthQueryMap(config)
        )
        if (!envelope.response.isOk) {
            throw IllegalStateException(envelope.response.error?.message ?: "Erro ao buscar gêneros.")
        }
        return envelope.response.genres?.genre.orEmpty()
            .filter { it.value.isNotBlank() }
            .map { it.toDomain() }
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
}
