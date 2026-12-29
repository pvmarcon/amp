package com.pvmarcon.amp.data.remote.discovery

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeezerArtistSearchResponse(
    val data: List<DeezerArtistDto> = emptyList()
)

@Serializable
data class DeezerArtistListResponse(
    val data: List<DeezerArtistDto> = emptyList()
)

@Serializable
data class DeezerArtistDto(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("picture_big") val pictureBig: String? = null,
    @SerialName("picture_medium") val pictureMedium: String? = null
)

@Serializable
data class DeezerAlbumListResponse(
    val data: List<DeezerAlbumDto> = emptyList()
)

@Serializable
data class DeezerAlbumDto(
    val id: Long = 0L,
    val title: String = "",
    @SerialName("cover_xl") val coverXl: String? = null,
    @SerialName("cover_big") val coverBig: String? = null,
    @SerialName("cover_medium") val coverMedium: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("record_type") val recordType: String? = null
) {
    val bestCoverUrl: String?
        get() = coverXl?.takeIf { it.isNotBlank() }
            ?: coverBig?.takeIf { it.isNotBlank() }
            ?: coverMedium?.takeIf { it.isNotBlank() }

    val releaseYear: Int?
        get() = releaseDate?.trim()?.take(4)?.toIntOrNull()
}
