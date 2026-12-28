package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.demo.DemoCatalog
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.SubsonicApi
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.data.remote.subsonic.toSyncedLyrics
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.repository.LyricsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore,
    private val subsonicApi: SubsonicApi
) : LyricsRepository {

    override suspend fun getLyrics(song: Song): Result<SyncedLyrics?> = withContext(Dispatchers.IO) {
        val config = userPreferencesStore.serverConfig.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            return@withContext Result.success(DemoCatalog.getLyrics(song.id))
        }

        runCatching {
            val envelope = subsonicApi.getLyricsBySongId(
                url = SubsonicAuth.endpointUrl(config.baseUrl, "getLyricsBySongId"),
                auth = SubsonicAuth.buildAuthQueryMap(config),
                id = song.id
            )
            val response = envelope.response
            if (!response.isOk) {
                throw IllegalStateException(response.error?.message ?: "Erro ao buscar letras.")
            }
            response.toSyncedLyrics(song.id)
        }
    }
}
