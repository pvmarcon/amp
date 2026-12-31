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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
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

private fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val locale = Locale.getDefault()
    return when {
        safe >= 1_073_741_824L -> String.format(locale, "%.1f GB", safe / 1_073_741_824.0)
        safe >= 1_048_576L -> String.format(locale, "%.1f MB", safe / 1_048_576.0)
        safe >= 1024L -> String.format(locale, "%.0f KB", safe / 1024.0)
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
    SettingsSectionCard(title = stringResource(R.string.ps_settings_storage_title)) {
        val downloadedCountLabel = if (storageStats.downloadedCount == 1) {
            stringResource(R.string.ps_settings_storage_downloaded_one)
        } else {
            stringResource(R.string.ps_settings_storage_downloaded_many, storageStats.downloadedCount)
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
                text = "$downloadedCountLabel · ${formatBytes(storageStats.downloadedBytes)}",
                style = AmpTextStyles.Subhead.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary,
                modifier = Modifier.testTag("settings_downloaded_stats")
            )
            Text(
                text = stringResource(
                    R.string.ps_settings_storage_stream_cache,
                    formatBytes(storageStats.streamCacheBytes)
                ),
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                modifier = Modifier.testTag("settings_cache_stats")
            )
        }

        SettingsSwitchRow(
            title = stringResource(R.string.ps_settings_storage_offline_only_title),
            subtitle = stringResource(R.string.ps_settings_storage_offline_only_subtitle),
            checked = streamQuality.offlineOnlyMode,
            onCheckedChange = onOfflineOnlyChange,
            accentColor = accentColor,
            testTag = "settings_offline_only_toggle"
        )

        SettingsSwitchRow(
            title = stringResource(R.string.ps_settings_storage_download_wifi_title),
            subtitle = stringResource(R.string.ps_settings_storage_download_wifi_subtitle),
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
            Text(text = stringResource(R.string.ps_settings_storage_clear_cache), style = AmpTextStyles.Headline)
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
            Text(text = stringResource(R.string.ps_settings_storage_remove_downloads), style = AmpTextStyles.Headline)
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
            text = stringResource(R.string.ps_settings_storage_cache_limit),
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
                text = stringResource(R.string.ps_settings_storage_remove_downloads),
                style = AmpTextStyles.Headline
            )
        },
        text = {
            Text(
                text = stringResource(R.string.ps_settings_storage_remove_downloads_message),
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
                    text = stringResource(R.string.ps_settings_action_delete),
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
                    text = stringResource(R.string.ps_settings_action_cancel),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    )
}
