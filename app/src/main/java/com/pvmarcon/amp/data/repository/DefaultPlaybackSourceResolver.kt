package com.pvmarcon.amp.data.repository

import android.net.Uri
import com.pvmarcon.amp.data.local.prefs.UserPreferencesStore
import com.pvmarcon.amp.data.remote.subsonic.SubsonicAuth
import com.pvmarcon.amp.domain.model.NetworkType
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.domain.repository.PlaybackSourceResolver
import com.pvmarcon.amp.domain.repository.ResolvedPlaybackSource
import com.pvmarcon.amp.domain.repository.ServerRepository
import kotlinx.coroutines.flow.first
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultPlaybackSourceResolver @Inject constructor(
    private val userPreferencesStore: UserPreferencesStore,
    private val serverRepository: ServerRepository
) : PlaybackSourceResolver {

    override suspend fun resolveMediaUri(song: Song, networkType: NetworkType): Uri? {
        return resolvePlaybackSource(song = song, networkType = networkType)?.uri
    }

    override suspend fun resolvePlaybackSource(
        song: Song,
        networkType: NetworkType
    ): ResolvedPlaybackSource? {
        val localPath = song.localPath?.takeIf { it.isNotBlank() }
        if (localPath != null) {
            val localUri = resolveLocalFileUriString(localPath)
            return ResolvedPlaybackSource(
                uri = Uri.parse(localUri),
                qualityBadge = formatQualityBadge(
                    song = song,
                    profile = null,
                    isOffline = true
                ),
                isOffline = true
            )
        }

        val config = userPreferencesStore.serverConfig.first() ?: return null
        if (config.isDemoMode) {
            return ResolvedPlaybackSource(
                uri = Uri.parse("amp-demo://${song.id}"),
                qualityBadge = formatQualityBadge(
                    song = song,
                    profile = null,
                    isOffline = false
                ),
                isOffline = false
            )
        }

        val settings = userPreferencesStore.streamQualitySettings.first()
        if (settings.offlineOnlyMode) {
            return null
        }

        val activeBaseUrl = serverRepository.resolveActiveBaseUrl() ?: config.baseUrl
        val effectiveConfig = if (activeBaseUrl != config.baseUrl) {
            config.copy(baseUrl = activeBaseUrl)
        } else {
            config
        }

        val profile = when (networkType) {
            NetworkType.WIFI -> settings.wifiProfile
            NetworkType.CELLULAR -> settings.cellularProfile
        }

        val streamUrl = runCatching {
            SubsonicAuth.buildStreamUrl(
                config = effectiveConfig,
                songId = song.id,
                profile = profile
            )
        }.getOrNull() ?: return null

        return ResolvedPlaybackSource(
            uri = Uri.parse(streamUrl),
            qualityBadge = formatQualityBadge(
                song = song,
                profile = profile,
                isOffline = false
            ),
            isOffline = false
        )
    }

    suspend fun resolveMediaUrl(
        song: Song,
        networkType: NetworkType = NetworkType.WIFI
    ): String? {
        val config = userPreferencesStore.serverConfig.first()
        val settings = userPreferencesStore.streamQualitySettings.first()
        val activeBaseUrl = if (config != null && !config.isDemoMode) {
            serverRepository.resolveActiveBaseUrl() ?: config.baseUrl
        } else {
            config?.baseUrl
        }
        val effectiveConfig = if (config != null && activeBaseUrl != null && activeBaseUrl != config.baseUrl) {
            config.copy(baseUrl = activeBaseUrl)
        } else {
            config
        }
        return resolveMediaUrl(
            song = song,
            config = effectiveConfig,
            settings = settings,
            networkType = networkType
        )
    }

    companion object {
        fun formatQualityBadge(
            song: Song,
            profile: TranscodingProfile?,
            isOffline: Boolean
        ): String {
            if (isOffline) {
                val base = "Offline · ${song.quality.format.uppercase()}"
                val bitRate = song.quality.bitRateKbps
                return if (bitRate != null && bitRate > 0) {
                    "$base · $bitRate kbps"
                } else {
                    base
                }
            }
            if (profile != null && !profile.isOriginal) {
                return "${song.quality.format.uppercase()} → ${profile.format.uppercase()} ${profile.maxBitRateKbps} kbps"
            }
            return song.quality.badgeLabel
        }

        fun resolveMediaUrl(
            song: Song,
            config: ServerConfig?,
            settings: StreamQualitySettings,
            networkType: NetworkType
        ): String? {
            // Phase 3 offline hook: always prefer local downloaded file when present
            val localPath = song.localPath?.takeIf { it.isNotBlank() }
            if (localPath != null) {
                return resolveLocalFileUriString(localPath)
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

        private fun resolveLocalFileUriString(localPath: String): String {
            return if (localPath.startsWith("file://") || localPath.startsWith("content://")) {
                localPath
            } else {
                val absolutePath = File(localPath).path.removePrefix("/")
                "file:///$absolutePath"
            }
        }
    }
}
