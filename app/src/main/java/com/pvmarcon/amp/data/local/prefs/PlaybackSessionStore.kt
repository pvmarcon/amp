package com.pvmarcon.amp.data.local.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.DownloadStatus
import com.pvmarcon.amp.domain.model.RepeatMode
import com.pvmarcon.amp.domain.model.ReplayGainInfo
import com.pvmarcon.amp.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ampPlaybackSessionDataStore by preferencesDataStore(name = "amp_playback_session")

@Serializable
data class PersistedAudioQuality(
    val format: String = "FLAC",
    val bitRateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null
)

@Serializable
data class PersistedReplayGain(
    val trackGainDb: Double? = null,
    val albumGainDb: Double? = null,
    val trackPeak: Double? = null,
    val albumPeak: Double? = null
)

@Serializable
data class PersistedSong(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String,
    val albumId: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int = 1,
    val durationSeconds: Int,
    val year: Int? = null,
    val genre: String? = null,
    val coverArtId: String? = null,
    val isStarred: Boolean = false,
    val playCount: Long = 0L,
    val quality: PersistedAudioQuality = PersistedAudioQuality(),
    val replayGain: PersistedReplayGain? = null,
    val downloadStatus: String = DownloadStatus.NOT_DOWNLOADED.name,
    val localPath: String? = null
)

@Serializable
data class PlaybackSessionSnapshot(
    val serverBaseUrl: String,
    val isDemoMode: Boolean,
    val queue: List<PersistedSong>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: String
)

data class RestoredPlaybackSession(
    val serverBaseUrl: String,
    val isDemoMode: Boolean,
    val queue: List<Song>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode
)

/**
 * Pure JVM helper for slicing, mapping, and serializing playback session snapshots.
 */
object PlaybackSessionWindow {
    const val MAX_PERSISTED_QUEUE_SIZE = 200

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun trimQueueAroundIndex(
        queue: List<Song>,
        currentIndex: Int,
        maxSize: Int = MAX_PERSISTED_QUEUE_SIZE
    ): Pair<List<Song>, Int> {
        if (queue.isEmpty() || maxSize <= 0) {
            return emptyList<Song>() to -1
        }
        val safeIndex = currentIndex.coerceIn(0, queue.lastIndex)
        if (queue.size <= maxSize) {
            return queue to safeIndex
        }
        val halfBefore = maxSize / 2
        val maxStart = (queue.size - maxSize).coerceAtLeast(0)
        val start = (safeIndex - halfBefore).coerceIn(0, maxStart)
        val endExclusive = (start + maxSize).coerceAtMost(queue.size)
        return queue.subList(start, endExclusive).toList() to (safeIndex - start)
    }

    fun toSnapshot(
        serverBaseUrl: String,
        isDemoMode: Boolean,
        queue: List<Song>,
        currentIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        maxQueueSize: Int = MAX_PERSISTED_QUEUE_SIZE
    ): PlaybackSessionSnapshot? {
        if (queue.isEmpty()) return null
        val (trimmedQueue, remappedIndex) = trimQueueAroundIndex(
            queue = queue,
            currentIndex = currentIndex,
            maxSize = maxQueueSize
        )
        if (trimmedQueue.isEmpty() || remappedIndex < 0) return null

        return PlaybackSessionSnapshot(
            serverBaseUrl = serverBaseUrl,
            isDemoMode = isDemoMode,
            queue = trimmedQueue.map { it.toPersisted() },
            currentIndex = remappedIndex,
            positionMs = positionMs.coerceAtLeast(0L),
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode.name
        )
    }

    fun toDomainQueue(snapshot: PlaybackSessionSnapshot): RestoredPlaybackSession? {
        if (snapshot.queue.isEmpty()) return null
        val domainSongs = snapshot.queue.map { it.toDomain() }
        val clampedIndex = snapshot.currentIndex.coerceIn(0, domainSongs.lastIndex)
        val clampedPosition = snapshot.positionMs.coerceAtLeast(0L)
        val parsedRepeatMode = runCatching { RepeatMode.valueOf(snapshot.repeatMode) }
            .getOrDefault(RepeatMode.OFF)

        return RestoredPlaybackSession(
            serverBaseUrl = snapshot.serverBaseUrl,
            isDemoMode = snapshot.isDemoMode,
            queue = domainSongs,
            currentIndex = clampedIndex,
            positionMs = clampedPosition,
            shuffleEnabled = snapshot.shuffleEnabled,
            repeatMode = parsedRepeatMode
        )
    }

    fun encode(snapshot: PlaybackSessionSnapshot): String =
        json.encodeToString(snapshot)

    fun decode(raw: String): PlaybackSessionSnapshot? =
        runCatching { json.decodeFromString<PlaybackSessionSnapshot>(raw) }.getOrNull()

    private fun Song.toPersisted(): PersistedSong = PersistedSong(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        trackNumber = trackNumber,
        discNumber = discNumber,
        durationSeconds = durationSeconds,
        year = year,
        genre = genre,
        coverArtId = coverArtId,
        isStarred = isStarred,
        playCount = playCount,
        quality = PersistedAudioQuality(
            format = quality.format,
            bitRateKbps = quality.bitRateKbps,
            sampleRateHz = quality.sampleRateHz,
            bitDepth = quality.bitDepth
        ),
        replayGain = replayGain?.let { gain ->
            PersistedReplayGain(
                trackGainDb = gain.trackGainDb,
                albumGainDb = gain.albumGainDb,
                trackPeak = gain.trackPeak,
                albumPeak = gain.albumPeak
            )
        },
        downloadStatus = downloadStatus.name,
        localPath = localPath
    )

    private fun PersistedSong.toDomain(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        trackNumber = trackNumber,
        discNumber = discNumber,
        durationSeconds = durationSeconds,
        year = year,
        genre = genre,
        coverArtId = coverArtId,
        isStarred = isStarred,
        playCount = playCount,
        quality = AudioQualityInfo(
            format = quality.format,
            bitRateKbps = quality.bitRateKbps,
            sampleRateHz = quality.sampleRateHz,
            bitDepth = quality.bitDepth
        ),
        replayGain = replayGain?.let { gain ->
            ReplayGainInfo(
                trackGainDb = gain.trackGainDb,
                albumGainDb = gain.albumGainDb,
                trackPeak = gain.trackPeak,
                albumPeak = gain.albumPeak
            )
        },
        downloadStatus = runCatching { DownloadStatus.valueOf(downloadStatus) }
            .getOrDefault(DownloadStatus.NOT_DOWNLOADED),
        localPath = localPath
    )
}

@Singleton
class PlaybackSessionStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SESSION_JSON = stringPreferencesKey("playback_session_json")
    }

    suspend fun save(snapshot: PlaybackSessionSnapshot) {
        try {
            val encoded = PlaybackSessionWindow.encode(snapshot)
            context.ampPlaybackSessionDataStore.edit { prefs ->
                prefs[Keys.SESSION_JSON] = encoded
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Non-fatal local session persistence failure
        }
    }

    suspend fun load(): PlaybackSessionSnapshot? {
        return try {
            val raw = context.ampPlaybackSessionDataStore.data
                .firstOrNull()
                ?.get(Keys.SESSION_JSON)
                ?.takeIf { it.isNotBlank() }
                ?: return null
            PlaybackSessionWindow.decode(raw)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun clear() {
        try {
            context.ampPlaybackSessionDataStore.edit { prefs ->
                prefs.remove(Keys.SESSION_JSON)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Non-fatal local session clear failure
        }
    }
}
