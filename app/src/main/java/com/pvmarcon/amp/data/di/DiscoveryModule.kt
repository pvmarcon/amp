package com.pvmarcon.amp.data.di

import com.pvmarcon.amp.data.remote.discovery.DeezerApi
import com.pvmarcon.amp.data.remote.discovery.LastFmApi
import com.pvmarcon.amp.data.remote.slskd.SlskdApi
import com.pvmarcon.amp.data.repository.DiscoveryRepositoryImpl
import com.pvmarcon.amp.data.repository.SlskdRepositoryImpl
import com.pvmarcon.amp.data.repository.TasteRepositoryImpl
import com.pvmarcon.amp.domain.repository.DiscoveryRepository
import com.pvmarcon.amp.domain.repository.SlskdRepository
import com.pvmarcon.amp.domain.repository.TasteRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DiscoveryModule {

    @Provides
    @Singleton
    fun provideDeezerApi(
        okHttpClient: OkHttpClient,
        json: Json
    ): DeezerApi {
        return Retrofit.Builder()
            .baseUrl("https://api.deezer.com/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(DeezerApi::class.java)
    }

    @Provides
    @Singleton
    fun provideLastFmApi(
        okHttpClient: OkHttpClient,
        json: Json
    ): LastFmApi {
        return Retrofit.Builder()
            .baseUrl("https://ws.audioscrobbler.com/2.0/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(LastFmApi::class.java)
    }

    @Provides
    @Singleton
    fun provideSlskdApi(
        okHttpClient: OkHttpClient,
        json: Json
    ): SlskdApi {
        return Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SlskdApi::class.java)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DiscoveryBindingsModule {

    @Binds
    @Singleton
    abstract fun bindTasteRepository(
        impl: TasteRepositoryImpl
    ): TasteRepository

    @Binds
    @Singleton
    abstract fun bindDiscoveryRepository(
        impl: DiscoveryRepositoryImpl
    ): DiscoveryRepository

    @Binds
    @Singleton
    abstract fun bindSlskdRepository(
        impl: SlskdRepositoryImpl
    ): SlskdRepository
}
