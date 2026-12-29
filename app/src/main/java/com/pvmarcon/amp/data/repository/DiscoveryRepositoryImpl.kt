package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.prefs.DiscoveryPreferencesStore
import com.pvmarcon.amp.data.remote.discovery.DeezerAlbumDto
import com.pvmarcon.amp.data.remote.discovery.DeezerApi
import com.pvmarcon.amp.data.remote.discovery.DeezerArtistDto
import com.pvmarcon.amp.data.remote.discovery.LastFmApi
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.DiscoveryIntegrationsConfig
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.domain.model.SlskdConfig
import com.pvmarcon.amp.domain.repository.DiscoveryRepository
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiscoveryRepositoryImpl internal constructor(
    private val integrationsConfigFlow: StateFlow<DiscoveryIntegrationsConfig>,
    private val onUpdateSlskdConfig: (SlskdConfig) -> Unit,
    private val onUpdateLastFmApiKey: (String) -> Unit,
    private val deezerApi: DeezerApi,
    private val lastFmApi: LastFmApi,
    private val albumsProvider: suspend () -> List<Album>,
    private val artistsProvider: suspend () -> List<Artist>,
    private val isDemoModeProvider: suspend () -> Boolean,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : DiscoveryRepository {

    @Inject
    constructor(
        preferencesStore: DiscoveryPreferencesStore,
        deezerApi: DeezerApi,
        lastFmApi: LastFmApi,
        libraryRepository: LibraryRepository,
        serverRepository: ServerRepository
    ) : this(
        integrationsConfigFlow = preferencesStore.config,
        onUpdateSlskdConfig = preferencesStore::updateSlskdConfig,
        onUpdateLastFmApiKey = preferencesStore::updateLastFmApiKey,
        deezerApi = deezerApi,
        lastFmApi = lastFmApi,
        albumsProvider = { libraryRepository.observeAlbums().first() },
        artistsProvider = { libraryRepository.observeArtists().first() },
        isDemoModeProvider = { serverRepository.serverConfig.first()?.isDemoMode == true }
    )

    private val refreshMutex = Mutex()
    private val recommendationsFlow = MutableStateFlow<List<ExternalRecommendation>>(emptyList())

    @Volatile
    private var lastFetchedAtMs: Long = 0L

    @Volatile
    private var lastFetchedDemoMode: Boolean? = null

    override val integrationsConfig: StateFlow<DiscoveryIntegrationsConfig> = integrationsConfigFlow

    override fun observeRecommendations(): Flow<List<ExternalRecommendation>> =
        recommendationsFlow.asStateFlow()

    override suspend fun updateSlskdConfig(config: SlskdConfig) {
        onUpdateSlskdConfig(config)
    }

    override suspend fun updateLastFmApiKey(apiKey: String) {
        val previousKey = integrationsConfigFlow.value.lastFmApiKey
        onUpdateLastFmApiKey(apiKey)
        if (previousKey != apiKey.trim()) {
            lastFetchedAtMs = 0L
        }
    }

    override suspend fun refreshRecommendations(force: Boolean): Result<List<ExternalRecommendation>> =
        withContext(ioDispatcher) {
            refreshMutex.withLock {
                val isDemoMode = runCatchingNonCancellation { isDemoModeProvider() }.getOrDefault(false)
                val now = clockMs()
                val cached = recommendationsFlow.value
                if (!force &&
                    lastFetchedDemoMode == isDemoMode &&
                    cached.isNotEmpty() &&
                    (now - lastFetchedAtMs) < CACHE_TTL_MS
                ) {
                    return@withLock Result.success(cached)
                }

                if (isDemoMode) {
                    val demoItems = buildDemoRecommendations()
                    recommendationsFlow.value = demoItems
                    lastFetchedAtMs = clockMs()
                    lastFetchedDemoMode = true
                    return@withLock Result.success(demoItems)
                }

                runCatchingNonCancellation {
                    val localAlbums = runCatchingNonCancellation { albumsProvider() }
                        .getOrDefault(emptyList())
                    val localArtists = runCatchingNonCancellation { artistsProvider() }
                        .getOrDefault(emptyList())

                    val seedArtists = selectSeedArtists(localArtists, localAlbums)
                    if (seedArtists.isEmpty()) {
                        recommendationsFlow.value = emptyList()
                        lastFetchedAtMs = clockMs()
                        lastFetchedDemoMode = false
                        return@runCatchingNonCancellation emptyList()
                    }

                    val localAlbumIndex = buildLocalAlbumIndex(localAlbums)
                    val seenRecommendations = LinkedHashSet<Pair<String, String>>()
                    val processedArtists = HashSet<String>()
                    val collected = mutableListOf<ExternalRecommendation>()
                    val lastFmApiKey = integrationsConfigFlow.value.lastFmApiKey.trim()

                    for (seedArtist in seedArtists) {
                        fetchDeezerRecommendationsForSeed(
                            seedArtist = seedArtist,
                            localAlbumIndex = localAlbumIndex,
                            processedArtists = processedArtists,
                            seenRecommendations = seenRecommendations,
                            out = collected
                        )

                        if (lastFmApiKey.isNotBlank()) {
                            fetchLastFmRecommendationsForSeed(
                                seedArtist = seedArtist,
                                apiKey = lastFmApiKey,
                                localAlbumIndex = localAlbumIndex,
                                processedArtists = processedArtists,
                                seenRecommendations = seenRecommendations,
                                out = collected
                            )
                        }
                    }

                    val prioritized = collected
                        .sortedBy { it.inLibrary }
                        .take(MAX_RECOMMENDATIONS)

                    recommendationsFlow.value = prioritized
                    lastFetchedAtMs = clockMs()
                    lastFetchedDemoMode = false
                    prioritized
                }
            }
        }

    private suspend fun fetchDeezerRecommendationsForSeed(
        seedArtist: String,
        localAlbumIndex: Map<Pair<String, String>, Album>,
        processedArtists: MutableSet<String>,
        seenRecommendations: MutableSet<Pair<String, String>>,
        out: MutableList<ExternalRecommendation>
    ) {
        val searchResponse = runCatchingNonCancellation {
            deezerApi.searchArtist(query = seedArtist, limit = 3)
        }.getOrNull() ?: return

        val matchedSeed = pickBestArtistMatch(seedArtist, searchResponse.data) ?: return

        val relatedResponse = runCatchingNonCancellation {
            deezerApi.getRelatedArtists(artistId = matchedSeed.id, limit = 8)
        }.getOrNull() ?: return

        var addedArtists = 0
        for (related in relatedResponse.data) {
            if (addedArtists >= MAX_RELATED_PER_SEED) break
            if (related.id <= 0L || related.name.isBlank()) continue
            val normalizedArtist = normalizeKey(related.name)
            if (normalizedArtist.isBlank() || !processedArtists.add(normalizedArtist)) continue

            val albums = fetchPreferredAlbumsForDeezerArtist(related.id)
            if (albums.isEmpty()) continue
            addedArtists++

            for (album in albums.take(MAX_ALBUMS_PER_ARTIST)) {
                appendRecommendationIfUnique(
                    id = "deezer:${album.id}",
                    artistName = related.name.trim(),
                    albumTitle = album.title.trim(),
                    coverArtUrl = album.bestCoverUrl,
                    source = SOURCE_DEEZER,
                    reason = "Semelhante a $seedArtist",
                    year = album.releaseYear,
                    localAlbumIndex = localAlbumIndex,
                    seenRecommendations = seenRecommendations,
                    out = out
                )
            }
        }
    }

    private suspend fun fetchLastFmRecommendationsForSeed(
        seedArtist: String,
        apiKey: String,
        localAlbumIndex: Map<Pair<String, String>, Album>,
        processedArtists: MutableSet<String>,
        seenRecommendations: MutableSet<Pair<String, String>>,
        out: MutableList<ExternalRecommendation>
    ) {
        val similarResponse = runCatchingNonCancellation {
            lastFmApi.getSimilarArtists(
                artist = seedArtist,
                apiKey = apiKey,
                limit = 8
            )
        }.getOrNull() ?: return

        val similarArtists = similarResponse.similarArtists?.artist.orEmpty()
        var addedArtists = 0
        for (similar in similarArtists) {
            if (addedArtists >= MAX_LASTFM_SIMILAR_PER_SEED) break
            val candidateName = similar.name.trim()
            if (candidateName.isBlank()) continue
            val normalizedArtist = normalizeKey(candidateName)
            if (normalizedArtist.isBlank() || !processedArtists.add(normalizedArtist)) continue

            val deezerSearch = runCatchingNonCancellation {
                deezerApi.searchArtist(query = candidateName, limit = 2)
            }.getOrNull() ?: continue
            val matchedArtist = pickBestArtistMatch(candidateName, deezerSearch.data) ?: continue

            val albums = fetchPreferredAlbumsForDeezerArtist(matchedArtist.id)
            if (albums.isEmpty()) continue
            addedArtists++

            val resolvedArtistName = matchedArtist.name.ifBlank { candidateName }.trim()
            for (album in albums.take(MAX_ALBUMS_PER_ARTIST)) {
                appendRecommendationIfUnique(
                    id = "lastfm:${album.id}",
                    artistName = resolvedArtistName,
                    albumTitle = album.title.trim(),
                    coverArtUrl = album.bestCoverUrl,
                    source = SOURCE_LASTFM,
                    reason = "Via Last.fm · semelhante a $seedArtist",
                    year = album.releaseYear,
                    localAlbumIndex = localAlbumIndex,
                    seenRecommendations = seenRecommendations,
                    out = out
                )
            }
        }
    }

    private suspend fun fetchPreferredAlbumsForDeezerArtist(artistId: Long): List<DeezerAlbumDto> {
        val response = runCatchingNonCancellation {
            deezerApi.getArtistAlbums(artistId = artistId, limit = 4)
        }.getOrNull() ?: return emptyList()

        val valid = response.data.filter { it.id > 0L && it.title.isNotBlank() }
        if (valid.isEmpty()) return emptyList()

        val fullAlbums = valid.filter {
            it.recordType.isNullOrBlank() || it.recordType.equals("album", ignoreCase = true)
        }
        return fullAlbums.ifEmpty { valid }
    }

    private fun appendRecommendationIfUnique(
        id: String,
        artistName: String,
        albumTitle: String,
        coverArtUrl: String?,
        source: String,
        reason: String,
        year: Int?,
        localAlbumIndex: Map<Pair<String, String>, Album>,
        seenRecommendations: MutableSet<Pair<String, String>>,
        out: MutableList<ExternalRecommendation>
    ) {
        val key = normalizeKey(artistName) to normalizeKey(albumTitle)
        if (key.first.isBlank() || key.second.isBlank()) return
        if (!seenRecommendations.add(key)) return

        val localMatch = localAlbumIndex[key]
        out.add(
            ExternalRecommendation(
                id = id,
                artistName = artistName,
                albumTitle = albumTitle,
                coverArtUrl = coverArtUrl,
                source = source,
                reason = reason,
                year = year,
                inLibrary = localMatch != null,
                localAlbumId = localMatch?.id
            )
        )
    }

    private fun selectSeedArtists(
        artists: List<Artist>,
        albums: List<Album>
    ): List<String> {
        val seeds = LinkedHashMap<String, String>()

        artists
            .filter { isValidSeedArtistName(it.name) }
            .sortedWith(compareByDescending<Artist> { it.albumCount }.thenBy { it.name.lowercase() })
            .forEach { artist ->
                if (seeds.size < MAX_SEED_ARTISTS) {
                    val normalized = normalizeKey(artist.name)
                    if (normalized.isNotBlank()) {
                        seeds.putIfAbsent(normalized, artist.name.trim())
                    }
                }
            }

        if (seeds.size < MAX_SEED_ARTISTS && albums.isNotEmpty()) {
            albums
                .filter { isValidSeedArtistName(it.artist) }
                .groupBy { normalizeKey(it.artist) }
                .entries
                .filter { it.key.isNotBlank() }
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<Album>>> { it.value.size }
                        .thenBy { it.key }
                )
                .forEach { (normalized, groupedAlbums) ->
                    if (seeds.size < MAX_SEED_ARTISTS) {
                        seeds.putIfAbsent(normalized, groupedAlbums.first().artist.trim())
                    }
                }
        }

        return seeds.values.toList()
    }

    private fun isValidSeedArtistName(name: String): Boolean {
        val normalized = normalizeKey(name)
        return normalized.isNotBlank() && normalized !in IGNORED_ARTIST_NAMES
    }

    private fun pickBestArtistMatch(
        query: String,
        candidates: List<DeezerArtistDto>
    ): DeezerArtistDto? {
        val valid = candidates.filter { it.id > 0L && it.name.isNotBlank() }
        if (valid.isEmpty()) return null
        val normalizedQuery = normalizeKey(query)
        return valid.firstOrNull { normalizeKey(it.name) == normalizedQuery } ?: valid.first()
    }

    private fun buildLocalAlbumIndex(albums: List<Album>): Map<Pair<String, String>, Album> {
        val index = HashMap<Pair<String, String>, Album>(albums.size)
        for (album in albums) {
            val key = normalizeKey(album.artist) to normalizeKey(album.title)
            if (key.first.isNotBlank() && key.second.isNotBlank()) {
                index.putIfAbsent(key, album)
            }
        }
        return index
    }

    private fun normalizeKey(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
            .replace(NON_ALNUM_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun buildDemoRecommendations(): List<ExternalRecommendation> = listOf(
        ExternalRecommendation(
            id = "demo:rec-1",
            artistName = "Justice",
            albumTitle = "Cross",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Semelhante a Daft Punk na sua biblioteca",
            year = 2007,
            inLibrary = false,
            localAlbumId = null
        ),
        ExternalRecommendation(
            id = "demo:rec-2",
            artistName = "Air",
            albumTitle = "Moon Safari",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Semelhante a Daft Punk na sua biblioteca",
            year = 1998,
            inLibrary = false,
            localAlbumId = null
        ),
        ExternalRecommendation(
            id = "demo:rec-3",
            artistName = "Khruangbin",
            albumTitle = "Con Todo El Mundo",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Descoberta instrumental groove & psicodélica",
            year = 2018,
            inLibrary = false,
            localAlbumId = null
        ),
        ExternalRecommendation(
            id = "demo:rec-4",
            artistName = "Floating Points",
            albumTitle = "Crush",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Eletrônica orgânica recomendada para você",
            year = 2019,
            inLibrary = false,
            localAlbumId = null
        ),
        ExternalRecommendation(
            id = "demo:rec-5",
            artistName = "Nujabes",
            albumTitle = "Modal Soul",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Jazz-hop clássico fora da sua coleção",
            year = 2005,
            inLibrary = false,
            localAlbumId = null
        ),
        ExternalRecommendation(
            id = "demo:rec-6",
            artistName = "Parcels",
            albumTitle = "Day/Night",
            coverArtUrl = null,
            source = SOURCE_DEMO,
            reason = "Nu-disco e funk com a mesma energia",
            year = 2021,
            inLibrary = true,
            localAlbumId = "demo-album-parcels"
        )
    )

    private inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    companion object {
        const val SOURCE_DEEZER = "Deezer"
        const val SOURCE_LASTFM = "Last.fm"
        const val SOURCE_DEMO = "Demo"

        internal const val CACHE_TTL_MS: Long = 30L * 60L * 1000L
        private const val MAX_SEED_ARTISTS = 3
        private const val MAX_RELATED_PER_SEED = 4
        private const val MAX_LASTFM_SIMILAR_PER_SEED = 3
        private const val MAX_ALBUMS_PER_ARTIST = 2
        private const val MAX_RECOMMENDATIONS = 24

        private val IGNORED_ARTIST_NAMES = setOf(
            "unknown",
            "unknown artist",
            "various artists",
            "artista desconhecido",
            "varios artistas"
        )
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val NON_ALNUM_REGEX = Regex("[^\\p{Alnum}\\s]")
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
