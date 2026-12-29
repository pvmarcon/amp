package com.pvmarcon.amp.data.remote.discovery

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LastFmSimilarArtistsResponse(
    @SerialName("similarartists") val similarArtists: LastFmSimilarArtistsContainer? = null
)

@Serializable
data class LastFmSimilarArtistsContainer(
    val artist: List<LastFmSimilarArtistDto> = emptyList()
)

@Serializable
data class LastFmSimilarArtistDto(
    val name: String = "",
    val match: String? = null,
    val url: String? = null
)
