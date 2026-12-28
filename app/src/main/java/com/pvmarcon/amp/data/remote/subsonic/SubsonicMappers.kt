package com.pvmarcon.amp.data.remote.subsonic

import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.parser.LrcParser

fun ReplayGainDto.toDomain(): ReplayGainInfo? {
    if (trackGain == null && albumGain == null && trackPeak == null && albumPeak == null) {
        return null
    }
    return ReplayGainInfo(
        trackGainDb = trackGain,
        albumGainDb = albumGain,
        trackPeak = trackPeak,
        albumPeak = albumPeak
    )
}

fun SongDto.toDomain(): Song {
    val format = resolveAudioFormat(suffix = suffix, contentType = contentType)
    return Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        trackNumber = track,
        discNumber = discNumber ?: 1,
        durationSeconds = duration,
        year = year,
        genre = genre,
        coverArtId = coverArt,
        isStarred = !starred.isNullOrBlank(),
        playCount = playCount,
        quality = AudioQualityInfo(
            format = format,
            bitRateKbps = bitRate,
            sampleRateHz = samplingRate,
            bitDepth = bitDepth
        ),
        replayGain = replayGain?.toDomain()
    )
}

fun AlbumDto.toDomain(): Album {
    val resolvedTitle = name.ifBlank { title.orEmpty() }
    val mappedSongs = song.map { it.toDomain() }
    return Album(
        id = id,
        title = resolvedTitle,
        artist = artist,
        artistId = artistId,
        year = year,
        genre = genre,
        songCount = if (songCount > 0) songCount else mappedSongs.size,
        durationSeconds = duration,
        coverArtId = coverArt,
        isStarred = !starred.isNullOrBlank(),
        songs = mappedSongs
    )
}

fun ArtistDto.toDomain(): Artist {
    val mappedAlbums = album.map { it.toDomain() }
    return Artist(
        id = id,
        name = name,
        albumCount = if (albumCount > 0) albumCount else mappedAlbums.size,
        coverArtId = coverArt,
        isStarred = !starred.isNullOrBlank(),
        albums = mappedAlbums
    )
}

fun PlaylistDto.toDomain(): Playlist {
    val mappedSongs = entry.map { it.toDomain() }
    return Playlist(
        id = id,
        name = name,
        comment = comment?.takeIf { it.isNotBlank() },
        songCount = if (songCount > 0) songCount else mappedSongs.size,
        durationSeconds = duration,
        coverArtId = coverArt,
        isSmart = comment?.contains("smart", ignoreCase = true) == true,
        songs = mappedSongs
    )
}

fun GenreDto.toDomain(): Genre {
    return Genre(
        name = value,
        songCount = songCount,
        albumCount = albumCount
    )
}

fun SearchResult3Dto.toDomain(): SearchResults {
    return SearchResults(
        artists = artist.map { it.toDomain() },
        albums = album.map { it.toDomain() },
        songs = song.map { it.toDomain() }
    )
}

fun SubsonicResponseDto.toSyncedLyrics(songId: String): SyncedLyrics? {
    val structuredList = lyricsList?.structuredLyrics.orEmpty()
        .filter { it.line.isNotEmpty() }

    if (structuredList.isNotEmpty()) {
        val preferred = structuredList.firstOrNull { it.synced } ?: structuredList.first()
        val nonBlankLines = preferred.line.filter { it.value.isNotBlank() }

        if (preferred.synced && nonBlankLines.isNotEmpty()) {
            val mapped = nonBlankLines
                .map { line ->
                    val rawTime = (line.start ?: 0L) + preferred.offset
                    LyricsLine(
                        timeMs = rawTime.coerceAtLeast(0L),
                        text = line.value.trim()
                    )
                }
                .sortedBy { it.timeMs }

            return SyncedLyrics(
                songId = songId,
                isSynced = true,
                lines = mapped,
                source = "OpenSubsonic"
            )
        }

        if (nonBlankLines.isNotEmpty()) {
            val joined = nonBlankLines.joinToString("\n") { it.value }
            val parsed = LrcParser.parse(songId = songId, rawText = joined, source = "OpenSubsonic")
            if (parsed.lines.isNotEmpty()) {
                return parsed
            }
        }
    }

    val legacyText = lyrics?.value?.takeIf { it.isNotBlank() } ?: return null
    val parsedLegacy = LrcParser.parse(songId = songId, rawText = legacyText, source = "Subsonic")
    return parsedLegacy.takeIf { it.lines.isNotEmpty() }
}

private fun resolveAudioFormat(suffix: String?, contentType: String?): String {
    val cleanSuffix = suffix?.trim()?.uppercase()
    if (!cleanSuffix.isNullOrBlank()) {
        return cleanSuffix
    }
    val mime = contentType?.lowercase().orEmpty()
    return when {
        "flac" in mime -> "FLAC"
        "opus" in mime -> "OPUS"
        "ogg" in mime -> "OGG"
        "mpeg" in mime || "mp3" in mime -> "MP3"
        "mp4" in mime || "aac" in mime || "m4a" in mime -> "AAC"
        "wav" in mime -> "WAV"
        else -> "AUDIO"
    }
}
