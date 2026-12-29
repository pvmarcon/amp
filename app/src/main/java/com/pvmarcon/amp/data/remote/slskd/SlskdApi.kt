package com.pvmarcon.amp.data.remote.slskd

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

interface SlskdApi {

    @GET
    suspend fun getApplication(
        @Url url: String,
        @Header("X-API-Key") apiKey: String
    ): SlskdApplicationDto

    @POST
    suspend fun startSearch(
        @Url url: String,
        @Header("X-API-Key") apiKey: String,
        @Body body: SlskdCreateSearchRequest
    ): SlskdSearchDto

    @GET
    suspend fun getSearch(
        @Url url: String,
        @Header("X-API-Key") apiKey: String,
        @Query("includeResponses") includeResponses: Boolean = true
    ): SlskdSearchDto

    @DELETE
    suspend fun deleteSearch(
        @Url url: String,
        @Header("X-API-Key") apiKey: String
    ): Response<Unit>

    @POST
    suspend fun enqueueDownloads(
        @Url url: String,
        @Header("X-API-Key") apiKey: String,
        @Body files: List<SlskdEnqueueFileRequest>
    ): Response<Unit>

    @GET
    suspend fun getDownloads(
        @Url url: String,
        @Header("X-API-Key") apiKey: String
    ): List<SlskdUserTransfersDto>
}
