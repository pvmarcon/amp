package com.pvmarcon.amp.data.local.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun observeByAlbumId(albumId: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isStarred = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeStarred(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE downloadStatus = 'DOWNLOADED' ORDER BY downloadedAt DESC, title COLLATE NOCASE ASC")
    fun observeDownloaded(): Flow<List<SongEntity>>

    @Query("SELECT downloadStatus FROM songs WHERE id = :songId LIMIT 1")
    fun observeDownloadStatus(songId: String): Flow<String?>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    fun observeById(songId: String): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getById(songId: String): SongEntity?

    @Query("SELECT * FROM songs WHERE id IN (:songIds)")
    suspend fun getByIds(songIds: List<String>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    suspend fun getByAlbumId(albumId: String): List<SongEntity>

    @Query(
        """
        SELECT * FROM songs
        WHERE title LIKE '%' || :query || '%' COLLATE NOCASE
           OR artist LIKE '%' || :query || '%' COLLATE NOCASE
           OR album LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun search(query: String, limit: Int = 50): List<SongEntity>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query("UPDATE songs SET isStarred = :isStarred WHERE id = :songId")
    suspend fun updateStarred(songId: String, isStarred: Boolean)

    @Query("UPDATE songs SET downloadStatus = :status, localPath = :localPath, downloadedAt = :downloadedAt WHERE id = :songId")
    suspend fun updateDownloadState(
        songId: String,
        status: String,
        localPath: String?,
        downloadedAt: Long?
    )

    @Query("UPDATE songs SET downloadStatus = 'NOT_DOWNLOADED', localPath = NULL, downloadedAt = NULL")
    suspend fun clearAllDownloads()

    @Query("DELETE FROM songs")
    suspend fun deleteAll()
}

@Dao
interface LyricsDao {

    @Query("SELECT * FROM lyrics WHERE songId = :songId LIMIT 1")
    suspend fun getBySongId(songId: String): LyricsEntity?

    @Upsert
    suspend fun upsert(lyrics: LyricsEntity)

    @Query("DELETE FROM lyrics")
    suspend fun deleteAll()
}

@Dao
interface AlbumDao {

    @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE artistId = :artistId ORDER BY year DESC, title COLLATE NOCASE ASC")
    fun observeByArtistId(artistId: String): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE id = :albumId LIMIT 1")
    suspend fun getById(albumId: String): AlbumEntity?

    @Query("SELECT * FROM albums WHERE artistId = :artistId ORDER BY year DESC, title COLLATE NOCASE ASC")
    suspend fun getByArtistId(artistId: String): List<AlbumEntity>

    @Query(
        """
        SELECT * FROM albums
        WHERE title LIKE '%' || :query || '%' COLLATE NOCASE
           OR artist LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun search(query: String, limit: Int = 30): List<AlbumEntity>

    @Upsert
    suspend fun upsertAll(albums: List<AlbumEntity>)

    @Query("DELETE FROM albums")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(albums: List<AlbumEntity>) {
        deleteAll()
        upsertAll(albums)
    }
}

@Dao
interface ArtistDao {

    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ArtistEntity>>

    @Query("SELECT * FROM artists WHERE id = :artistId LIMIT 1")
    suspend fun getById(artistId: String): ArtistEntity?

    @Query(
        """
        SELECT * FROM artists
        WHERE name LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    suspend fun search(query: String, limit: Int = 30): List<ArtistEntity>

    @Upsert
    suspend fun upsertAll(artists: List<ArtistEntity>)

    @Query("DELETE FROM artists")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(artists: List<ArtistEntity>) {
        deleteAll()
        upsertAll(artists)
    }
}

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getById(playlistId: String): PlaylistEntity?

    @Upsert
    suspend fun upsertAll(playlists: List<PlaylistEntity>)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: String)

    @Query("DELETE FROM playlists")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(playlists: List<PlaylistEntity>) {
        deleteAll()
        upsertAll(playlists)
    }
}

@Dao
interface GenreDao {

    @Query("SELECT * FROM genres ORDER BY songCount DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<GenreEntity>>

    @Upsert
    suspend fun upsertAll(genres: List<GenreEntity>)

    @Query("DELETE FROM genres")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(genres: List<GenreEntity>) {
        deleteAll()
        upsertAll(genres)
    }
}

@Dao
interface TasteDao {

    @Query("SELECT * FROM taste_edges")
    fun observeAll(): Flow<List<TasteEdgeEntity>>

    @Query(
        """
        SELECT * FROM taste_edges
        WHERE sourceId = :sourceId AND targetId = :targetId AND relationType = :relationType
        LIMIT 1
        """
    )
    suspend fun getEdge(
        sourceId: String,
        targetId: String,
        relationType: String
    ): TasteEdgeEntity?

    @Upsert
    suspend fun upsert(edge: TasteEdgeEntity)

    @Query("DELETE FROM taste_edges")
    suspend fun deleteAll()
}
