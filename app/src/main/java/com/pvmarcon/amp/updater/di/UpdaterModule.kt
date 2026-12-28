package com.pvmarcon.amp.updater.di

import com.pvmarcon.amp.data.remote.github.GitHubReleaseApi
import com.pvmarcon.amp.data.repository.UpdateRepositoryImpl
import com.pvmarcon.amp.domain.repository.UpdateRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
abstract class UpdaterModule {

    @Binds
    @Singleton
    abstract fun bindUpdateRepository(impl: UpdateRepositoryImpl): UpdateRepository

    companion object {
        private const val GITHUB_API_BASE_URL = "https://api.github.com/"

        @Provides
        @Singleton
        fun provideGitHubReleaseApi(
            okHttpClient: OkHttpClient,
            json: Json
        ): GitHubReleaseApi = Retrofit.Builder()
            .baseUrl(GITHUB_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GitHubReleaseApi::class.java)
    }
}
