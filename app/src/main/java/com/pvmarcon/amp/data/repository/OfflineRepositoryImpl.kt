package com.pvmarcon.amp.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType as WorkNetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.pvmarcon.amp.data.demo.DemoCatalog
import com.pvmarcon.amp.data.local.db.SongDao
import com.pvmarcon.amp.data.local.db.toDomain
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.offline.OfflineDownloadWorker
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.StorageStats
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class OfflineRepositoryImpl internal constructor(
    private val serverConfigFlow: Flow<ServerConfig?>,
    private val streamQualityFlow: Flow<StreamQualitySettings>,
    private val songDao: SongDao,
    private val libraryRepository: LibraryRepository,
    private val offlineDir: File,
    private val streamCacheDir: File,
    private val enqueueWork: (songIds: List<String>, wifiOnly: Boolean) -> Unit,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : OfflineRepository {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        userPreferencesStore: UserPreferencesStore,
        songDao: SongDao,
        libraryRepository: LibraryRepository
    ) : this(
        serverConfigFlow = userPreferencesStore.serverConfig,
        streamQualityFlow = userPreferencesStore.streamQualitySettings,
        songDao = songDao,
        libraryRepository = libraryRepository,
        offlineDir = File(context.filesDir, OfflineDownloadWorker.OFFLINE_DIR_NAME),
        streamCacheDir = File(context.cacheDir, STREAM_CACHE_DIR_NAME),
        enqueueWork = { songIds, wifiOnly ->
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (wifiOnly) WorkNetworkType.UNMETERED else WorkNetworkType.CONNECTED
                )
                .build()

            val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
                .setInputData(workDataOf(OfflineDownloadWorker.KEY_SONG_IDS to songIds.toTypedArray()))
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                OFFLINE_DOWNLOAD_WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        },
        ioDispatcher = Dispatchers.IO
    )

    private val demoDownloadedIds = MutableStateFlow<Set<String>>(emptySet())
    private val storageRefreshTick = MutableStateFlow(0L)

    override fun observeDownloadStatus(songId: String): Flow<DownloadStatus> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoDownloadedIds.map { ids ->
                    if (songId in ids) DownloadStatus.DOWNLOADED else DownloadStatus.NOT_DOWNLOADED
                }
            } else {
                songDao.observeDownloadStatus(songId).map { raw ->
                    raw?.let { runCatching { DownloadStatus.valueOf(it) }.getOrNull() }
                        ?: DownloadStatus.NOT_DOWNLOADED
                }
            }
        }
    }

    override fun observeDownloadedSongs(): Flow<List<Song>> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                demoDownloadedIds.map { ids ->
                    DemoCatalog.songs
                        .filter { it.id in ids }
                        .map { song ->
                            song.copy(
                                downloadStatus = DownloadStatus.DOWNLOADED,
                                localPath = "demo://offline/${song.id}"
                            )
                        }
                }
            } else {
                songDao.observeDownloaded().map { entities ->
                    entities.map { it.toDomain() }
                }
            }
        }
    }

    override fun observeStorageStats(): Flow<StorageStats> {
        return serverConfigFlow.flatMapLatest { config ->
            if (config?.isDemoMode == true) {
                combine(demoDownloadedIds, storageRefreshTick) { ids, _ ->
                    withContext(ioDispatcher) {
                        StorageStats(
                            downloadedBytes = ids.size * DEMO_ESTIMATED_BYTES_PER_SONG,
                            downloadedCount = ids.size,
                            streamCacheBytes = calculateDirectoryBytes(streamCacheDir)
                        )
                    }
                }
            } else {
                combine(songDao.observeDownloaded(), storageRefreshTick) { downloaded, _ ->
                    withContext(ioDispatcher) {
                        StorageStats(
                            downloadedBytes = calculateDirectoryBytes(offlineDir),
                            downloadedCount = downloaded.size,
                            streamCacheBytes = calculateDirectoryBytes(streamCacheDir)
                        )
                    }
                }
            }
        }
    }

    override suspend fun requestDownload(songIds: List<String>): Result<Unit> = withContext(ioDispatcher) {
        val cleanIds = songIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            return@withContext Result.success(Unit)
        }

        val config = serverConfigFlow.first()
            ?: return@withContext Result.failure(IllegalStateException("Servidor não configurado."))

        if (config.isDemoMode) {
            demoDownloadedIds.update { current -> current + cleanIds }
            refreshStorage()
            return@withContext Result.success(Unit)
        }

        runCatchingNonCancellation {
            cleanIds.forEach { songId ->
                songDao.updateDownloadState(
                    songId = songId,
                    status = DownloadStatus.QUEUED.name,
                    localPath = null,
                    downloadedAt = null
                )
            }
            val settings = streamQualityFlow.first()
            enqueueWork(cleanIds, settings.downloadWifiOnly)
            refreshStorage()
        }
    }

    override suspend fun downloadAlbum(albumId: String): Result<Unit> = withContext(ioDispatcher) {
        val detailResult = libraryRepository.getAlbumDetail(albumId)
        val songIds = detailResult.getOrNull()?.songs?.map { it.id }.orEmpty()
            .ifEmpty { songDao.getByAlbumId(albumId).map { it.id } }

        if (songIds.isEmpty()) {
            return@withContext detailResult.exceptionOrNull()?.let { Result.failure(it) }
                ?: Result.failure(NoSuchElementException("Nenhuma faixa encontrada neste álbum."))
        }
        requestDownload(songIds)
    }

    override suspend fun downloadPlaylist(playlistId: String): Result<Unit> = withContext(ioDispatcher) {
        val detailResult = libraryRepository.getPlaylistDetail(playlistId)
        val songIds = detailResult.getOrNull()?.songs?.map { it.id }.orEmpty()

        if (songIds.isEmpty()) {
            return@withContext detailResult.exceptionOrNull()?.let { Result.failure(it) }
                ?: Result.failure(NoSuchElementException("Nenhuma faixa encontrada nesta playlist."))
        }
        requestDownload(songIds)
    }

    override suspend fun removeDownload(songIds: List<String>): Result<Unit> = withContext(ioDispatcher) {
        val cleanIds = songIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            return@withContext Result.success(Unit)
        }

        val config = serverConfigFlow.first()
        if (config?.isDemoMode == true) {
            demoDownloadedIds.update { current -> current - cleanIds.toSet() }
            refreshStorage()
            return@withContext Result.success(Unit)
        }

        runCatchingNonCancellation {
            cleanIds.forEach { songId ->
                songDao.getById(songId)?.localPath?.let { path ->
                    runCatching { File(path).delete() }
                }
                if (offlineDir.exists()) {
                    offlineDir.listFiles()
                        ?.filter { file -> file.name.startsWith("$songId.") }
                        ?.forEach { file -> runCatching { file.delete() } }
                }
                songDao.updateDownloadState(
                    songId = songId,
                    status = DownloadStatus.NOT_DOWNLOADED.name,
                    localPath = null,
                    downloadedAt = null
                )
            }
            refreshStorage()
        }
    }

    override suspend fun clearAllDownloads(): Result<Unit> = withContext(ioDispatcher) {
        val config = serverConfigFlow.first()
        if (config?.isDemoMode == true) {
            demoDownloadedIds.value = emptySet()
            refreshStorage()
            return@withContext Result.success(Unit)
        }

        runCatchingNonCancellation {
            deleteDirectoryContents(offlineDir)
            songDao.clearAllDownloads()
            refreshStorage()
        }
    }

    override suspend fun clearStreamCache(): Result<Unit> = withContext(ioDispatcher) {
        runCatchingNonCancellation {
            deleteDirectoryContents(streamCacheDir)
            refreshStorage()
        }
    }

    private fun refreshStorage() {
        storageRefreshTick.update { it + 1L }
    }

    private fun calculateDirectoryBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private fun deleteDirectoryContents(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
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

    companion object {
        const val STREAM_CACHE_DIR_NAME = "media_cache"
        private const val OFFLINE_DOWNLOAD_WORK_NAME = "amp_offline_downloads"
        private const val DEMO_ESTIMATED_BYTES_PER_SONG = 6_400_000L
    }
}
