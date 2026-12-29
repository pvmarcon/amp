package com.pvmarcon.amp.domain.repository

import android.net.Uri
import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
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
import com.pvmarcon.amp.domain.model.StorageStats
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.model.UpdateState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class ResolvedPlaybackSource(
    val uri: Uri,
    val qualityBadge: String,
    val isOffline: Boolean
)

interface ServerRepository {
    val serverConfig: Flow<ServerConfig?>
    val streamQualitySettings: Flow<StreamQualitySettings>
    val activeEndpointInfo: StateFlow<ActiveEndpointInfo?>
    suspend fun resolveActiveBaseUrl(forceRefresh: Boolean = false): String?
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
    fun observeFavorites(): Flow<List<Song>>
    fun observePlaylists(): Flow<List<Playlist>>
    fun observeGenres(): Flow<List<Genre>>
    suspend fun syncLibrary(): Result<Unit>
    suspend fun getAlbumDetail(albumId: String): Result<Album>
    suspend fun getArtistDetail(artistId: String): Result<Artist>
    suspend fun getPlaylistDetail(playlistId: String): Result<Playlist>
    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): Result<Playlist>
    suspend fun renamePlaylist(playlistId: String, newName: String): Result<Unit>
    suspend fun deletePlaylist(playlistId: String): Result<Unit>
    suspend fun addSongsToPlaylist(playlistId: String, songIds: List<String>): Result<Unit>
    suspend fun removeSongFromPlaylist(playlistId: String, songIndex: Int): Result<Unit>
    suspend fun getSimilarSongs(songId: String, count: Int = 25): Result<List<Song>>
    suspend fun createSongShareUrl(songId: String, description: String? = null): Result<String>
    suspend fun search(query: String): Result<SearchResults>
    suspend fun toggleStar(songId: String, currentlyStarred: Boolean): Result<Boolean>
    suspend fun scrobble(songId: String, submission: Boolean): Result<Unit>
}

interface LyricsRepository {
    suspend fun getLyrics(song: Song): Result<SyncedLyrics?>
}

/**
 * Resolves either a local downloaded file URI or a remote OpenSubsonic stream URL
 * with network-aware transcoding parameters and active local/external server URL.
 */
interface PlaybackSourceResolver {
    suspend fun resolveMediaUri(song: Song, networkType: NetworkType = NetworkType.WIFI): Uri?
    suspend fun resolvePlaybackSource(
        song: Song,
        networkType: NetworkType = NetworkType.WIFI
    ): ResolvedPlaybackSource?
}

/**
 * Manages offline downloads, storage metrics, and streaming cache cleanup.
 */
interface OfflineRepository {
    fun observeDownloadStatus(songId: String): Flow<DownloadStatus>
    fun observeDownloadedSongs(): Flow<List<Song>>
    fun observeStorageStats(): Flow<StorageStats>
    suspend fun requestDownload(songIds: List<String>): Result<Unit>
    suspend fun downloadAlbum(albumId: String): Result<Unit>
    suspend fun downloadPlaylist(playlistId: String): Result<Unit>
    suspend fun removeDownload(songIds: List<String>): Result<Unit>
    suspend fun clearAllDownloads(): Result<Unit>
    suspend fun clearStreamCache(): Result<Unit>
}

interface UpdateRepository {
    val updateState: StateFlow<UpdateState>
    suspend fun checkForUpdate(force: Boolean = false): UpdateState
    suspend fun downloadUpdate(release: AppRelease)
    suspend fun dismissUpdate(tagName: String)
    fun resetState()
}
