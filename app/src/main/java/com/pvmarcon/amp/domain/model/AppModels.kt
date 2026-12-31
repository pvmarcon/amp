package com.pvmarcon.amp.domain.model

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PORTUGUESE_BR("pt-BR");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
    }
}

enum class AuthMode {
    SUBSONIC_TOKEN,
    API_KEY
}

data class ServerConfig(
    val baseUrl: String,
    val username: String,
    val passwordOrApiKey: String,
    val authMode: AuthMode = AuthMode.SUBSONIC_TOKEN,
    val isDemoMode: Boolean = false,
    val localBaseUrl: String? = null,
    val autoSwitchLocalUrl: Boolean = true
)

data class ActiveEndpointInfo(
    val activeUrl: String,
    val isUsingLocal: Boolean
)

sealed interface ConnectionResult {
    data class Success(val serverVersion: String?, val isOpenSubsonic: Boolean) : ConnectionResult
    data class Error(val message: String) : ConnectionResult
}

enum class LibraryDiagnosticSeverity {
    INFO,
    WARNING,
    ERROR
}

data class LibrarySyncDiagnostic(
    val title: String,
    val message: String,
    val severity: LibraryDiagnosticSeverity,
    val usedFallback: Boolean = false,
    val errorCode: Int? = null
)

data class LyricsLine(
    val timeMs: Long,
    val text: String
)

data class SyncedLyrics(
    val songId: String,
    val isSynced: Boolean,
    val lines: List<LyricsLine>,
    val source: String? = null
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SleepTimerMode {
    OFF,
    MINUTES_15,
    MINUTES_30,
    MINUTES_60,
    END_OF_TRACK
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val remainingMs: Long? = null
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

data class PlaybackState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val activeQualityLabel: String? = null,
    val errorMessage: String? = null
)

data class AppRelease(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val sha256DownloadUrl: String?,
    val htmlUrl: String,
    val publishedAt: String?
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: AppRelease, val apkFilePath: String) : UpdateState
    data class Error(val message: String) : UpdateState
}
