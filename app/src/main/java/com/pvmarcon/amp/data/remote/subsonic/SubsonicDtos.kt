package com.pvmarcon.amp.data.remote.subsonic

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SubsonicEnvelope(
    @SerialName("subsonic-response")
    val response: SubsonicResponseDto = SubsonicResponseDto()
)

@Serializable
data class SubsonicResponseDto(
    @SerialName("status")
    val status: String = "",
    @SerialName("version")
    val version: String? = null,
    @SerialName("type")
    val type: String? = null,
    @SerialName("serverVersion")
    val serverVersion: String? = null,
    @SerialName("openSubsonic")
    val openSubsonic: Boolean = false,
    @SerialName("error")
    val error: SubsonicErrorDto? = null,
    @SerialName("musicFolders")
    val musicFolders: MusicFoldersDto? = null,
    @SerialName("indexes")
    val indexes: IndexesDto? = null,
    @SerialName("albumList2")
    val albumList2: AlbumList2Dto? = null,
    @SerialName("album")
    val album: AlbumDto? = null,
    @SerialName("artists")
    val artists: ArtistsDto? = null,
    @SerialName("artist")
    val artist: ArtistDto? = null,
    @SerialName("playlists")
    val playlists: PlaylistsDto? = null,
    @SerialName("playlist")
    val playlist: PlaylistDto? = null,
    @SerialName("genres")
    val genres: GenresDto? = null,
    @SerialName("searchResult3")
    val searchResult3: SearchResult3Dto? = null,
    @SerialName("lyricsList")
    val lyricsList: LyricsListDto? = null,
    @SerialName("lyrics")
    val lyrics: LegacyLyricsDto? = null,
    @SerialName("starred2")
    val starred2: Starred2Dto? = null,
    @SerialName("similarSongs2")
    val similarSongs2: SimilarSongs2Dto? = null,
    @SerialName("shares")
    val shares: SharesDto? = null,
    @SerialName("randomSongs")
    val randomSongs: RandomSongsDto? = null
) {
    val isOk: Boolean get() = status.equals("ok", ignoreCase = true)
}

class SubsonicApiException(
    val code: Int,
    override val message: String
) : IllegalStateException(message)

@Serializable
data class SubsonicErrorDto(
    @SerialName("code")
    val code: Int = 0,
    @SerialName("message")
    val message: String = ""
)

@Serializable
data class MusicFoldersDto(
    @SerialName("musicFolder")
    val musicFolder: List<MusicFolderDto> = emptyList()
)

@Serializable
data class MusicFolderDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = ""
)

@Serializable
data class IndexesDto(
    @SerialName("index")
    val index: List<IndexDto> = emptyList()
)

@Serializable
data class IndexDto(
    @SerialName("name")
    val name: String = "",
    @SerialName("artist")
    val artist: List<ArtistDto> = emptyList()
)

@Serializable
data class AlbumList2Dto(
    @SerialName("album")
    val album: List<AlbumDto> = emptyList()
)

@Serializable
data class AlbumDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("title")
    val title: String? = null,
    @SerialName("artist")
    val artist: String = "",
    @SerialName("artistId")
    val artistId: String? = null,
    @SerialName("coverArt")
    val coverArt: String? = null,
    @SerialName("songCount")
    val songCount: Int = 0,
    @SerialName("duration")
    val duration: Int = 0,
    @SerialName("playCount")
    val playCount: Long = 0L,
    @SerialName("year")
    val year: Int? = null,
    @SerialName("genre")
    val genre: String? = null,
    @SerialName("starred")
    val starred: String? = null,
    @SerialName("song")
    val song: List<SongDto> = emptyList()
)

@Serializable
data class SongDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("album")
    val album: String = "",
    @SerialName("albumId")
    val albumId: String? = null,
    @SerialName("artist")
    val artist: String = "",
    @SerialName("artistId")
    val artistId: String? = null,
    @SerialName("track")
    val track: Int? = null,
    @SerialName("discNumber")
    val discNumber: Int? = null,
    @SerialName("year")
    val year: Int? = null,
    @SerialName("genre")
    val genre: String? = null,
    @SerialName("coverArt")
    val coverArt: String? = null,
    @SerialName("duration")
    val duration: Int = 0,
    @SerialName("bitRate")
    val bitRate: Int? = null,
    @SerialName("suffix")
    val suffix: String? = null,
    @SerialName("contentType")
    val contentType: String? = null,
    @SerialName("samplingRate")
    val samplingRate: Int? = null,
    @SerialName("bitDepth")
    val bitDepth: Int? = null,
    @SerialName("starred")
    val starred: String? = null,
    @SerialName("playCount")
    val playCount: Long = 0L,
    @SerialName("replayGain")
    val replayGain: ReplayGainDto? = null
)

@Serializable
data class ReplayGainDto(
    @SerialName("trackGain")
    val trackGain: Double? = null,
    @SerialName("albumGain")
    val albumGain: Double? = null,
    @SerialName("trackPeak")
    val trackPeak: Double? = null,
    @SerialName("albumPeak")
    val albumPeak: Double? = null
)

@Serializable
data class ArtistsDto(
    @SerialName("index")
    val index: List<ArtistIndexDto> = emptyList()
)

@Serializable
data class ArtistIndexDto(
    @SerialName("name")
    val name: String = "",
    @SerialName("artist")
    val artist: List<ArtistDto> = emptyList()
)

@Serializable
data class ArtistDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("albumCount")
    val albumCount: Int = 0,
    @SerialName("coverArt")
    val coverArt: String? = null,
    @SerialName("starred")
    val starred: String? = null,
    @SerialName("album")
    val album: List<AlbumDto> = emptyList()
)

@Serializable
data class PlaylistsDto(
    @SerialName("playlist")
    val playlist: List<PlaylistDto> = emptyList()
)

@Serializable
data class PlaylistDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("songCount")
    val songCount: Int = 0,
    @SerialName("duration")
    val duration: Int = 0,
    @SerialName("coverArt")
    val coverArt: String? = null,
    @SerialName("entry")
    val entry: List<SongDto> = emptyList()
)

@Serializable
data class GenresDto(
    @SerialName("genre")
    val genre: List<GenreDto> = emptyList()
)

@Serializable
data class GenreDto(
    @SerialName("value")
    val value: String = "",
    @SerialName("songCount")
    val songCount: Int = 0,
    @SerialName("albumCount")
    val albumCount: Int = 0
)

@Serializable
data class SearchResult3Dto(
    @SerialName("artist")
    val artist: List<ArtistDto> = emptyList(),
    @SerialName("album")
    val album: List<AlbumDto> = emptyList(),
    @SerialName("song")
    val song: List<SongDto> = emptyList()
)

@Serializable
data class LyricsListDto(
    @SerialName("structuredLyrics")
    val structuredLyrics: List<StructuredLyricsDto> = emptyList()
)

@Serializable
data class StructuredLyricsDto(
    @SerialName("displayArtist")
    val displayArtist: String? = null,
    @SerialName("displayTitle")
    val displayTitle: String? = null,
    @SerialName("lang")
    val lang: String? = null,
    @SerialName("synced")
    val synced: Boolean = false,
    @SerialName("offset")
    val offset: Long = 0L,
    @SerialName("line")
    val line: List<StructuredLyricsLineDto> = emptyList()
)

@Serializable
data class StructuredLyricsLineDto(
    @SerialName("start")
    val start: Long? = null,
    @SerialName("value")
    val value: String = ""
)

@Serializable
data class LegacyLyricsDto(
    @SerialName("artist")
    val artist: String? = null,
    @SerialName("title")
    val title: String? = null,
    @SerialName("value")
    val value: String? = null
)

@Serializable
data class Starred2Dto(
    @SerialName("album")
    val album: List<AlbumDto> = emptyList(),
    @SerialName("song")
    val song: List<SongDto> = emptyList()
)

@Serializable
data class SimilarSongs2Dto(
    @SerialName("song")
    val song: List<SongDto> = emptyList()
)

@Serializable
data class SharesDto(
    @SerialName("share")
    val share: List<ShareDto> = emptyList()
)

@Serializable
data class ShareDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("url")
    val url: String = "",
    @SerialName("description")
    val description: String? = null
)

@Serializable
data class RandomSongsDto(
    @SerialName("song")
    val song: List<SongDto> = emptyList()
)
