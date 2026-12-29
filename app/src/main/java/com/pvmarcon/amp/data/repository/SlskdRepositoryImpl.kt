package com.pvmarcon.amp.data.repository

import com.pvmarcon.amp.data.local.prefs.DiscoveryPreferencesStore
import com.pvmarcon.amp.data.remote.slskd.SlskdApi
import com.pvmarcon.amp.data.remote.slskd.SlskdCreateSearchRequest
import com.pvmarcon.amp.data.remote.slskd.SlskdEnqueueFileRequest
import com.pvmarcon.amp.data.remote.slskd.SlskdSearchResponseDto
import com.pvmarcon.amp.data.remote.slskd.SlskdTransferFileDto
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdConfig
import com.pvmarcon.amp.domain.model.SlskdConnectionResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdRemoteFile
import com.pvmarcon.amp.domain.model.SlskdTransferItem
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.SlskdRepository
import com.pvmarcon.amp.domain.slskd.RawPeerSearchResponse
import com.pvmarcon.amp.domain.slskd.SlskdAlbumGrouper
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class SlskdRepositoryImpl internal constructor(
    private val slskdApi: SlskdApi,
    private val configProvider: suspend () -> SlskdConfig,
    private val isDemoModeProvider: suspend () -> Boolean,
    private val pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
    private val maxPollDurationMs: Long = DEFAULT_MAX_POLL_DURATION_MS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = System::currentTimeMillis
) : SlskdRepository {

    @Inject
    constructor(
        slskdApi: SlskdApi,
        discoveryPreferencesStore: DiscoveryPreferencesStore,
        serverRepository: ServerRepository
    ) : this(
        slskdApi = slskdApi,
        configProvider = { discoveryPreferencesStore.config.value.slskd },
        isDemoModeProvider = { serverRepository.serverConfig.first()?.isDemoMode == true }
    )

    private val demoMutex = Mutex()
    private val demoTransfers = mutableListOf<SlskdTransferItem>()

    override suspend fun testConnection(config: SlskdConfig): SlskdConnectionResult =
        withContext(ioDispatcher) {
            if (config.baseUrl.isBlank()) {
                return@withContext SlskdConnectionResult.Error("Informe o endereço do servidor slskd.")
            }
            if (config.apiKey.isBlank()) {
                return@withContext SlskdConnectionResult.Error("Informe a chave de API do slskd.")
            }

            val baseUrl = normalizeBaseUrl(config.baseUrl)
            val apiKey = config.apiKey.trim()

            try {
                val app = slskdApi.getApplication(
                    url = "$baseUrl/api/v0/application",
                    apiKey = apiKey
                )
                val serverConnected = app.server?.isConnected == true ||
                    app.server?.isLoggedIn == true ||
                    app.server?.state?.contains("Connected", ignoreCase = true) == true
                val version = app.version?.current?.takeIf { it.isNotBlank() }
                    ?: app.version?.full?.takeIf { it.isNotBlank() }
                SlskdConnectionResult.Connected(
                    serverConnected = serverConnected,
                    version = version
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val message = when (e.code()) {
                    401, 403 -> "Chave de API do slskd inválida ou sem permissão (HTTP ${e.code()})."
                    404 -> "Endpoint do slskd não encontrado (HTTP 404). Verifique a URL."
                    else -> "Erro ao conectar ao slskd (HTTP ${e.code()})."
                }
                SlskdConnectionResult.Error(message)
            } catch (e: IOException) {
                SlskdConnectionResult.Error(
                    "Não foi possível alcançar o slskd: ${e.message ?: "verifique o endereço e a rede."}"
                )
            } catch (e: Exception) {
                SlskdConnectionResult.Error(
                    "Falha inesperada ao testar conexão com o slskd: ${e.message ?: "erro desconhecido."}"
                )
            }
        }

    override suspend fun searchAlbums(
        query: String,
        qualityFilter: SlskdQualityFilter
    ): Result<List<SlskdAlbumResult>> = withContext(ioDispatcher) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return@withContext Result.success(emptyList())
        }

        val config = configProvider()
        if (!config.isConfigured) {
            return@withContext if (isDemoModeProvider()) {
                Result.success(buildDemoSearchResults(trimmedQuery, qualityFilter))
            } else {
                Result.failure(
                    IllegalStateException("Configure o slskd em Ajustes para buscar álbuns no Soulseek.")
                )
            }
        }

        val baseUrl = normalizeBaseUrl(config.baseUrl)
        val apiKey = config.apiKey.trim()

        var searchId: String? = null
        try {
            val created = slskdApi.startSearch(
                url = "$baseUrl/api/v0/searches",
                apiKey = apiKey,
                body = SlskdCreateSearchRequest(
                    searchText = trimmedQuery,
                    searchTimeout = DEFAULT_SEARCH_TIMEOUT_MS
                )
            )
            searchId = created.id.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(
                    IllegalStateException("O slskd não retornou um identificador de busca válido.")
                )

            val encodedSearchId = encodePathSegment(searchId)
            val searchUrl = "$baseUrl/api/v0/searches/$encodedSearchId"
            val startedAtMs = clockMs()
            var latest = created

            if (latest.isComplete && latest.responses.isEmpty()) {
                latest = slskdApi.getSearch(
                    url = searchUrl,
                    apiKey = apiKey,
                    includeResponses = true
                )
            } else {
                while (!latest.isComplete && (clockMs() - startedAtMs) < maxPollDurationMs) {
                    delay(pollIntervalMs)
                    latest = slskdApi.getSearch(
                        url = searchUrl,
                        apiKey = apiKey,
                        includeResponses = true
                    )
                }
            }

            val rawResponses = latest.responses.map { it.toRawPeerResponse() }
            Result.success(SlskdAlbumGrouper.groupAndRank(rawResponses, qualityFilter))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            val idToDelete = searchId
            if (idToDelete != null) {
                withContext(NonCancellable) {
                    runCatching {
                        slskdApi.deleteSearch(
                            url = "$baseUrl/api/v0/searches/${encodePathSegment(idToDelete)}",
                            apiKey = apiKey
                        )
                    }
                }
            }
        }
    }

    override suspend fun enqueueAlbumDownload(album: SlskdAlbumResult): Result<Unit> =
        withContext(ioDispatcher) {
            if (album.files.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("O álbum selecionado não possui arquivos para download.")
                )
            }

            val config = configProvider()
            if (!config.isConfigured) {
                return@withContext if (isDemoModeProvider()) {
                    enqueueDemoAlbum(album)
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException("Configure o slskd em Ajustes para enviar downloads.")
                    )
                }
            }

            val baseUrl = normalizeBaseUrl(config.baseUrl)
            val apiKey = config.apiKey.trim()
            val encodedUsername = encodePathSegment(album.username)
            val payload = album.files.map { file ->
                SlskdEnqueueFileRequest(
                    filename = file.filename,
                    size = file.sizeBytes
                )
            }

            try {
                val response = slskdApi.enqueueDownloads(
                    url = "$baseUrl/api/v0/transfers/downloads/$encodedUsername",
                    apiKey = apiKey,
                    files = payload
                )
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException("Falha ao enviar download para o slskd (HTTP ${response.code()}).")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getActiveDownloads(): Result<List<SlskdTransferItem>> =
        withContext(ioDispatcher) {
            val config = configProvider()
            if (!config.isConfigured) {
                return@withContext if (isDemoModeProvider()) {
                    Result.success(pollDemoTransfers())
                } else {
                    Result.success(emptyList())
                }
            }

            val baseUrl = normalizeBaseUrl(config.baseUrl)
            val apiKey = config.apiKey.trim()

            try {
                val users = slskdApi.getDownloads(
                    url = "$baseUrl/api/v0/transfers/downloads",
                    apiKey = apiKey
                )
                val items = users.flatMap { user ->
                    user.directories.flatMap { dir ->
                        dir.files.map { file ->
                            file.toTransferItem(fallbackUsername = user.username)
                        }
                    }
                }
                Result.success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun enqueueDemoAlbum(album: SlskdAlbumResult) {
        demoMutex.withLock {
            for (file in album.files) {
                val transferId = "demo::${album.username}::${file.filename}"
                if (demoTransfers.any { it.id == transferId }) continue
                demoTransfers.add(
                    SlskdTransferItem(
                        id = transferId,
                        username = album.username,
                        filename = file.filename,
                        displayName = extractFileName(file.filename),
                        state = "InProgress",
                        percentComplete = 15f,
                        sizeBytes = file.sizeBytes,
                        bytesTransferred = (file.sizeBytes * 0.15).toLong(),
                        isCompleted = false,
                        isFailed = false,
                        isInProgress = true
                    )
                )
            }
        }
    }

    private suspend fun pollDemoTransfers(): List<SlskdTransferItem> = demoMutex.withLock {
        val updated = demoTransfers.map { item ->
            if (item.isCompleted || item.isFailed) {
                item
            } else {
                val nextPercent = (item.percentComplete + 30f).coerceAtMost(100f)
                val completed = nextPercent >= 100f
                item.copy(
                    state = if (completed) "Completed, Succeeded" else "InProgress",
                    percentComplete = nextPercent,
                    bytesTransferred = if (completed) item.sizeBytes else (item.sizeBytes * (nextPercent / 100f)).toLong(),
                    isCompleted = completed,
                    isFailed = false,
                    isInProgress = !completed
                )
            }
        }
        demoTransfers.clear()
        demoTransfers.addAll(updated)
        updated
    }

    private fun buildDemoSearchResults(
        query: String,
        qualityFilter: SlskdQualityFilter
    ): List<SlskdAlbumResult> {
        val parts = query.split(" - ", limit = 2)
        val artist = if (parts.size == 2) parts[0].trim() else query.substringBefore(" ").ifBlank { "Artista Demo" }
        val albumTitle = if (parts.size == 2) parts[1].trim() else query

        val responses = listOf(
            RawPeerSearchResponse(
                username = "audiophile_br",
                hasFreeUploadSlot = true,
                queueLength = 0,
                uploadSpeedBytesPerSec = 4_800_000L,
                files = (1..10).map { track ->
                    val num = track.toString().padStart(2, '0')
                    SlskdRemoteFile(
                        filename = "Music\\$artist\\2023 - $albumTitle [FLAC 24-bit]\\$num - Faixa $num.flac",
                        sizeBytes = 68_000_000L,
                        bitRateKbps = 2400,
                        sampleRateHz = 96_000,
                        bitDepth = 24
                    )
                }
            ),
            RawPeerSearchResponse(
                username = "vinyl_collector",
                hasFreeUploadSlot = true,
                queueLength = 2,
                uploadSpeedBytesPerSec = 2_100_000L,
                files = (1..10).map { track ->
                    val num = track.toString().padStart(2, '0')
                    SlskdRemoteFile(
                        filename = "FLAC/$artist/$albumTitle [FLAC]/$num - Faixa $num.flac",
                        sizeBytes = 34_000_000L,
                        bitRateKbps = 980,
                        sampleRateHz = 44_100,
                        bitDepth = 16
                    )
                }
            ),
            RawPeerSearchResponse(
                username = "mp3_vault_320",
                hasFreeUploadSlot = false,
                queueLength = 12,
                uploadSpeedBytesPerSec = 1_200_000L,
                files = (1..10).map { track ->
                    val num = track.toString().padStart(2, '0')
                    SlskdRemoteFile(
                        filename = "Downloads/$artist - $albumTitle [MP3 320]/$num - Faixa $num.mp3",
                        sizeBytes = 9_500_000L,
                        bitRateKbps = 320,
                        sampleRateHz = 44_100,
                        bitDepth = null
                    )
                }
            )
        )

        return SlskdAlbumGrouper.groupAndRank(responses, qualityFilter)
    }

    private fun SlskdSearchResponseDto.toRawPeerResponse(): RawPeerSearchResponse {
        return RawPeerSearchResponse(
            username = username,
            hasFreeUploadSlot = hasFreeUploadSlot,
            queueLength = queueLength,
            uploadSpeedBytesPerSec = uploadSpeed,
            files = files
                .filter { !it.isLocked && it.filename.isNotBlank() }
                .map { dto ->
                    SlskdRemoteFile(
                        filename = dto.filename,
                        sizeBytes = dto.size,
                        bitRateKbps = dto.bitRate,
                        sampleRateHz = dto.sampleRate,
                        bitDepth = dto.bitDepth
                    )
                }
        )
    }

    private fun SlskdTransferFileDto.toTransferItem(fallbackUsername: String): SlskdTransferItem {
        val resolvedUser = username.ifBlank { fallbackUsername }
        val normalizedState = state.lowercase(Locale.ROOT)
        val isFailed = "errored" in normalizedState ||
            "rejected" in normalizedState ||
            "timedout" in normalizedState ||
            "cancelled" in normalizedState ||
            "aborted" in normalizedState
        val isCompleted = !isFailed && (
            "succeeded" in normalizedState ||
                "completed" in normalizedState
            )
        val isInProgress = !isFailed && !isCompleted && (
            "inprogress" in normalizedState ||
                "initializing" in normalizedState ||
                "requested" in normalizedState ||
                "queued" in normalizedState
            )

        return SlskdTransferItem(
            id = id.ifBlank { "$resolvedUser::$filename" },
            username = resolvedUser,
            filename = filename,
            displayName = extractFileName(filename),
            state = state,
            percentComplete = percentComplete.toFloat().coerceIn(0f, 100f),
            sizeBytes = size.coerceAtLeast(0L),
            bytesTransferred = bytesTransferred.coerceAtLeast(0L),
            isCompleted = isCompleted,
            isFailed = isFailed,
            isInProgress = isInProgress
        )
    }

    private fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

    private fun extractFileName(path: String): String {
        val lastSeparator = maxOf(path.lastIndexOf('\\'), path.lastIndexOf('/'))
        return if (lastSeparator >= 0 && lastSeparator < path.lastIndex) {
            path.substring(lastSeparator + 1)
        } else {
            path
        }
    }

    companion object {
        private const val DEFAULT_POLL_INTERVAL_MS = 800L
        private const val DEFAULT_MAX_POLL_DURATION_MS = 12_000L
        private const val DEFAULT_SEARCH_TIMEOUT_MS = 10_000
    }
}
