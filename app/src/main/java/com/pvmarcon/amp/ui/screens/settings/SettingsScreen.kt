package com.pvmarcon.amp.ui.screens.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.BuildConfig
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.ui.components.UpdateAvailableBanner
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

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

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDisconnected: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val serverConfig by viewModel.serverConfig.collectAsStateWithLifecycle()
    val streamQuality by viewModel.streamQuality.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current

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

        // Server section
        item(key = "settings_server", contentType = "section_card") {
            SettingsSectionCard(title = "Servidor") {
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
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmpColors.Error.copy(alpha = 0.45f)),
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

        // Audio quality section (Phase 3 transcoding profiles)
        item(key = "settings_quality", contentType = "section_card") {
            SettingsSectionCard(title = "Qualidade de áudio") {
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.SmallShape)
                    .background(if (isSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
                    .border(
                        width = 1.dp,
                        color = if (isSelected) dynamicColors.accent.copy(alpha = 0.6f) else AmpColors.Hairline,
                        shape = AmpRadii.SmallShape
                    )
                    .semantics(mergeDescendants = true) {
                        selected = isSelected
                    }
                    .clickable(
                        role = Role.RadioButton,
                        onClick = { onSelect(preset.profile) }
                    )
                    .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
                    .testTag("${testTagPrefix}_${preset.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.title,
                        style = AmpTextStyles.Subhead.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = AmpColors.TextPrimary
                    )
                    Text(
                        text = preset.subtitle,
                        style = AmpTextStyles.Caption1,
                        color = AmpColors.TextSecondary
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selecionado",
                        tint = dynamicColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
