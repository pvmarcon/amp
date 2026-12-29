package com.pvmarcon.amp.domain.repository

import com.pvmarcon.amp.domain.model.DiscoveryIntegrationsConfig
import com.pvmarcon.amp.domain.model.ExternalRecommendation
import com.pvmarcon.amp.domain.model.FeaturedAlbumPick
import com.pvmarcon.amp.domain.model.GeneratedMix
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdConfig
import com.pvmarcon.amp.domain.model.SlskdConnectionResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdTransferItem
import com.pvmarcon.amp.domain.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface TasteRepository {
    fun observeGeneratedMixes(): Flow<List<GeneratedMix>>
    fun observeFeaturedAlbum(): Flow<FeaturedAlbumPick?>
    suspend fun recordSongPlayed(song: Song, previousSongId: String? = null)
    suspend fun recordEarlySkip(song: Song)
    suspend fun recordSongStarred(song: Song, starred: Boolean)
}

interface DiscoveryRepository {
    val integrationsConfig: StateFlow<DiscoveryIntegrationsConfig>
    fun observeRecommendations(): Flow<List<ExternalRecommendation>>
    suspend fun refreshRecommendations(force: Boolean = false): Result<List<ExternalRecommendation>>
    suspend fun updateSlskdConfig(config: SlskdConfig)
    suspend fun updateLastFmApiKey(apiKey: String)
}

interface SlskdRepository {
    suspend fun testConnection(config: SlskdConfig): SlskdConnectionResult
    suspend fun searchAlbums(
        query: String,
        qualityFilter: SlskdQualityFilter = SlskdQualityFilter.FLAC_ONLY
    ): Result<List<SlskdAlbumResult>>
    suspend fun enqueueAlbumDownload(album: SlskdAlbumResult): Result<Unit>
    suspend fun getActiveDownloads(): Result<List<SlskdTransferItem>>
}
