package com.pvmarcon.amp.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(UnstableApi::class)
class AmpMediaCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheDir: File = File(context.cacheDir, CACHE_DIR_NAME)

    @Volatile
    private var databaseProvider: StandaloneDatabaseProvider? = null

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Synchronized
    private fun getOrCreateCache(maxBytes: Long = DEFAULT_MAX_BYTES): SimpleCache {
        simpleCache?.let { return it }
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val dbProvider = databaseProvider ?: StandaloneDatabaseProvider(context).also {
            databaseProvider = it
        }
        val evictor = LeastRecentlyUsedCacheEvictor(maxBytes)
        return SimpleCache(cacheDir, evictor, dbProvider).also {
            simpleCache = it
        }
    }

    internal fun getSimpleCache(): SimpleCache = getOrCreateCache()

    fun createCacheDataSourceFactory(upstreamFactory: DataSource.Factory): DataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(getOrCreateCache())
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    @Synchronized
    fun cacheSizeBytes(): Long {
        val activeCache = simpleCache
        if (activeCache != null) {
            return runCatching { activeCache.cacheSpace }.getOrDefault(0L)
        }
        return if (cacheDir.exists()) {
            cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            0L
        }
    }

    @Synchronized
    fun release() {
        runCatching { simpleCache?.release() }
        simpleCache = null
        databaseProvider = null
    }

    companion object {
        const val CACHE_DIR_NAME = "media_cache"
        const val DEFAULT_MAX_BYTES = 1024L * 1024L * 1024L // 1024 MB
    }
}
