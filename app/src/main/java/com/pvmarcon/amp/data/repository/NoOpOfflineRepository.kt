package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.repository.OfflineRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpOfflineRepository @Inject constructor() : OfflineRepository {

    override fun observeDownloadStatus(songId: String): Flow<DownloadStatus> {
        return flowOf(DownloadStatus.NOT_DOWNLOADED)
    }

    override suspend fun requestDownload(songIds: List<String>): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException("Downloads offline estarão disponíveis em uma versão futura.")
        )
    }

    override suspend fun removeDownload(songIds: List<String>): Result<Unit> {
        return Result.success(Unit)
    }
}
