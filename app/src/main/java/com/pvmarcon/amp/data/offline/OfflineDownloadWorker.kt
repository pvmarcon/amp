package com.pvmarcon.amp.data.offline

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.pvmarcon.amp.data.local.db.SongDao
import com.pvmarcon.amp.data.local.db.toDomain
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LyricsRepository
import com.pvmarcon.amp.domain.repository.ServerRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

@HiltWorker
class OfflineDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val okHttpClient: OkHttpClient,
    private val userPreferencesStore: UserPreferencesStore,
    private val serverRepository: ServerRepository,
    private val songDao: SongDao,
    private val lyricsRepository: LyricsRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val songIds = inputData.getStringArray(KEY_SONG_IDS)
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()

        if (songIds.isEmpty()) {
            return@withContext Result.success()
        }

        val config = userPreferencesStore.serverConfig.first()
        if (config == null || config.isDemoMode) {
            return@withContext Result.success()
        }

        val settings = userPreferencesStore.streamQualitySettings.first()
        val activeBaseUrl = serverRepository.resolveActiveBaseUrl() ?: config.baseUrl
        val effectiveConfig = config.copy(baseUrl = activeBaseUrl)

        ensureNotificationChannel()
        runCatching {
            setForeground(createForegroundInfo(current = 1, total = songIds.size))
        }

        val offlineDir = File(applicationContext.filesDir, OFFLINE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

        var failedCount = 0

        songIds.forEachIndexed { index, songId ->
            runCatching {
                setForeground(createForegroundInfo(current = index + 1, total = songIds.size))
            }

            songDao.updateDownloadState(
                songId = songId,
                status = DownloadStatus.DOWNLOADING.name,
                localPath = null,
                downloadedAt = null
            )

            val songEntity = songDao.getById(songId)
            val ext = resolveExtension(
                profileFormat = settings.downloadProfile.format,
                isOriginal = settings.downloadProfile.isOriginal,
                songFormat = songEntity?.format
            )
            val targetFile = File(offlineDir, "$songId.$ext")
            val tempFile = File(offlineDir, "$songId.$ext.part")

            try {
                val streamUrl = SubsonicAuth.buildStreamUrl(
                    config = effectiveConfig,
                    songId = songId,
                    profile = settings.downloadProfile
                )
                val request = Request.Builder()
                    .url(streamUrl)
                    .get()
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Falha HTTP ${response.code} ao baixar faixa.")
                    }
                    val body = response.body ?: throw IOException("Resposta de áudio vazia.")
                    tempFile.outputStream().use { output ->
                        body.byteStream().use { input ->
                            input.copyTo(output, bufferSize = COPY_BUFFER_SIZE)
                        }
                    }
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                songDao.updateDownloadState(
                    songId = songId,
                    status = DownloadStatus.DOWNLOADED.name,
                    localPath = targetFile.absolutePath,
                    downloadedAt = System.currentTimeMillis()
                )

                // Cache synced lyrics offline alongside the downloaded audio
                val songForLyrics = songEntity?.toDomain() ?: Song(
                    id = songId,
                    title = "",
                    artist = "",
                    artistId = null,
                    album = "",
                    albumId = null,
                    trackNumber = null,
                    durationSeconds = 0,
                    year = null,
                    genre = null,
                    coverArtId = null
                )
                runCatching {
                    lyricsRepository.getLyrics(songForLyrics)
                }
            } catch (ce: CancellationException) {
                tempFile.delete()
                songDao.updateDownloadState(
                    songId = songId,
                    status = DownloadStatus.NOT_DOWNLOADED.name,
                    localPath = null,
                    downloadedAt = null
                )
                throw ce
            } catch (_: Throwable) {
                tempFile.delete()
                failedCount++
                songDao.updateDownloadState(
                    songId = songId,
                    status = DownloadStatus.FAILED.name,
                    localPath = null,
                    downloadedAt = null
                )
            }
        }

        if (failedCount == songIds.size) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private fun resolveExtension(
        profileFormat: String,
        isOriginal: Boolean,
        songFormat: String?
    ): String {
        val candidate = if (!isOriginal && profileFormat.isNotBlank()) {
            profileFormat
        } else {
            songFormat?.takeIf { it.isNotBlank() && !it.equals("AUDIO", ignoreCase = true) }
                ?: "audio"
        }
        return candidate.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "audio" }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progresso de downloads offline do amp"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(current: Int, total: Int): ForegroundInfo {
        val title = "Downloads offline"
        val contentText = "Baixando $current de $total..."
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setProgress(total, current, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_SONG_IDS = "song_ids"
        const val OFFLINE_DIR_NAME = "offline"
        private const val CHANNEL_ID = "amp_downloads"
        private const val CHANNEL_NAME = "Downloads offline"
        private const val NOTIFICATION_ID = 4102
        private const val COPY_BUFFER_SIZE = 16 * 1024
    }
}
