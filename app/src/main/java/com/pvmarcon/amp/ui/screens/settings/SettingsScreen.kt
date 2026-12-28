package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.BuildConfig
import com.pvmarcon.amp.domain.model.ReplayGainMode
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.ui.components.UpdateAvailableBanner
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular
import java.util.Locale

private data class QualityPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val profile: TranscodingProfile
)

private val QualityPresets: List<QualityPreset> = listOf(
    QualityPreset(
        id = "original",
        title = "Original (FLAC)",
        subtitle = "Sem transcodificação · máxima fidelidade",
        profile = TranscodingProfile(format = "raw", maxBitRateKbps = 0)
    ),
    QualityPreset(
        id = "opus_192",
        title = "Opus 192 kbps",
        subtitle = "Alta qualidade com economia de banda",
        profile = TranscodingProfile(format = "opus", maxBitRateKbps = 192)
    ),
    QualityPreset(
        id = "mp3_128",
        title = "MP3 128 kbps",
        subtitle = "Economia de dados móveis",
        profile = TranscodingProfile(format = "mp3", maxBitRateKbps = 128)
    )
)

private data class ReplayGainOption(
    val mode: ReplayGainMode,
    val id: String,
    val title: String,
    val subtitle: String
)

private val ReplayGainOptions: List<ReplayGainOption> = listOf(
    ReplayGainOption(
        mode = ReplayGainMode.OFF,
        id = "off",
        title = "Desativado",
        subtitle = "Mantém o volume original de cada faixa"
    ),
    ReplayGainOption(
        mode = ReplayGainMode.TRACK,
        id = "track",
        title = "Faixa",
        subtitle = "Equilibra o volume individualmente por música"
    ),
    ReplayGainOption(
        mode = ReplayGainMode.ALBUM,
        id = "album",
        title = "Álbum",
        subtitle = "Preserva a dinâmica original entre faixas do álbum"
    )
)

private data class CacheLimitOption(
    val limitMb: Int,
    val label: String
)

private val CacheLimitOptions: List<CacheLimitOption> = listOf(
    CacheLimitOption(limitMb = 512, label = "512 MB"),
    CacheLimitOption(limitMb = 1024, label = "1 GB"),
    CacheLimitOption(limitMb = 2048, label = "2 GB")
)

private fun formatBytesPtBr(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val ptBr = Locale("pt", "BR")
    return when {
        safe >= 1_073_741_824L -> String.format(ptBr, "%.1f GB", safe / 1_073_741_824.0)
        safe >= 1_048_576L -> String.format(ptBr, "%.1f MB", safe / 1_048_576.0)
        safe >= 1024L -> String.format(ptBr, "%.0f KB", safe / 1024.0)
        else -> "$safe B"
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDisconnected: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val serverConfig by viewModel.serverConfig.collectAsStateWithLifecycle()
    val activeEndpointInfo by viewModel.activeEndpointInfo.collectAsStateWithLifecycle()
    val streamQuality by viewModel.streamQuality.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val isCheckingLocalConnection by viewModel.isCheckingLocalConnection.collectAsStateWithLifecycle()
    val endpointMessage by viewModel.endpointMessage.collectAsStateWithLifecycle()
    val isClearingStorage by viewModel.isClearingStorage.collectAsStateWithLifecycle()
    val storageMessage by viewModel.storageMessage.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current

    var localUrlInput by rememberSaveable(serverConfig?.localBaseUrl) {
        mutableStateOf(serverConfig?.localBaseUrl.orEmpty())
    }
    var showClearDownloadsDialog by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AmpColors.TextPrimary,
        unfocusedTextColor = AmpColors.TextPrimary,
        disabledTextColor = AmpColors.TextSecondary,
        focusedContainerColor = AmpColors.Canvas.copy(alpha = 0.35f),
        unfocusedContainerColor = AmpColors.Canvas.copy(alpha = 0.35f),
        cursorColor = AmpColors.TextPrimary,
        focusedBorderColor = AmpColors.TextSecondary,
        unfocusedBorderColor = AmpColors.Hairline,
        focusedPlaceholderColor = AmpColors.TextTertiary,
        unfocusedPlaceholderColor = AmpColors.TextTertiary
    )

    if (showClearDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showClearDownloadsDialog = false },
            containerColor = AmpColors.Surface1,
            titleContentColor = AmpColors.TextPrimary,
            textContentColor = AmpColors.TextSecondary,
            title = {
                Text(
                    text = "Remover downloads",
                    style = AmpTextStyles.Headline
                )
            },
            text = {
                Text(
                    text = "Todas as faixas baixadas serão excluídas deste dispositivo. Você poderá baixá-las novamente quando quiser.",
                    style = AmpTextStyles.Subhead
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDownloadsDialog = false
                        viewModel.clearAllDownloads()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .testTag("settings_confirm_clear_downloads")
                ) {
                    Text(
                        text = "Excluir",
                        style = AmpTextStyles.Headline,
                        color = AmpColors.Error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDownloadsDialog = false },
                    modifier = Modifier
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .testTag("settings_cancel_clear_downloads")
                ) {
                    Text(
                        text = "Cancelar",
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextSecondary
                    )
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(
            start = AmpSpacing.Md,
            end = AmpSpacing.Md,
            top = AmpSpacing.Xs,
            bottom = contentBottomPadding + AmpSpacing.Xl
        ),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Lg)
    ) {
        item(key = "settings_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(AmpSpacing.TouchTargetMin)
                        .testTag("settings_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = AmpColors.TextPrimary
                    )
                }
                Text(
                    text = "Ajustes",
                    style = AmpTextStyles.Title1,
                    color = AmpColors.TextPrimary
                )
            }
        }

        // Server & Auto-Switch section
        item(key = "settings_server", contentType = "section_card") {
            SettingsSectionCard(title = "Servidor e auto-switch") {
                val isDemo = serverConfig?.isDemoMode == true
                val statusColor = if (isDemo) AmpColors.Warning else AmpColors.Success
                val statusTitle = if (isDemo) {
                    "Modo Demo ativo"
                } else {
                    serverConfig?.baseUrl?.ifBlank { "Servidor não conectado" } ?: "Servidor não conectado"
                }
                val statusSubtitle = if (isDemo) {
                    "Catálogo local para testes sem servidor externo"
                } else {
                    serverConfig?.username?.takeIf { it.isNotBlank() }?.let { "Usuário: $it" }
                        ?: "Conectado via OpenSubsonic"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusTitle,
                            style = AmpTextStyles.Headline,
                            color = AmpColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusSubtitle,
                            style = AmpTextStyles.Footnote,
                            color = AmpColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isDemo && activeEndpointInfo != null) {
                    val isLocal = activeEndpointInfo!!.isUsingLocal
                    val badgeLabel = if (isLocal) "Usando URL local" else "Usando URL externa"
                    val badgeTint = if (isLocal) AmpColors.Success else AmpColors.TextSecondary

                    Row(
                        modifier = Modifier
                            .clip(AmpRadii.PillShape)
                            .background(
                                if (isLocal) AmpColors.Success.copy(alpha = 0.14f) else AmpColors.Surface2
                            )
                            .border(
                                width = 1.dp,
                                color = if (isLocal) AmpColors.Success.copy(alpha = 0.4f) else AmpColors.Hairline,
                                shape = AmpRadii.PillShape
                            )
                            .padding(horizontal = AmpSpacing.Sm, vertical = 6.dp)
                            .testTag("settings_active_endpoint_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(badgeTint)
                        )
                        Text(
                            text = badgeLabel,
                            style = AmpTextStyles.Caption1.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isLocal) AmpColors.Success else AmpColors.TextPrimary
                        )
                    }
                }

                if (!isDemo && serverConfig != null) {
                    HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                        Text(
                            text = "URL local (Wi-Fi)",
                            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                            color = AmpColors.TextPrimary
                        )
                        OutlinedTextField(
                            value = localUrlInput,
                            onValueChange = { localUrlInput = it },
                            singleLine = true,
                            textStyle = AmpTextStyles.Body,
                            placeholder = {
                                Text(
                                    text = "http://192.168.1.10:4533",
                                    style = AmpTextStyles.Body
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            shape = AmpRadii.SmallShape,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_local_url_field")
                        )
                    }

                    Button(
                        onClick = { viewModel.saveLocalBaseUrl(localUrlInput) },
                        shape = AmpRadii.MediumShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmpColors.Surface2,
                            contentColor = AmpColors.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AmpSpacing.TouchTargetMin)
                            .testTag("settings_save_local_url")
                    ) {
                        Text(text = "Salvar URL local", style = AmpTextStyles.Headline)
                    }

                    SettingsSwitchRow(
                        title = "Trocar automaticamente no Wi-Fi",
                        subtitle = "Usa a URL local quando conectado à rede doméstica.",
                        checked = serverConfig?.autoSwitchLocalUrl ?: true,
                        onCheckedChange = viewModel::updateAutoSwitchLocalUrl,
                        accentColor = dynamicColors.accent,
                        testTag = "settings_autoswitch_toggle"
                    )

                    OutlinedButton(
                        onClick = viewModel::verifyLocalConnection,
                        enabled = !isCheckingLocalConnection,
                        shape = AmpRadii.MediumShape,
                        border = BorderStroke(1.dp, AmpColors.Hairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AmpColors.Surface2,
                            contentColor = AmpColors.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AmpSpacing.TouchTargetMin)
                            .testTag("settings_verify_local_connection")
                    ) {
                        if (isCheckingLocalConnection) {
                            CircularProgressIndicator(
                                color = dynamicColors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                            Text(text = "Verificando…", style = AmpTextStyles.Headline)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                            Text(text = "Verificar conexão local", style = AmpTextStyles.Headline)
                        }
                    }

                    if (!endpointMessage.isNullOrBlank()) {
                        Text(
                            text = endpointMessage!!,
                            style = AmpTextStyles.Footnote,
                            color = dynamicColors.accent,
                            modifier = Modifier.testTag("settings_endpoint_message")
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)
                }

                if (!syncMessage.isNullOrBlank()) {
                    Text(
                        text = syncMessage!!,
                        style = AmpTextStyles.Footnote,
                        color = dynamicColors.accent
                    )
                }

                Button(
                    onClick = viewModel::syncLibrary,
                    enabled = !isSyncing,
                    shape = AmpRadii.MediumShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmpColors.Surface2,
                        contentColor = AmpColors.TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AmpSpacing.TouchTargetMin)
                        .testTag("settings_sync_library")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = dynamicColors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                        Text(text = "Sincronizando…", style = AmpTextStyles.Headline)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                        Text(text = "Sincronizar biblioteca", style = AmpTextStyles.Headline)
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.disconnect(onDisconnected) },
                    shape = AmpRadii.MediumShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AmpColors.Error
                    ),
                    border = BorderStroke(1.dp, AmpColors.Error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AmpSpacing.TouchTargetMin)
                        .testTag("settings_disconnect")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(text = "Desconectar", style = AmpTextStyles.Headline)
                }
            }
        }

        // Audio quality & transcoding section
        item(key = "settings_quality", contentType = "section_card") {
            SettingsSectionCard(title = "Qualidade e transcodificação") {
                QualitySelectorGroup(
                    groupLabel = "Wi-Fi",
                    selectedProfile = streamQuality.wifiProfile,
                    onSelect = viewModel::updateWifiProfile,
                    testTagPrefix = "settings_wifi"
                )

                HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                QualitySelectorGroup(
                    groupLabel = "Dados móveis",
                    selectedProfile = streamQuality.cellularProfile,
                    onSelect = viewModel::updateCellularProfile,
                    testTagPrefix = "settings_cellular"
                )

                HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                QualitySelectorGroup(
                    groupLabel = "Downloads offline",
                    selectedProfile = streamQuality.downloadProfile,
                    onSelect = viewModel::updateDownloadProfile,
                    testTagPrefix = "settings_download"
                )

                HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                ReplayGainSelectorGroup(
                    selectedMode = streamQuality.replayGainMode,
                    onSelect = viewModel::updateReplayGainMode
                )

                HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                CrossfadeSelectorGroup(
                    selectedSeconds = streamQuality.crossfadeSeconds,
                    onSelect = viewModel::setCrossfadeSeconds
                )
            }
        }

        // Storage & offline section
        item(key = "settings_storage", contentType = "section_card") {
            SettingsSectionCard(title = "Armazenamento e offline") {
                val downloadedCountLabel = if (storageStats.downloadedCount == 1) {
                    "1 faixa baixada"
                } else {
                    "${storageStats.downloadedCount} faixas baixadas"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AmpRadii.SmallShape)
                        .background(AmpColors.Canvas.copy(alpha = 0.35f))
                        .border(1.dp, AmpColors.Hairline, AmpRadii.SmallShape)
                        .padding(AmpSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
                ) {
                    Text(
                        text = "$downloadedCountLabel · ${formatBytesPtBr(storageStats.downloadedBytes)}",
                        style = AmpTextStyles.Subhead.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = AmpColors.TextPrimary,
                        modifier = Modifier.testTag("settings_downloaded_stats")
                    )
                    Text(
                        text = "Cache de streaming · ${formatBytesPtBr(storageStats.streamCacheBytes)}",
                        style = AmpTextStyles.Footnote.tabular(),
                        color = AmpColors.TextSecondary,
                        modifier = Modifier.testTag("settings_cache_stats")
                    )
                }

                SettingsSwitchRow(
                    title = "Modo somente offline",
                    subtitle = "Reproduz apenas faixas já baixadas no dispositivo.",
                    checked = streamQuality.offlineOnlyMode,
                    onCheckedChange = viewModel::updateOfflineOnlyMode,
                    accentColor = dynamicColors.accent,
                    testTag = "settings_offline_only_toggle"
                )

                SettingsSwitchRow(
                    title = "Baixar apenas no Wi-Fi",
                    subtitle = "Evita consumo de dados móveis ao baixar músicas.",
                    checked = streamQuality.downloadWifiOnly,
                    onCheckedChange = viewModel::updateDownloadWifiOnly,
                    accentColor = dynamicColors.accent,
                    testTag = "settings_download_wifi_only_toggle"
                )

                HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

                CacheLimitSelectorGroup(
                    selectedLimitMb = streamQuality.streamCacheLimitMb,
                    onSelect = viewModel::updateStreamCacheLimitMb
                )

                if (!storageMessage.isNullOrBlank()) {
                    Text(
                        text = storageMessage!!,
                        style = AmpTextStyles.Footnote,
                        color = dynamicColors.accent,
                        modifier = Modifier.testTag("settings_storage_message")
                    )
                }

                Button(
                    onClick = viewModel::clearStreamCache,
                    enabled = !isClearingStorage,
                    shape = AmpRadii.MediumShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmpColors.Surface2,
                        contentColor = AmpColors.TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AmpSpacing.TouchTargetMin)
                        .testTag("settings_clear_cache")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(text = "Limpar cache", style = AmpTextStyles.Headline)
                }

                OutlinedButton(
                    onClick = { showClearDownloadsDialog = true },
                    enabled = !isClearingStorage,
                    shape = AmpRadii.MediumShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AmpColors.Error
                    ),
                    border = BorderStroke(1.dp, AmpColors.Error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AmpSpacing.TouchTargetMin)
                        .testTag("settings_clear_downloads")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(text = "Remover downloads", style = AmpTextStyles.Headline)
                }
            }
        }

        // Updates section
        item(key = "settings_updates", contentType = "section_card") {
            SettingsSectionCard(title = "Atualizações") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Versão instalada",
                        style = AmpTextStyles.Body,
                        color = AmpColors.TextPrimary
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = AmpTextStyles.Subhead.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = AmpColors.TextSecondary,
                        modifier = Modifier.testTag("settings_version_name")
                    )
                }

                val updateStatusText = when (val state = updateState) {
                    is UpdateState.Idle -> "Verifique se há novas versões publicadas no GitHub."
                    is UpdateState.Checking -> "Verificando atualizações…"
                    is UpdateState.UpToDate -> "Você já está na versão mais recente."
                    is UpdateState.Available -> "Nova versão disponível: ${state.release.tagName}"
                    is UpdateState.Downloading -> {
                        val pct = (state.progress.coerceIn(0f, 1f) * 100).toInt()
                        "Baixando ${state.release.tagName}… $pct%"
                    }
                    is UpdateState.ReadyToInstall -> "Atualização ${state.release.tagName} pronta para instalar."
                    is UpdateState.Error -> state.message
                }

                Text(
                    text = updateStatusText,
                    style = AmpTextStyles.Footnote.tabular(),
                    color = if (updateState is UpdateState.Error) AmpColors.Error else AmpColors.TextSecondary,
                    modifier = Modifier.testTag("settings_update_status")
                )

                if (updateState is UpdateState.Available ||
                    updateState is UpdateState.Downloading ||
                    updateState is UpdateState.ReadyToInstall
                ) {
                    UpdateAvailableBanner(
                        updateState = updateState,
                        onClick = onOpenUpdateSheet
                    )
                }

                Button(
                    onClick = { viewModel.checkForUpdates(onUpdateAvailable = onOpenUpdateSheet) },
                    enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
                    shape = AmpRadii.MediumShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = dynamicColors.accent,
                        contentColor = dynamicColors.onAccent,
                        disabledContainerColor = AmpColors.Surface2,
                        disabledContentColor = AmpColors.TextTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AmpSpacing.TouchTargetMin)
                        .testTag("settings_check_updates")
                ) {
                    if (updateState is UpdateState.Checking) {
                        CircularProgressIndicator(
                            color = dynamicColors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                        Text(text = "Verificando…", style = AmpTextStyles.Headline)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                        Text(text = "Verificar atualizações", style = AmpTextStyles.Headline)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = title,
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            modifier = Modifier.padding(horizontal = AmpSpacing.Xxs)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AmpRadii.MediumShape)
                .background(AmpColors.Surface1)
                .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
                .padding(AmpSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.SmallShape)
            .clickable(
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = AmpSpacing.Xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                color = AmpColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = AmpColors.TextSecondary,
                uncheckedTrackColor = AmpColors.Surface3,
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun QualitySelectorGroup(
    groupLabel: String,
    selectedProfile: TranscodingProfile,
    onSelect: (TranscodingProfile) -> Unit,
    testTagPrefix: String
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = groupLabel,
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        QualityPresets.forEach { preset ->
            val isSelected = selectedProfile.format.equals(preset.profile.format, ignoreCase = true) &&
                selectedProfile.maxBitRateKbps == preset.profile.maxBitRateKbps

            SettingsRadioOptionRow(
                title = preset.title,
                subtitle = preset.subtitle,
                isSelected = isSelected,
                accentColor = dynamicColors.accent,
                onClick = { onSelect(preset.profile) },
                testTag = "${testTagPrefix}_${preset.id}"
            )
        }
    }
}

@Composable
private fun ReplayGainSelectorGroup(
    selectedMode: ReplayGainMode,
    onSelect: (ReplayGainMode) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = "ReplayGain",
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        ReplayGainOptions.forEach { option ->
            SettingsRadioOptionRow(
                title = option.title,
                subtitle = option.subtitle,
                isSelected = selectedMode == option.mode,
                accentColor = dynamicColors.accent,
                onClick = { onSelect(option.mode) },
                testTag = "settings_replaygain_${option.id}"
            )
        }
    }
}

@Composable
private fun CrossfadeSelectorGroup(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val offSelected = selectedSeconds <= 0
    val timedOptions = listOf(3, 5, 8, 10)

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Crossfade entre faixas",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary
            )
            Text(
                text = "Transição suave de volume entre faixas",
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .clip(AmpRadii.SmallShape)
                .background(if (offSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
                .border(
                    width = 1.dp,
                    color = if (offSelected) dynamicColors.accent.copy(alpha = 0.7f) else AmpColors.Hairline,
                    shape = AmpRadii.SmallShape
                )
                .semantics(mergeDescendants = true) { selected = offSelected }
                .clickable(
                    role = Role.RadioButton,
                    onClick = { onSelect(0) }
                )
                .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
                .testTag("settings_crossfade_option_0"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Desativado",
                style = AmpTextStyles.Subhead.copy(
                    fontWeight = if (offSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (offSelected) dynamicColors.accent else AmpColors.TextPrimary
            )
            if (offSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selecionado",
                    tint = dynamicColors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            timedOptions.forEach { seconds ->
                val isSelected = selectedSeconds == seconds
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .clip(AmpRadii.SmallShape)
                        .background(if (isSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) dynamicColors.accent.copy(alpha = 0.7f) else AmpColors.Hairline,
                            shape = AmpRadii.SmallShape
                        )
                        .semantics { selected = isSelected }
                        .clickable(
                            role = Role.RadioButton,
                            onClick = { onSelect(seconds) }
                        )
                        .testTag("settings_crossfade_option_$seconds"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${seconds}s",
                        style = AmpTextStyles.Subhead.tabular().copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) dynamicColors.accent else AmpColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CacheLimitSelectorGroup(
    selectedLimitMb: Int,
    onSelect: (Int) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = "Limite de cache",
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            CacheLimitOptions.forEach { option ->
                val isSelected = selectedLimitMb == option.limitMb
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .clip(AmpRadii.SmallShape)
                        .background(if (isSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) dynamicColors.accent.copy(alpha = 0.7f) else AmpColors.Hairline,
                            shape = AmpRadii.SmallShape
                        )
                        .semantics { selected = isSelected }
                        .clickable(
                            role = Role.RadioButton,
                            onClick = { onSelect(option.limitMb) }
                        )
                        .testTag("settings_cache_limit_${option.limitMb}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        style = AmpTextStyles.Subhead.tabular().copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) dynamicColors.accent else AmpColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRadioOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.SmallShape)
            .background(if (isSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
            .border(
                width = 1.dp,
                color = if (isSelected) accentColor.copy(alpha = 0.6f) else AmpColors.Hairline,
                shape = AmpRadii.SmallShape
            )
            .semantics(mergeDescendants = true) {
                selected = isSelected
            }
            .clickable(
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AmpTextStyles.Subhead.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = AmpColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selecionado",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
