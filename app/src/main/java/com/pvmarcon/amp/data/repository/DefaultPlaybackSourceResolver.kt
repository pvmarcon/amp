package com.pvmarcon.amp.data.repository

import android.net.Uri
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.repository.PlaybackSourceResolver
import kotlinx.coroutines.flow.first
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultPlaybackSourceResolver @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore
) : PlaybackSourceResolver {

    override suspend fun resolveMediaUri(song: Song, networkType: NetworkType): Uri? {
        val resolvedUrl = resolveMediaUrl(song = song, networkType = networkType) ?: return null
        return Uri.parse(resolvedUrl)
    }

    suspend fun resolveMediaUrl(
        song: Song,
        networkType: NetworkType = NetworkType.WIFI
    ): String? {
        val config = userPreferencesStore.serverConfig.first()
        val settings = userPreferencesStore.streamQualitySettings.first()
        return resolveMediaUrl(
            song = song,
            config = config,
            settings = settings,
            networkType = networkType
        )
    }

    companion object {
        fun resolveMediaUrl(
            song: Song,
            config: ServerConfig?,
            settings: StreamQualitySettings,
            networkType: NetworkType
        ): String? {
            // Phase 3 offline hook: always prefer local downloaded file when present
            val localPath = song.localPath?.takeIf { it.isNotBlank() }
            if (localPath != null) {
                return if (localPath.startsWith("file://") || localPath.startsWith("content://")) {
                    localPath
                } else {
                    val absolutePath = File(localPath).path.removePrefix("/")
                    "file:///$absolutePath"
                }
            }

            if (config == null) return null

            if (config.isDemoMode) {
                return "amp-demo://${song.id}"
            }

            if (settings.offlineOnlyMode) {
                return null
            }

            val profile = when (networkType) {
                NetworkType.WIFI -> settings.wifiProfile
                NetworkType.CELLULAR -> settings.cellularProfile
            }

            return runCatching {
                SubsonicAuth.buildStreamUrl(
                    config = config,
                    songId = song.id,
                    profile = profile
                )
            }.getOrNull()
        }
    }
}
