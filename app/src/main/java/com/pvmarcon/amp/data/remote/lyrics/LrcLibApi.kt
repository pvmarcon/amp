package com.pvmarcon.amp.data.remote.lyrics

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface LrcLibApi {

    @Headers("User-Agent: Amp/0.3 (https://github.com/pvmarcon/amp)")
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String?,
        @Query("duration") durationSeconds: Int?
    ): Response<LrcLibTrackDto>

    @Headers("User-Agent: Amp/0.3 (https://github.com/pvmarcon/amp)")
    @GET("api/search")
    suspend fun searchLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String
    ): Response<List<LrcLibTrackDto>>
}
