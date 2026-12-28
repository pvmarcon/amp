package com.pvmarcon.amp.domain.repository

import android.net.Uri
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.AppRelease
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.ConnectionResult
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.SearchResults
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.model.UpdateState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ServerRepository {
    val serverConfig: Flow<ServerConfig?>
    val streamQualitySettings: Flow<StreamQualitySettings>
    suspend fun testConnection(config: ServerConfig): ConnectionResult
    suspend fun saveServerConfig(config: ServerConfig)
    suspend fun enableDemoMode()
    suspend fun disconnect()
    suspend fun updateStreamQuality(settings: StreamQualitySettings)
    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String?
}

interface LibraryRepository {
    fun observeSyncDiagnostic(): Flow<LibrarySyncDiagnostic?>
    fun clearSyncDiagnostic()
    fun observeHomeFeed(): Flow<HomeFeed>
    fun observeAlbums(): Flow<List<Album>>
    fun observeArtists(): Flow<List<Artist>>
    fun observeSongs(): Flow<List<Song>>
    fun observePlaylists(): Flow<List<Playlist>>
    fun observeGenres(): Flow<List<Genre>>
    suspend fun syncLibrary(): Result<Unit>
    suspend fun getAlbumDetail(albumId: String): Result<Album>
    suspend fun getArtistDetail(artistId: String): Result<Artist>
    suspend fun getPlaylistDetail(playlistId: String): Result<Playlist>
    suspend fun search(query: String): Result<SearchResults>
    suspend fun toggleStar(songId: String, currentlyStarred: Boolean): Result<Boolean>
    suspend fun scrobble(songId: String, submission: Boolean): Result<Unit>
}

interface LyricsRepository {
    suspend fun getLyrics(song: Song): Result<SyncedLyrics?>
}

/**
 * Phase 3 extensibility hook: resolves either a local downloaded file URI
 * or a remote OpenSubsonic stream URL with transcoding parameters.
 */
interface PlaybackSourceResolver {
    suspend fun resolveMediaUri(song: Song, networkType: NetworkType = NetworkType.WIFI): Uri?
}

/**
 * Phase 3 extensibility hook: manages offline album/playlist downloads.
 */
interface OfflineRepository {
    fun observeDownloadStatus(songId: String): Flow<DownloadStatus>
    suspend fun requestDownload(songIds: List<String>): Result<Unit>
    suspend fun removeDownload(songIds: List<String>): Result<Unit>
}

interface UpdateRepository {
    val updateState: StateFlow<UpdateState>
    suspend fun checkForUpdate(force: Boolean = false): UpdateState
    suspend fun downloadUpdate(release: AppRelease)
    suspend fun dismissUpdate(tagName: String)
    fun resetState()
}
