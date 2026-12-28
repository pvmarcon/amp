package com.pvmarcon.amp.data.di

import com.pvmarcon.amp.data.repository.DefaultPlaybackSourceResolver
import com.pvmarcon.amp.data.repository.LibraryRepositoryImpl
import com.pvmarcon.amp.data.repository.LyricsRepositoryImpl
import com.pvmarcon.amp.data.repository.OfflineRepositoryImpl
import com.pvmarcon.amp.data.repository.ServerRepositoryImpl
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.LyricsRepository
import com.pvmarcon.amp.domain.repository.OfflineRepository
import com.pvmarcon.amp.domain.repository.PlaybackSourceResolver
import com.pvmarcon.amp.domain.repository.ServerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindServerRepository(
        impl: ServerRepositoryImpl
    ): ServerRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(
        impl: LibraryRepositoryImpl
    ): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindLyricsRepository(
        impl: LyricsRepositoryImpl
    ): LyricsRepository

    @Binds
    @Singleton
    abstract fun bindPlaybackSourceResolver(
        impl: DefaultPlaybackSourceResolver
    ): PlaybackSourceResolver

    @Binds
    @Singleton
    abstract fun bindOfflineRepository(
        impl: OfflineRepositoryImpl
    ): OfflineRepository
}
