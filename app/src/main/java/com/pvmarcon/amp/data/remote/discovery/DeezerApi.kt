package com.pvmarcon.amp.data.remote.discovery

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface DeezerApi {

    @GET("search/artist")
    suspend fun searchArtist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 3
    ): DeezerArtistSearchResponse

    @GET("artist/{id}/related")
    suspend fun getRelatedArtists(
        @Path("id") artistId: Long,
        @Query("limit") limit: Int = 8
    ): DeezerArtistListResponse

    @GET("artist/{id}/albums")
    suspend fun getArtistAlbums(
        @Path("id") artistId: Long,
        @Query("limit") limit: Int = 4
    ): DeezerAlbumListResponse
}
