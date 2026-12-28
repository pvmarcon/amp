package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.demo.DemoCatalog
import com.pvmarcon.amp.data.local.db.LyricsDao
import com.pvmarcon.amp.data.local.db.LyricsEntity
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.lyrics.LrcLibApi
import com.pvmarcon.amp.data.remote.lyrics.LrcLibTrackDto
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.data.remote.subsonic.toSyncedLyrics
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.parser.LrcParser
import com.pvmarcon.amp.domain.repository.LyricsRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class LyricsRepositoryImpl internal constructor(
    private val configProvider: suspend () -> ServerConfig?,
    private val offlineOnlyProvider: suspend () -> Boolean,
    private val activeBaseUrlProvider: suspend (ServerConfig) -> String,
    private val subsonicApi: SubsonicApi,
    private val lrcLibApi: LrcLibApi,
    private val lyricsDao: LyricsDao,
    private val json: Json,
    private val clockMs: () -> Long = System::currentTimeMillis
) : LyricsRepository {

    @Inject
    constructor(
        userPreferencesStore: UserPreferencesStore,
        subsonicApi: SubsonicApi,
        lrcLibApi: LrcLibApi,
        lyricsDao: LyricsDao,
        serverRepository: ServerRepository,
        json: Json
    ) : this(
        configProvider = { userPreferencesStore.serverConfig.first() },
        offlineOnlyProvider = { userPreferencesStore.streamQualitySettings.first().offlineOnlyMode },
        activeBaseUrlProvider = { config -> serverRepository.resolveActiveBaseUrl() ?: config.baseUrl },
        subsonicApi = subsonicApi,
        lrcLibApi = lrcLibApi,
        lyricsDao = lyricsDao,
        json = json,
        clockMs = System::currentTimeMillis
    )

    override suspend fun getLyrics(song: Song): Result<SyncedLyrics?> = withContext(Dispatchers.IO) {
        val config = configProvider()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            return@withContext Result.success(DemoCatalog.getLyrics(song.id))
        }

        val now = clockMs()
        when (val cached = lookupCache(song.id, now)) {
            is CacheLookupResult.Hit -> return@withContext Result.success(cached.lyrics)
            CacheLookupResult.NegativeHit -> return@withContext Result.success(null)
            CacheLookupResult.Miss -> Unit
        }

        if (offlineOnlyProvider()) {
            return@withContext Result.success(null)
        }

        val navidromeResult = fetchFromNavidrome(config, song)
        if (navidromeResult is RemoteLookupResult.Found) {
            cacheLyrics(navidromeResult.lyrics, clockMs())
            return@withContext Result.success(navidromeResult.lyrics)
        }

        val lrcLibResult = fetchFromLrcLib(song)
        when (lrcLibResult) {
            is RemoteLookupResult.Found -> {
                cacheLyrics(lrcLibResult.lyrics, clockMs())
                Result.success(lrcLibResult.lyrics)
            }
            RemoteLookupResult.NotFound -> {
                if (navidromeResult is RemoteLookupResult.NotFound) {
                    cacheNegativeResult(song.id, clockMs())
                }
                Result.success(null)
            }
            is RemoteLookupResult.Error -> {
                if (navidromeResult is RemoteLookupResult.Error) {
                    Result.failure(lrcLibResult.cause)
                } else {
                    Result.success(null)
                }
            }
        }
    }

    private suspend fun fetchFromNavidrome(
        config: ServerConfig,
        song: Song
    ): RemoteLookupResult {
        return try {
            val activeBaseUrl = activeBaseUrlProvider(config)
            val envelope = subsonicApi.getLyricsBySongId(
                url = SubsonicAuth.endpointUrl(activeBaseUrl, "getLyricsBySongId"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = song.id
            )
            val response = envelope.response
            if (!response.isOk) {
                return if (response.error?.code == SUBSONIC_ERROR_NOT_FOUND) {
                    RemoteLookupResult.NotFound
                } else {
                    RemoteLookupResult.Error(
                        IllegalStateException(response.error?.message ?: "Erro ao buscar letras.")
                    )
                }
            }
            val synced = response.toSyncedLyrics(song.id)
            if (synced != null && synced.lines.isNotEmpty()) {
                RemoteLookupResult.Found(synced.copy(source = NAVIDROME_SOURCE))
            } else {
                RemoteLookupResult.NotFound
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (http: HttpException) {
            if (http.code() == HTTP_NOT_FOUND) {
                RemoteLookupResult.NotFound
            } else {
                RemoteLookupResult.Error(http)
            }
        } catch (t: Throwable) {
            RemoteLookupResult.Error(t)
        }
    }

    private suspend fun fetchFromLrcLib(song: Song): RemoteLookupResult {
        if (song.title.isBlank()) {
            return RemoteLookupResult.NotFound
        }

        return try {
            val getResponse = lrcLibApi.getLyrics(
                trackName = song.title,
                artistName = song.artist,
                albumName = song.album.takeIf { it.isNotBlank() },
                durationSeconds = song.durationSeconds.takeIf { it > 0 }
            )

            if (getResponse.isSuccessful) {
                val parsed = getResponse.body()?.let { parseLrcLibTrack(song.id, it) }
                if (parsed != null) {
                    return RemoteLookupResult.Found(parsed)
                }
            } else if (getResponse.code() != HTTP_NOT_FOUND) {
                return RemoteLookupResult.Error(
                    IllegalStateException("Erro HTTP ${getResponse.code()} ao consultar LRCLIB.")
                )
            }

            val searchResponse = lrcLibApi.searchLyrics(
                trackName = song.title,
                artistName = song.artist
            )

            if (searchResponse.isSuccessful) {
                val bestMatch = selectBestLrcLibMatch(
                    candidates = searchResponse.body().orEmpty(),
                    durationSeconds = song.durationSeconds
                )
                val parsed = bestMatch?.let { parseLrcLibTrack(song.id, it) }
                if (parsed != null) {
                    RemoteLookupResult.Found(parsed)
                } else {
                    RemoteLookupResult.NotFound
                }
            } else if (searchResponse.code() == HTTP_NOT_FOUND) {
                RemoteLookupResult.NotFound
            } else {
                RemoteLookupResult.Error(
                    IllegalStateException("Erro HTTP ${searchResponse.code()} ao pesquisar LRCLIB.")
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            RemoteLookupResult.Error(t)
        }
    }

    private fun selectBestLrcLibMatch(
        candidates: List<LrcLibTrackDto>,
        durationSeconds: Int
    ): LrcLibTrackDto? {
        val withSynced = candidates.filter { !it.syncedLyrics.isNullOrBlank() }
        if (withSynced.isNotEmpty()) {
            if (durationSeconds > 0) {
                val withinTolerance = withSynced.mapNotNull { candidate ->
                    val duration = candidate.duration ?: return@mapNotNull null
                    val diff = abs(duration - durationSeconds)
                    if (diff <= DURATION_MATCH_TOLERANCE_SECONDS) candidate to diff else null
                }
                withinTolerance.minByOrNull { it.second }?.first?.let { return it }
            }
            return withSynced.first()
        }
        return candidates.firstOrNull { !it.plainLyrics.isNullOrBlank() }
    }

    private fun parseLrcLibTrack(songId: String, track: LrcLibTrackDto): SyncedLyrics? {
        val rawLyrics = track.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: track.plainLyrics?.takeIf { it.isNotBlank() }
            ?: return null
        val parsed = LrcParser.parse(songId = songId, rawText = rawLyrics, source = LRCLIB_SOURCE)
        return parsed.takeIf { it.lines.isNotEmpty() }
    }

    private suspend fun cacheLyrics(lyrics: SyncedLyrics, nowMs: Long) {
        val serialized = json.encodeToString(
            lyrics.lines.map { CachedLyricsLine(timeMs = it.timeMs, text = it.text) }
        )
        lyricsDao.upsert(
            LyricsEntity(
                songId = lyrics.songId,
                isSynced = lyrics.isSynced,
                rawLinesJson = serialized,
                source = lyrics.source,
                cachedAt = nowMs
            )
        )
    }

    private suspend fun cacheNegativeResult(songId: String, nowMs: Long) {
        lyricsDao.upsert(
            LyricsEntity(
                songId = songId,
                isSynced = false,
                rawLinesJson = "[]",
                source = NEGATIVE_CACHE_SOURCE,
                cachedAt = nowMs
            )
        )
    }

    private suspend fun lookupCache(songId: String, nowMs: Long): CacheLookupResult {
        val entity = lyricsDao.getBySongId(songId) ?: return CacheLookupResult.Miss
        if (entity.source == NEGATIVE_CACHE_SOURCE) {
            return if (nowMs - entity.cachedAt < NEGATIVE_CACHE_TTL_MS) {
                CacheLookupResult.NegativeHit
            } else {
                CacheLookupResult.Miss
            }
        }

        val lines = try {
            json.decodeFromString<List<CachedLyricsLine>>(entity.rawLinesJson)
                .map { LyricsLine(timeMs = it.timeMs, text = it.text) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } ?: return CacheLookupResult.Miss

        if (lines.isEmpty()) return CacheLookupResult.Miss

        return CacheLookupResult.Hit(
            SyncedLyrics(
                songId = entity.songId,
                isSynced = entity.isSynced,
                lines = lines,
                source = entity.source
            )
        )
    }

    private sealed interface CacheLookupResult {
        data class Hit(val lyrics: SyncedLyrics) : CacheLookupResult
        data object NegativeHit : CacheLookupResult
        data object Miss : CacheLookupResult
    }

    private sealed interface RemoteLookupResult {
        data class Found(val lyrics: SyncedLyrics) : RemoteLookupResult
        data object NotFound : RemoteLookupResult
        data class Error(val cause: Throwable) : RemoteLookupResult
    }

    @Serializable
    private data class CachedLyricsLine(
        val timeMs: Long,
        val text: String
    )

    companion object {
        internal const val NAVIDROME_SOURCE = "Navidrome"
        internal const val LRCLIB_SOURCE = "LRCLIB"
        internal const val NEGATIVE_CACHE_SOURCE = "NONE"
        internal const val NEGATIVE_CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        private const val DURATION_MATCH_TOLERANCE_SECONDS = 10.0
        private const val HTTP_NOT_FOUND = 404
        private const val SUBSONIC_ERROR_NOT_FOUND = 70
    }
}
