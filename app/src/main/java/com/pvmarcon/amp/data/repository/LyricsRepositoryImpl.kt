package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.demo.DemoCatalog
import com.pvmarcon.amp.data.local.db.LyricsDao
import com.pvmarcon.amp.data.local.db.LyricsEntity
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.data.remote.subsonic.toSyncedLyrics
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.repository.LyricsRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore,
    private val subsonicApi: SubsonicApi,
    private val lyricsDao: LyricsDao,
    private val serverRepository: ServerRepository,
    private val json: Json
) : LyricsRepository {

    override suspend fun getLyrics(song: Song): Result<SyncedLyrics?> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            return@withContext Result.success(DemoCatalog.getLyrics(song.id))
        }

        val settings = userPreferencesStore.streamQualitySettings.first()
        if (settings.offlineOnlyMode) {
            return@withContext Result.success(loadCachedLyrics(song.id))
        }

        val remoteResult = try {
            val activeBaseUrl = serverRepository.resolveActiveBaseUrl() ?: config.baseUrl
            val envelope = subsonicApi.getLyricsBySongId(
                url = SubsonicAuth.endpointUrl(activeBaseUrl, "getLyricsBySongId"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = song.id
            )
            val response = envelope.response
            if (!response.isOk) {
                throw IllegalStateException(response.error?.message ?: "Erro ao buscar letras.")
            }
            val synced = response.toSyncedLyrics(song.id)
            if (synced != null && synced.lines.isNotEmpty()) {
                cacheLyrics(synced)
            }
            Result.success(synced)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }

        if (remoteResult.isSuccess) {
            val remoteLyrics = remoteResult.getOrNull()
            if (remoteLyrics != null) {
                return@withContext remoteResult
            }
            val cached = loadCachedLyrics(song.id)
            return@withContext Result.success(cached)
        }

        val cached = loadCachedLyrics(song.id)
        if (cached != null) {
            Result.success(cached)
        } else {
            remoteResult
        }
    }

    private suspend fun cacheLyrics(lyrics: SyncedLyrics) {
        val serialized = json.encodeToString(
            lyrics.lines.map { CachedLyricsLine(timeMs = it.timeMs, text = it.text) }
        )
        lyricsDao.upsert(
            LyricsEntity(
                songId = lyrics.songId,
                isSynced = lyrics.isSynced,
                rawLinesJson = serialized,
                source = lyrics.source,
                cachedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun loadCachedLyrics(songId: String): SyncedLyrics? {
        val entity = lyricsDao.getBySongId(songId) ?: return null
        val lines = runCatching {
            json.decodeFromString<List<CachedLyricsLine>>(entity.rawLinesJson)
                .map { LyricsLine(timeMs = it.timeMs, text = it.text) }
        }.getOrNull() ?: return null

        if (lines.isEmpty()) return null
        return SyncedLyrics(
            songId = entity.songId,
            isSynced = entity.isSynced,
            lines = lines,
            source = entity.source
        )
    }

    @Serializable
    private data class CachedLyricsLine(
        val timeMs: Long,
        val text: String
    )
}
