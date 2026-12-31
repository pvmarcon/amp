package com.pvmarcon.amp.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.pvmarcon.amp.MainActivity
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.repository.LibraryRepository
import com.pvmarcon.amp.domain.repository.PlaybackSourceResolver
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class AmpMediaService : MediaLibraryService() {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var ampMediaCache: AmpMediaCache

    @Inject
    lateinit var libraryRepository: LibraryRepository

    @Inject
    lateinit var serverRepository: ServerRepository

    @Inject
    lateinit var playbackSourceResolver: PlaybackSourceResolver

    @Inject
    lateinit var ampAudioEffectsController: AmpAudioEffectsController

    @Inject
    lateinit var rustDspAudioProcessor: RustDspAudioProcessor

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaLibrarySession: MediaLibrarySession? = null
    @Volatile
    private var currentAudioEnhancementMode: AudioEnhancementMode = AudioEnhancementMode.DYNAMIC

    private val songCache = ConcurrentHashMap<String, Song>()
    private val searchResultsCache = ConcurrentHashMap<String, List<MediaItem>>()

    private val librarySessionCallback = object : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val localized = AppLocaleHelper.localizedContext(this@AmpMediaService)
            val rootItem = buildFolderItem(
                mediaId = ROOT_ID,
                title = localized.getString(R.string.app_name),
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            )
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = futureFromSuspend {
            val items: List<MediaItem>? = when {
                parentId == ROOT_ID -> {
                    val localized = AppLocaleHelper.localizedContext(this@AmpMediaService)
                    listOf(
                        buildFolderItem(
                            HOME_ID,
                            localized.getString(R.string.nav_home),
                            MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                        ),
                        buildFolderItem(
                            ALBUMS_ID,
                            localized.getString(R.string.media_folder_albums),
                            MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS
                        ),
                        buildFolderItem(
                            PLAYLISTS_ID,
                            localized.getString(R.string.media_folder_playlists),
                            MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
                        ),
                        buildFolderItem(
                            FAVORITES_ID,
                            localized.getString(R.string.media_folder_favorites),
                            MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                        )
                    )
                }

                parentId == HOME_ID -> {
                    val homeFeed = runCatching { libraryRepository.observeHomeFeed().first() }.getOrNull()
                    homeFeed?.recentlyPlayed.orEmpty().map { it.toMediaItem() }
                }

                parentId == ALBUMS_ID -> {
                    val albums = runCatching { libraryRepository.observeAlbums().first() }.getOrDefault(emptyList())
                    albums.map { it.toMediaItem() }
                }

                parentId == PLAYLISTS_ID -> {
                    val playlists = runCatching { libraryRepository.observePlaylists().first() }.getOrDefault(emptyList())
                    playlists.map { it.toMediaItem() }
                }

                parentId == FAVORITES_ID -> {
                    val favorites = runCatching { libraryRepository.observeFavorites().first() }.getOrDefault(emptyList())
                    favorites.map { it.toMediaItem() }
                }

                parentId.startsWith(ALBUM_PREFIX) -> {
                    val albumId = parentId.removePrefix(ALBUM_PREFIX)
                    val album = runCatching { libraryRepository.getAlbumDetail(albumId).getOrNull() }.getOrNull()
                    album?.songs.orEmpty().map { it.toMediaItem() }
                }

                parentId.startsWith(PLAYLIST_PREFIX) -> {
                    val playlistId = parentId.removePrefix(PLAYLIST_PREFIX)
                    val playlist = runCatching { libraryRepository.getPlaylistDetail(playlistId).getOrNull() }.getOrNull()
                    playlist?.songs.orEmpty().map { it.toMediaItem() }
                }

                else -> null
            }

            if (items == null) {
                LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
            } else {
                val paged = paginate(items, page, pageSize)
                LibraryResult.ofItemList(ImmutableList.copyOf(paged), params)
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> = futureFromSuspend {
            val localized = AppLocaleHelper.localizedContext(this@AmpMediaService)
            val item: MediaItem? = when {
                mediaId == ROOT_ID -> buildFolderItem(
                    ROOT_ID,
                    localized.getString(R.string.app_name),
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
                mediaId == HOME_ID -> buildFolderItem(
                    HOME_ID,
                    localized.getString(R.string.nav_home),
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
                mediaId == ALBUMS_ID -> buildFolderItem(
                    ALBUMS_ID,
                    localized.getString(R.string.media_folder_albums),
                    MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS
                )
                mediaId == PLAYLISTS_ID -> buildFolderItem(
                    PLAYLISTS_ID,
                    localized.getString(R.string.media_folder_playlists),
                    MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
                )
                mediaId == FAVORITES_ID -> buildFolderItem(
                    FAVORITES_ID,
                    localized.getString(R.string.media_folder_favorites),
                    MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
                mediaId.startsWith(ALBUM_PREFIX) -> {
                    val albumId = mediaId.removePrefix(ALBUM_PREFIX)
                    runCatching { libraryRepository.getAlbumDetail(albumId).getOrNull() }
                        .getOrNull()
                        ?.toMediaItem()
                }
                mediaId.startsWith(PLAYLIST_PREFIX) -> {
                    val playlistId = mediaId.removePrefix(PLAYLIST_PREFIX)
                    runCatching { libraryRepository.getPlaylistDetail(playlistId).getOrNull() }
                        .getOrNull()
                        ?.toMediaItem()
                }
                else -> {
                    findSongById(mediaId.removePrefix(SONG_PREFIX))?.toMediaItem()
                }
            }

            if (item != null) {
                LibraryResult.ofItem(item, null)
            } else {
                LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> = futureFromSuspend {
            val normalizedQuery = query.trim()
            val results = executeSearch(normalizedQuery)
            searchResultsCache[normalizedQuery] = results
            session.notifySearchResultChanged(browser, query, results.size, params)
            LibraryResult.ofVoid(params)
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = futureFromSuspend {
            val normalizedQuery = query.trim()
            val items = searchResultsCache[normalizedQuery] ?: executeSearch(normalizedQuery).also {
                searchResultsCache[normalizedQuery] = it
            }
            val paged = paginate(items, page, pageSize)
            LibraryResult.ofItemList(ImmutableList.copyOf(paged), params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> = futureFromSuspend {
            val resolvedItems = mutableListOf<MediaItem>()
            for (item in mediaItems) {
                if (item.localConfiguration?.uri != null) {
                    resolvedItems.add(item)
                    continue
                }
                val mediaId = item.mediaId
                when {
                    mediaId.startsWith(ALBUM_PREFIX) -> {
                        val albumId = mediaId.removePrefix(ALBUM_PREFIX)
                        val songs = runCatching {
                            libraryRepository.getAlbumDetail(albumId).getOrNull()?.songs.orEmpty()
                        }.getOrDefault(emptyList())
                        for (song in songs) {
                            resolvePlayableMediaItem(song)?.let(resolvedItems::add)
                        }
                    }

                    mediaId.startsWith(PLAYLIST_PREFIX) -> {
                        val playlistId = mediaId.removePrefix(PLAYLIST_PREFIX)
                        val songs = runCatching {
                            libraryRepository.getPlaylistDetail(playlistId).getOrNull()?.songs.orEmpty()
                        }.getOrDefault(emptyList())
                        for (song in songs) {
                            resolvePlayableMediaItem(song)?.let(resolvedItems::add)
                        }
                    }

                    else -> {
                        val songId = mediaId.removePrefix(SONG_PREFIX)
                        val song = findSongById(songId)
                        val playable = song?.let { resolvePlayableMediaItem(it) }
                        if (playable != null) {
                            resolvedItems.add(playable)
                        } else {
                            resolvedItems.add(item)
                        }
                    }
                }
            }
            resolvedItems
        }
    }

    override fun onCreate() {
        super.onCreate()

        val okHttpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        val cachedHttpDataSourceFactory = ampMediaCache.createCacheDataSourceFactory(okHttpDataSourceFactory)
        // Local file:/// offline URIs are handled by DefaultDataSource without going through HTTP cache,
        // while remote http(s):// streams flow through AmpMediaCache (SimpleCache LRU) -> OkHttp.
        val dataSourceFactory = DefaultDataSource.Factory(this, cachedHttpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(rustDspAudioProcessor))
                    .build()
            }
        }.setEnableAudioFloatOutput(true)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                pauseAtEndOfMediaItems = false
            }

        if (RustDspNative.isAvailable) {
            rustDspAudioProcessor.updateConfig(currentAudioEnhancementMode)
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    val platformMode = if (RustDspNative.isAvailable) {
                        AudioEnhancementMode.NATURAL
                    } else {
                        currentAudioEnhancementMode
                    }
                    ampAudioEffectsController.attach(audioSessionId, platformMode)
                }
            }
        })

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            val platformMode = if (RustDspNative.isAvailable) {
                AudioEnhancementMode.NATURAL
            } else {
                currentAudioEnhancementMode
            }
            ampAudioEffectsController.attach(player.audioSessionId, platformMode)
        }

        serviceScope.launch {
            serverRepository.streamQualitySettings
                .map { it.audioEnhancementMode }
                .distinctUntilChanged()
                .collect { mode ->
                    currentAudioEnhancementMode = mode
                    if (RustDspNative.isAvailable) {
                        rustDspAudioProcessor.updateConfig(mode)
                        ampAudioEffectsController.updateMode(AudioEnhancementMode.NATURAL)
                    } else {
                        ampAudioEffectsController.updateMode(mode)
                    }
                }
        }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, librarySessionCallback)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        ampAudioEffectsController.release()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    private suspend fun executeSearch(query: String): List<MediaItem> {
        if (query.isBlank()) return emptyList()
        val searchResults = runCatching { libraryRepository.search(query).getOrNull() }.getOrNull()
            ?: return emptyList()
        return buildList {
            searchResults.songs.forEach { add(it.toMediaItem()) }
            searchResults.albums.forEach { add(it.toMediaItem()) }
        }
    }

    private suspend fun findSongById(songId: String): Song? {
        songCache[songId]?.let { return it }
        val fromSongs = runCatching {
            libraryRepository.observeSongs().first().firstOrNull { it.id == songId }
        }.getOrNull()
        if (fromSongs != null) {
            songCache[songId] = fromSongs
            return fromSongs
        }
        val fromFavorites = runCatching {
            libraryRepository.observeFavorites().first().firstOrNull { it.id == songId }
        }.getOrNull()
        if (fromFavorites != null) {
            songCache[songId] = fromFavorites
        }
        return fromFavorites
    }

    private suspend fun resolvePlayableMediaItem(song: Song): MediaItem? {
        val uri = runCatching { playbackSourceResolver.resolveMediaUri(song) }.getOrNull() ?: return null
        return song.toMediaItem(uri)
    }

    private fun buildFolderItem(
        mediaId: String,
        title: String,
        mediaType: Int
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun Album.toMediaItem(): MediaItem {
        val artworkUrl = serverRepository.buildCoverArtUrl(coverArtId, sizePx = 600)
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(title)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_ALBUM)
            .apply {
                if (!artworkUrl.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(artworkUrl))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId("$ALBUM_PREFIX$id")
            .setMediaMetadata(metadata)
            .build()
    }

    private fun Playlist.toMediaItem(): MediaItem {
        val artworkUrl = serverRepository.buildCoverArtUrl(coverArtId, sizePx = 600)
        val metadata = MediaMetadata.Builder()
            .setTitle(name)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
            .apply {
                if (!artworkUrl.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(artworkUrl))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId("$PLAYLIST_PREFIX$id")
            .setMediaMetadata(metadata)
            .build()
    }

    private fun Song.toMediaItem(uri: Uri? = null): MediaItem {
        songCache[id] = this
        val artworkUrl = serverRepository.buildCoverArtUrl(coverArtId, sizePx = 600)
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setTrackNumber(trackNumber)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .apply {
                if (!artworkUrl.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(artworkUrl))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata)
            .apply {
                if (uri != null) {
                    setUri(uri)
                }
            }
            .build()
    }

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (pageSize <= 0 || page < 0) return items
        val startIndex = page * pageSize
        if (startIndex >= items.size) return emptyList()
        val endIndex = (startIndex + pageSize).coerceAtMost(items.size)
        return items.subList(startIndex, endIndex)
    }

    private fun <T> futureFromSuspend(block: suspend () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        serviceScope.launch {
            try {
                future.set(block())
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    companion object {
        const val ROOT_ID = "amp_root"
        const val HOME_ID = "amp_home"
        const val ALBUMS_ID = "amp_albums"
        const val PLAYLISTS_ID = "amp_playlists"
        const val FAVORITES_ID = "amp_favorites"
        const val ALBUM_PREFIX = "album:"
        const val PLAYLIST_PREFIX = "playlist:"
        const val SONG_PREFIX = "song:"

        private const val MIN_BUFFER_MS = 15_000
        private const val MAX_BUFFER_MS = 60_000
        private const val BUFFER_FOR_PLAYBACK_MS = 1_000
        private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000
    }
}
