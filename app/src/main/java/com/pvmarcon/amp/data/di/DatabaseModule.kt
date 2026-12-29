package com.pvmarcon.amp.data.di

import android.content.Context
import androidx.room.Room
import com.pvmarcon.amp.data.local.db.AlbumDao
import com.pvmarcon.amp.data.local.db.AmpDatabase
import com.pvmarcon.amp.data.local.db.ArtistDao
import com.pvmarcon.amp.data.local.db.GenreDao
import com.pvmarcon.amp.data.local.db.LyricsDao
import com.pvmarcon.amp.data.local.db.PlaylistDao
import com.pvmarcon.amp.data.local.db.SongDao
import com.pvmarcon.amp.data.local.db.TasteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAmpDatabase(
        @ApplicationContext context: Context
    ): AmpDatabase {
        return Room.databaseBuilder(
            context,
            AmpDatabase::class.java,
            "amp.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideSongDao(database: AmpDatabase): SongDao = database.songDao()

    @Provides
    fun provideLyricsDao(database: AmpDatabase): LyricsDao = database.lyricsDao()

    @Provides
    fun provideAlbumDao(database: AmpDatabase): AlbumDao = database.albumDao()

    @Provides
    fun provideArtistDao(database: AmpDatabase): ArtistDao = database.artistDao()

    @Provides
    fun providePlaylistDao(database: AmpDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideGenreDao(database: AmpDatabase): GenreDao = database.genreDao()

    @Provides
    fun provideTasteDao(database: AmpDatabase): TasteDao = database.tasteDao()
}
