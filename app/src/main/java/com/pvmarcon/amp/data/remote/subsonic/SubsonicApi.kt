package com.pvmarcon.amp.data.remote.subsonic

import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Url

interface SubsonicApi {

    @GET
    suspend fun ping(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getMusicFolders(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getAlbumList2(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("type") type: String,
        @Query("size") size: Int = 40,
        @Query("offset") offset: Int = 0
    ): SubsonicEnvelope

    @GET
    suspend fun getAlbum(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun getArtists(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getIndexes(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getArtist(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun getPlaylists(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getPlaylist(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun getGenres(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun search3(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int = 20,
        @Query("albumCount") albumCount: Int = 20,
        @Query("songCount") songCount: Int = 50
    ): SubsonicEnvelope

    @GET
    suspend fun star(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun unstar(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun scrobble(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String,
        @Query("submission") submission: Boolean = true
    ): SubsonicEnvelope

    @GET
    suspend fun getLyricsBySongId(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun getStarred2(
        @Url url: String,
        @QueryMap auth: Map<String, String>
    ): SubsonicEnvelope

    @GET
    suspend fun getSimilarSongs2(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String,
        @Query("count") count: Int = 25
    ): SubsonicEnvelope

    @GET
    suspend fun getRandomSongs(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("size") size: Int = 500,
        @Query("musicFolderId") musicFolderId: String? = null
    ): SubsonicEnvelope

    @GET
    suspend fun createPlaylist(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("name") name: String,
        @Query("songId") songIds: List<String> = emptyList()
    ): SubsonicEnvelope

    @GET
    suspend fun updatePlaylist(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("playlistId") playlistId: String,
        @Query("name") name: String? = null,
        @Query("songIdToAdd") songIdsToAdd: List<String> = emptyList(),
        @Query("songIndexToRemove") songIndicesToRemove: List<Int> = emptyList()
    ): SubsonicEnvelope

    @GET
    suspend fun deletePlaylist(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET
    suspend fun createShare(
        @Url url: String,
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String,
        @Query("description") description: String? = null
    ): SubsonicEnvelope
}
