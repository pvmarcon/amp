package com.pvmarcon.amp.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.okhttp.OkHttpDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Proactively warms [AmpMediaCache] with the leading bytes of the upcoming track so
 * gapless transitions and manual skips start with zero network buffering.
 */
@Singleton
@OptIn(UnstableApi::class)
class NextTrackPreloader @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val ampMediaCache: AmpMediaCache
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var preloadJob: Job? = null
    private var lastPreloadedSongId: String? = null

    fun preload(songId: String, uri: Uri) {
        val scheme = uri.scheme?.lowercase()
        if (scheme == null || scheme == "file" || scheme == "content" || scheme == "amp-demo") {
            return
        }

        synchronized(lock) {
            if (songId == lastPreloadedSongId) return
            lastPreloadedSongId = songId
            preloadJob?.cancel()
            preloadJob = scope.launch {
                val cacheDataSource = CacheDataSource.Factory()
                    .setCache(ampMediaCache.getSimpleCache())
                    .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(okHttpClient))
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                    .createDataSource()

                val dataSpec = DataSpec.Builder()
                    .setUri(uri)
                    .setPosition(0L)
                    .setLength(PRELOAD_BYTES)
                    .build()

                val cacheWriter = CacheWriter(cacheDataSource, dataSpec, null, null)
                val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        cacheWriter.cancel()
                    }
                }
                try {
                    cacheWriter.cache()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Best-effort preload: ignore transient network or cache errors
                } finally {
                    cancelHandle?.dispose()
                }
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            preloadJob?.cancel()
            preloadJob = null
            lastPreloadedSongId = null
        }
    }

    companion object {
        const val PRELOAD_BYTES: Long = 4L * 1024L * 1024L
    }
}
