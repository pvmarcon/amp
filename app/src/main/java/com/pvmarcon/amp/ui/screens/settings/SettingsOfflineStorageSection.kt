package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.StorageStats
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular
import java.util.Locale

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
internal fun SettingsOfflineStorageSection(
    storageStats: StorageStats,
    streamQuality: StreamQualitySettings,
    isClearingStorage: Boolean,
    storageMessage: String?,
    accentColor: Color,
    onOfflineOnlyChange: (Boolean) -> Unit,
    onDownloadWifiOnlyChange: (Boolean) -> Unit,
    onSelectCacheLimitMb: (Int) -> Unit,
    onClearStreamCache: () -> Unit,
    onRequestClearDownloads: () -> Unit
) {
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
            onCheckedChange = onOfflineOnlyChange,
            accentColor = accentColor,
            testTag = "settings_offline_only_toggle"
        )

        SettingsSwitchRow(
            title = "Baixar apenas no Wi-Fi",
            subtitle = "Evita consumo de dados móveis ao baixar músicas.",
            checked = streamQuality.downloadWifiOnly,
            onCheckedChange = onDownloadWifiOnlyChange,
            accentColor = accentColor,
            testTag = "settings_download_wifi_only_toggle"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        CacheLimitSelectorGroup(
            selectedLimitMb = streamQuality.streamCacheLimitMb,
            onSelect = onSelectCacheLimitMb
        )

        storageMessage?.takeIf { it.isNotBlank() }?.let { message ->
            Text(
                text = message,
                style = AmpTextStyles.Footnote,
                color = accentColor,
                modifier = Modifier.testTag("settings_storage_message")
            )
        }

        Button(
            onClick = onClearStreamCache,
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
            onClick = onRequestClearDownloads,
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
internal fun ClearDownloadsConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                onClick = onConfirm,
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
                onClick = onDismiss,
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
