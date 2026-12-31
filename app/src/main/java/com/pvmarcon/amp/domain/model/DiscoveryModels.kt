package com.pvmarcon.amp.domain.model

enum class TasteRelationType {
    ARTIST_AFFINITY,
    GENRE_AFFINITY,
    SONG_FOLLOWED_BY,
    EARLY_SKIP
}

data class TasteEdge(
    val sourceId: String,
    val targetId: String,
    val relationType: TasteRelationType,
    val weight: Double,
    val updatedAtMs: Long
)

enum class MixCategory {
    DAILY_MIX,
    REDISCOVERY,
    ARTIST_FOCUS
}

enum class FeaturedReasonKind {
    ARTIST_AFFINITY,
    GENRE_AFFINITY,
    STARRED_ALBUM,
    GENRE_HIGHLIGHT,
    YEAR_CLASSIC,
    LIBRARY_CLASSIC
}

data class GeneratedMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: MixCategory,
    val coverArtId: String?,
    val songs: List<Song>,
    val featuredArtists: List<String> = emptyList(),
    val focusArtistName: String? = null
)

data class FeaturedAlbumPick(
    val album: Album,
    val headlineLabel: String,
    val reason: String,
    val isRediscovery: Boolean = false,
    val reasonKind: FeaturedReasonKind = FeaturedReasonKind.LIBRARY_CLASSIC,
    val reasonArg: String? = null
)

data class ExternalRecommendation(
    val id: String,
    val artistName: String,
    val albumTitle: String,
    val coverArtUrl: String?,
    val source: String, // "Deezer", "Last.fm", "Demo"
    val reason: String,
    val year: Int? = null,
    val inLibrary: Boolean = false,
    val localAlbumId: String? = null
) {
    val slskdSearchQuery: String
        get() = "$artistName $albumTitle".trim()
}

data class SlskdConfig(
    val baseUrl: String = "",
    val apiKey: String = ""
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank()
}

data class DiscoveryIntegrationsConfig(
    val slskd: SlskdConfig = SlskdConfig(),
    val lastFmApiKey: String = ""
)

enum class SlskdQualityFilter(val label: String) {
    FLAC_ONLY("Somente FLAC"),
    LOSSLESS("Lossless"),
    MP3_320_PLUS("MP3 320+"),
    ANY("Qualquer")
}

data class SlskdRemoteFile(
    val filename: String,
    val sizeBytes: Long,
    val bitRateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null
)

data class SlskdAlbumResult(
    val id: String,
    val username: String,
    val folderPath: String,
    val displayTitle: String,
    val displayArtist: String,
    val formatLabel: String, // e.g. "FLAC 24-bit", "FLAC", "MP3 320", "OPUS"
    val isFlac: Boolean,
    val isLossless: Boolean,
    val avgBitRateKbps: Int?,
    val trackCount: Int,
    val totalSizeBytes: Long,
    val hasFreeUploadSlot: Boolean,
    val queueLength: Int,
    val uploadSpeedBytesPerSec: Long,
    val files: List<SlskdRemoteFile>,
    val score: Double = 0.0
)

data class SlskdTransferItem(
    val id: String,
    val username: String,
    val filename: String,
    val displayName: String,
    val state: String,
    val percentComplete: Float,
    val sizeBytes: Long,
    val bytesTransferred: Long,
    val isCompleted: Boolean,
    val isFailed: Boolean,
    val isInProgress: Boolean
)

sealed interface SlskdConnectionResult {
    data class Connected(val serverConnected: Boolean, val version: String?) : SlskdConnectionResult
    data class Error(val message: String) : SlskdConnectionResult
}
