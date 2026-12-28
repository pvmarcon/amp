package com.pvmarcon.amp.data.remote.github

import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path

interface GitHubReleaseApi {

    @Headers(
        "Accept: application/vnd.github+json",
        "X-GitHub-Api-Version: 2022-11-28"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubReleaseDto
}
