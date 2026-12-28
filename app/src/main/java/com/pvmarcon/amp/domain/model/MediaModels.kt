package com.pvmarcon.amp.domain.model

enum class DownloadStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

data class AudioQualityInfo(
    val format: String,       // e.g. "FLAC", "OPUS", "MP3"
    val bitRateKbps: Int?,    // e.g. 1411, 320, 128
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null
) {
    val badgeLabel: String
        get() = buildString {
            append(format.uppercase())
            if (bitRateKbps != null && bitRateKbps > 0) {
                append(" · ")
                append(bitRateKbps)
                append(" kbps")
            }
        }
}

data class ReplayGainInfo(
    val trackGainDb: Double? = null,
    val albumGainDb: Double? = null,
    val trackPeak: Double? = null,
    val albumPeak: Double? = null
)

enum class ReplayGainMode {
    OFF,
    TRACK,
    ALBUM
}

enum class AudioEnhancementMode {
    NATURAL,
    DYNAMIC,
    VOCAL_CLARITY
}

enum class NetworkType {
    WIFI,
    CELLULAR
}

data class TranscodingProfile(
    val format: String = "raw",   // "raw" = original/lossless, or "opus", "mp3"
    val maxBitRateKbps: Int = 0   // 0 = unlimited
) {
    val isOriginal: Boolean
        get() = format.equals("raw", ignoreCase = true) || maxBitRateKbps <= 0

    val shortLabel: String
        get() = if (isOriginal) {
            "Original"
        } else {
            "${format.uppercase()} $maxBitRateKbps kbps"
        }
}

data class StreamQualitySettings(
    val wifiProfile: TranscodingProfile = TranscodingProfile(format = "raw", maxBitRateKbps = 0),
    val cellularProfile: TranscodingProfile = TranscodingProfile(format = "opus", maxBitRateKbps = 192),
    val downloadProfile: TranscodingProfile = TranscodingProfile(format = "opus", maxBitRateKbps = 192),
    val offlineOnlyMode: Boolean = false,
    val downloadWifiOnly: Boolean = true,
    val streamCacheLimitMb: Int = 1024,
    val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    val audioEnhancementMode: AudioEnhancementMode = AudioEnhancementMode.DYNAMIC,
    val crossfadeSeconds: Int = 0
)

data class StorageStats(
    val downloadedBytes: Long = 0L,
    val downloadedCount: Int = 0,
    val streamCacheBytes: Long = 0L
)

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String,
    val albumId: String?,
    val trackNumber: Int?,
    val discNumber: Int = 1,
    val durationSeconds: Int,
    val year: Int?,
    val genre: String?,
    val coverArtId: String?,
    val isStarred: Boolean = false,
    val playCount: Long = 0,
    val quality: AudioQualityInfo = AudioQualityInfo(format = "FLAC", bitRateKbps = null),
    val replayGain: ReplayGainInfo? = null,
    // Offline & caching fields
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val localPath: String? = null
)

data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val year: Int?,
    val genre: String?,
    val songCount: Int,
    val durationSeconds: Int,
    val coverArtId: String?,
    val isStarred: Boolean = false,
    val songs: List<Song> = emptyList()
)

data class Artist(
    val id: String,
    val name: String,
    val albumCount: Int,
    val coverArtId: String?,
    val isStarred: Boolean = false,
    val albums: List<Album> = emptyList()
)

data class Playlist(
    val id: String,
    val name: String,
    val comment: String? = null,
    val songCount: Int,
    val durationSeconds: Int,
    val coverArtId: String?,
    val isSmart: Boolean = false,
    val songs: List<Song> = emptyList()
)

data class Genre(
    val name: String,
    val songCount: Int,
    val albumCount: Int
)

data class SearchResults(
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val songs: List<Song> = emptyList()
)

data class HomeFeed(
    val recentlyPlayed: List<Album> = emptyList(),
    val recentlyAdded: List<Album> = emptyList(),
    val mostPlayed: List<Album> = emptyList(),
    val randomAlbums: List<Album> = emptyList()
)
