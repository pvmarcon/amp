package com.pvmarcon.amp.data.repository

import android.content.Context
import com.pvmarcon.amp.BuildConfig
import com.pvmarcon.amp.data.remote.github.GitHubReleaseApi
import com.pvmarcon.amp.domain.model.AppRelease
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.domain.repository.UpdateRepository
import com.pvmarcon.amp.updater.VersionComparator
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException

@Singleton
class UpdateRepositoryImpl internal constructor(
    private val api: GitHubReleaseApi,
    private val okHttpClient: OkHttpClient,
    private val updatesDirProvider: () -> File,
    private val getDismissedTag: () -> String?,
    private val saveDismissedTag: (String) -> Unit,
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
    private val currentVersion: String = BuildConfig.VERSION_NAME,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : UpdateRepository {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        api: GitHubReleaseApi,
        okHttpClient: OkHttpClient
    ) : this(
        api = api,
        okHttpClient = okHttpClient,
        updatesDirProvider = { File(context.cacheDir, UPDATES_DIR_NAME) },
        getDismissedTag = {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_DISMISSED_TAG, null)
        },
        saveDismissedTag = { tagName ->
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DISMISSED_TAG, tagName)
                .apply()
        },
        githubRepo = BuildConfig.GITHUB_REPO,
        currentVersion = BuildConfig.VERSION_NAME,
        ioDispatcher = Dispatchers.IO
    )

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    override val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    override suspend fun checkForUpdate(force: Boolean): UpdateState {
        _updateState.value = UpdateState.Checking
        return withContext(ioDispatcher) {
            try {
                val repoParts = githubRepo.split('/').filter { it.isNotBlank() }
                if (repoParts.size != 2) {
                    val error = UpdateState.Error("Repositório de atualização inválido.")
                    _updateState.value = error
                    return@withContext error
                }

                val dto = api.getLatestRelease(owner = repoParts[0], repo = repoParts[1])
                if (dto.draft || dto.prerelease) {
                    _updateState.value = UpdateState.UpToDate
                    return@withContext UpdateState.UpToDate
                }

                val apkAsset = dto.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
                }
                if (apkAsset == null) {
                    _updateState.value = UpdateState.UpToDate
                    return@withContext UpdateState.UpToDate
                }

                if (!VersionComparator.isNewer(dto.tagName, currentVersion)) {
                    _updateState.value = UpdateState.UpToDate
                    return@withContext UpdateState.UpToDate
                }

                if (!force && getDismissedTag() == dto.tagName) {
                    _updateState.value = UpdateState.Idle
                    return@withContext UpdateState.Idle
                }

                val sha256Asset = dto.assets.firstOrNull {
                    it.name.equals("${apkAsset.name}.sha256", ignoreCase = true)
                } ?: dto.assets.firstOrNull {
                    it.name.endsWith(".sha256", ignoreCase = true)
                }

                val versionName = dto.tagName.trim().removePrefix("v").removePrefix("V")
                val release = AppRelease(
                    versionName = versionName,
                    tagName = dto.tagName,
                    releaseNotes = dto.body?.trim().orEmpty(),
                    apkDownloadUrl = apkAsset.browserDownloadUrl,
                    sha256DownloadUrl = sha256Asset?.browserDownloadUrl?.takeIf { it.isNotBlank() },
                    htmlUrl = dto.htmlUrl,
                    publishedAt = dto.publishedAt
                )

                val available = UpdateState.Available(release)
                _updateState.value = available
                available
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 404) {
                    _updateState.value = UpdateState.UpToDate
                    UpdateState.UpToDate
                } else {
                    val error = UpdateState.Error("Não foi possível verificar atualizações (HTTP ${e.code()}).")
                    _updateState.value = error
                    error
                }
            } catch (e: Exception) {
                val error = UpdateState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Não foi possível verificar atualizações."
                )
                _updateState.value = error
                error
            }
        }
    }

    override suspend fun downloadUpdate(release: AppRelease) {
        _updateState.value = UpdateState.Downloading(release = release, progress = 0f)
        withContext(ioDispatcher) {
            val updatesDir = updatesDirProvider()
            if (!updatesDir.exists()) {
                updatesDir.mkdirs()
            }
            val safeVersion = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val apkFile = File(updatesDir, "amp-$safeVersion.apk")

            try {
                if (apkFile.exists()) {
                    apkFile.delete()
                }

                val apkRequest = Request.Builder()
                    .url(release.apkDownloadUrl)
                    .build()

                val computedSha256 = okHttpClient.newCall(apkRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Falha no download do APK (HTTP ${response.code}).")
                    }
                    val body = response.body
                        ?: throw IllegalStateException("Resposta vazia ao baixar o APK.")

                    val totalBytes = body.contentLength()
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytesDownloaded = 0L
                    var lastReportedProgress = 0f

                    body.byteStream().use { input ->
                        FileOutputStream(apkFile).use { output ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                bytesDownloaded += read

                                if (totalBytes > 0L) {
                                    val progress = (bytesDownloaded.toFloat() / totalBytes.toFloat())
                                        .coerceIn(0f, 1f)
                                    if (progress - lastReportedProgress >= 0.01f || progress >= 1f) {
                                        lastReportedProgress = progress
                                        _updateState.value = UpdateState.Downloading(
                                            release = release,
                                            progress = progress
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    digest.digest().toHexString()
                }

                val sha256Url = release.sha256DownloadUrl
                if (sha256Url != null) {
                    val expectedSha256 = fetchExpectedSha256(sha256Url)
                    if (expectedSha256 == null || !expectedSha256.equals(computedSha256, ignoreCase = true)) {
                        apkFile.delete()
                        _updateState.value = UpdateState.Error(
                            "Falha na verificação de integridade (SHA-256) do APK."
                        )
                        return@withContext
                    }
                }

                _updateState.value = UpdateState.ReadyToInstall(
                    release = release,
                    apkFilePath = apkFile.absolutePath
                )
            } catch (e: CancellationException) {
                apkFile.delete()
                throw e
            } catch (e: Exception) {
                apkFile.delete()
                _updateState.value = UpdateState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Erro ao baixar a atualização."
                )
            }
        }
    }

    override suspend fun dismissUpdate(tagName: String) {
        saveDismissedTag(tagName)
        val current = _updateState.value
        if (current is UpdateState.Available && current.release.tagName == tagName) {
            _updateState.value = UpdateState.Idle
        }
    }

    override fun resetState() {
        _updateState.value = UpdateState.Idle
    }

    private fun fetchExpectedSha256(url: String): String? {
        val request = Request.Builder().url(url).build()
        return okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string()?.trim() ?: return null
            val token = text.split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return null
            token.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private companion object {
        const val PREFS_NAME = "amp_updater_prefs"
        const val KEY_DISMISSED_TAG = "dismissed_tag"
        const val UPDATES_DIR_NAME = "updates"
    }
}
