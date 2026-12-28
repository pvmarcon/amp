package com.pvmarcon.amp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.pvmarcon.amp.domain.model.AppRelease
import com.pvmarcon.amp.domain.model.PlaybackState
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.domain.repository.ServerRepository
import com.pvmarcon.amp.domain.repository.UpdateRepository
import com.pvmarcon.amp.player.AmpPlayerController
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor
import com.pvmarcon.amp.updater.ApkInstaller
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AmpAppViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val serverRepository: ServerRepository,
    private val playerController: AmpPlayerController,
    private val updateRepository: UpdateRepository,
    private val apkInstaller: ApkInstaller
) : ViewModel() {

    private val _serverConfig = MutableStateFlow<ServerConfig?>(null)
    val serverConfig: StateFlow<ServerConfig?> = _serverConfig.asStateFlow()

    private val _isConfigLoaded = MutableStateFlow(false)
    val isConfigLoaded: StateFlow<Boolean> = _isConfigLoaded.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    val updateState: StateFlow<UpdateState> = updateRepository.updateState

    private val _dynamicPalette = MutableStateFlow(DynamicAlbumPalette.Default)
    val dynamicPalette: StateFlow<DynamicAlbumPalette> = _dynamicPalette.asStateFlow()

    init {
        observeServerConfig()
        observeDynamicPalette()
        checkForUpdateOnStartup()
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            serverRepository.serverConfig.collect { config ->
                _serverConfig.value = config
                _isConfigLoaded.value = true
            }
        }
    }

    private fun observeDynamicPalette() {
        viewModelScope.launch {
            playerController.playbackState
                .map { it.currentSong?.coverArtId }
                .distinctUntilChanged()
                .collect { coverArtId ->
                    _dynamicPalette.value = resolvePaletteForCover(coverArtId)
                }
        }
    }

    private fun checkForUpdateOnStartup() {
        viewModelScope.launch {
            runCatching { updateRepository.checkForUpdate(force = false) }
        }
    }

    private suspend fun resolvePaletteForCover(coverArtId: String?): DynamicAlbumPalette {
        if (coverArtId.isNullOrBlank()) return DynamicAlbumPalette.Default

        DynamicAlbumThemeExtractor.cachedOrNull(coverArtId)?.let { return it }

        if (coverArtId.startsWith("demo-cover-")) {
            return DynamicAlbumThemeExtractor.paletteForDemoCover(coverArtId)
        }

        val url = serverRepository.buildCoverArtUrl(coverArtId, sizePx = 256)
            ?: return DynamicAlbumPalette.Default

        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(appContext)
                val request = ImageRequest.Builder(appContext)
                    .data(url)
                    .size(200)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                (result as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        }

        return DynamicAlbumThemeExtractor.extractFromBitmap(coverArtId, bitmap)
    }

    fun playPause() = playerController.playPause()

    fun skipNext() = playerController.skipNext()

    fun skipPrevious() = playerController.skipPrevious()

    fun checkForUpdate(force: Boolean = true) {
        viewModelScope.launch {
            updateRepository.checkForUpdate(force = force)
        }
    }

    fun downloadUpdate(release: AppRelease) {
        viewModelScope.launch {
            updateRepository.downloadUpdate(release)
        }
    }

    fun dismissUpdate(tagName: String) {
        viewModelScope.launch {
            updateRepository.dismissUpdate(tagName)
        }
    }

    fun resetUpdateState() {
        updateRepository.resetState()
    }

    fun launchApkInstall(context: Context, apkFilePath: String): Boolean =
        apkInstaller.launchInstall(context, apkFilePath)

    fun buildCoverArtUrl(coverArtId: String?, sizePx: Int = 600): String? =
        serverRepository.buildCoverArtUrl(coverArtId, sizePx)
}
