package com.pvmarcon.amp.data.remote.discovery

import retrofit2.http.GET
import retrofit2.http.Query

interface LastFmApi {

    @GET(".")
    suspend fun getSimilarArtists(
        @Query("method") method: String = "artist.getsimilar",
        @Query("artist") artist: String,
        @Query("api_key") apiKey: String,
        @Query("limit") limit: Int = 8,
        @Query("format") format: String = "json"
    ): LastFmSimilarArtistsResponse
}
