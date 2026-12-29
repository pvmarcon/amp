package com.pvmarcon.amp.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.TasteEdge
import com.pvmarcon.amp.domain.model.TasteRelationType

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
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
    val playCount: Long = 0L,
    val format: String = "FLAC",
    val bitRateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val trackGainDb: Double? = null,
    val albumGainDb: Double? = null,
    val trackPeak: Double? = null,
    val albumPeak: Double? = null,
    // Phase 3 offline extensibility hooks
    val downloadStatus: String = DownloadStatus.NOT_DOWNLOADED.name,
    val localPath: String? = null,
    val downloadedAt: Long? = null
)

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val songId: String,
    val isSynced: Boolean,
    val rawLinesJson: String,
    val source: String?,
    val cachedAt: Long
)

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val year: Int?,
    val genre: String?,
    val songCount: Int,
    val durationSeconds: Int,
    val coverArtId: String?,
    val isStarred: Boolean = false,
    val playCount: Long = 0L,
    val recentOrder: Int = Int.MAX_VALUE,
    val addedOrder: Int = Int.MAX_VALUE
)

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val albumCount: Int,
    val coverArtId: String?,
    val isStarred: Boolean = false
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val comment: String?,
    val songCount: Int,
    val durationSeconds: Int,
    val coverArtId: String?,
    val isSmart: Boolean = false
)

@Entity(tableName = "genres")
data class GenreEntity(
    @PrimaryKey val name: String,
    val songCount: Int,
    val albumCount: Int
)

@Entity(
    tableName = "taste_edges",
    primaryKeys = ["sourceId", "targetId", "relationType"]
)
data class TasteEdgeEntity(
    val sourceId: String,
    val targetId: String,
    val relationType: String,
    val weight: Double,
    val updatedAtMs: Long
)

fun SongEntity.toDomain(): Song {
    val parsedStatus = runCatching { DownloadStatus.valueOf(downloadStatus) }
        .getOrDefault(DownloadStatus.NOT_DOWNLOADED)
    val replayGain = if (
        trackGainDb != null || albumGainDb != null || trackPeak != null || albumPeak != null
    ) {
        ReplayGainInfo(
            trackGainDb = trackGainDb,
            albumGainDb = albumGainDb,
            trackPeak = trackPeak,
            albumPeak = albumPeak
        )
    } else {
        null
    }
    return Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        trackNumber = trackNumber,
        discNumber = discNumber,
        durationSeconds = durationSeconds,
        year = year,
        genre = genre,
        coverArtId = coverArtId,
        isStarred = isStarred,
        playCount = playCount,
        quality = AudioQualityInfo(
            format = format,
            bitRateKbps = bitRateKbps,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth
        ),
        replayGain = replayGain,
        downloadStatus = parsedStatus,
        localPath = localPath
    )
}

fun Song.toEntity(existing: SongEntity? = null): SongEntity {
    return SongEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        trackNumber = trackNumber,
        discNumber = discNumber,
        durationSeconds = durationSeconds,
        year = year,
        genre = genre,
        coverArtId = coverArtId,
        isStarred = isStarred,
        playCount = playCount,
        format = quality.format,
        bitRateKbps = quality.bitRateKbps,
        sampleRateHz = quality.sampleRateHz,
        bitDepth = quality.bitDepth,
        trackGainDb = replayGain?.trackGainDb ?: existing?.trackGainDb,
        albumGainDb = replayGain?.albumGainDb ?: existing?.albumGainDb,
        trackPeak = replayGain?.trackPeak ?: existing?.trackPeak,
        albumPeak = replayGain?.albumPeak ?: existing?.albumPeak,
        downloadStatus = existing?.downloadStatus ?: downloadStatus.name,
        localPath = existing?.localPath ?: localPath,
        downloadedAt = existing?.downloadedAt
    )
}

fun AlbumEntity.toDomain(songs: List<Song> = emptyList()): Album {
    return Album(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        year = year,
        genre = genre,
        songCount = songCount,
        durationSeconds = durationSeconds,
        coverArtId = coverArtId,
        isStarred = isStarred,
        songs = songs
    )
}

fun Album.toEntity(
    playCount: Long = 0L,
    recentOrder: Int = Int.MAX_VALUE,
    addedOrder: Int = Int.MAX_VALUE
): AlbumEntity {
    return AlbumEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        year = year,
        genre = genre,
        songCount = songCount,
        durationSeconds = durationSeconds,
        coverArtId = coverArtId,
        isStarred = isStarred,
        playCount = playCount,
        recentOrder = recentOrder,
        addedOrder = addedOrder
    )
}

fun ArtistEntity.toDomain(albums: List<Album> = emptyList()): Artist {
    return Artist(
        id = id,
        name = name,
        albumCount = albumCount,
        coverArtId = coverArtId,
        isStarred = isStarred,
        albums = albums
    )
}

fun Artist.toEntity(): ArtistEntity {
    return ArtistEntity(
        id = id,
        name = name,
        albumCount = albumCount,
        coverArtId = coverArtId,
        isStarred = isStarred
    )
}

fun PlaylistEntity.toDomain(songs: List<Song> = emptyList()): Playlist {
    return Playlist(
        id = id,
        name = name,
        comment = comment,
        songCount = songCount,
        durationSeconds = durationSeconds,
        coverArtId = coverArtId,
        isSmart = isSmart,
        songs = songs
    )
}

fun Playlist.toEntity(): PlaylistEntity {
    return PlaylistEntity(
        id = id,
        name = name,
        comment = comment,
        songCount = songCount,
        durationSeconds = durationSeconds,
        coverArtId = coverArtId,
        isSmart = isSmart
    )
}

fun GenreEntity.toDomain(): Genre {
    return Genre(
        name = name,
        songCount = songCount,
        albumCount = albumCount
    )
}

fun Genre.toEntity(): GenreEntity {
    return GenreEntity(
        name = name,
        songCount = songCount,
        albumCount = albumCount
    )
}

fun TasteEdgeEntity.toDomain(): TasteEdge? {
    val parsedType = runCatching { TasteRelationType.valueOf(relationType) }.getOrNull() ?: return null
    return TasteEdge(
        sourceId = sourceId,
        targetId = targetId,
        relationType = parsedType,
        weight = weight,
        updatedAtMs = updatedAtMs
    )
}

fun TasteEdge.toEntity(): TasteEdgeEntity {
    return TasteEdgeEntity(
        sourceId = sourceId,
        targetId = targetId,
        relationType = relationType.name,
        weight = weight,
        updatedAtMs = updatedAtMs
    )
}
