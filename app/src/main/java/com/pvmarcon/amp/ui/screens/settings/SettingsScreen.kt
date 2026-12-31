package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDisconnected: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    contentBottomPadding: Dp = 0.dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dynamicColors = LocalDynamicAlbumColors.current
    val context = LocalContext.current

    var localUrlInput by rememberSaveable(serverConfig?.localBaseUrl) {
        mutableStateOf(serverConfig?.localBaseUrl.orEmpty())
    }
    var showClearDownloadsDialog by remember { mutableStateOf(false) }

    if (showClearDownloadsDialog) {
        ClearDownloadsConfirmDialog(
            onConfirm = {
                showClearDownloadsDialog = false
                viewModel.clearAllDownloads()
            },
            onDismiss = { showClearDownloadsDialog = false }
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
            SettingsTopBar(onBack = onBack)
        }

        item(key = "settings_server", contentType = "section_card") {
            SettingsServerSection(
                serverConfig = serverConfig,
                activeEndpointInfo = activeEndpointInfo,
                localUrlInput = localUrlInput,
                onLocalUrlInputChange = { localUrlInput = it },
                onSaveLocalUrl = { viewModel.saveLocalBaseUrl(localUrlInput) },
                onAutoSwitchChange = viewModel::updateAutoSwitchLocalUrl,
                isCheckingLocalConnection = isCheckingLocalConnection,
                onVerifyLocalConnection = viewModel::verifyLocalConnection,
                endpointMessage = endpointMessage,
                isSyncing = isSyncing,
                syncMessage = syncMessage,
                onSyncLibrary = viewModel::syncLibrary,
                onDisconnect = { viewModel.disconnect(onDisconnected) },
                accentColor = dynamicColors.accent
            )
        }

        item(key = "settings_language", contentType = "section_card") {
            SettingsLanguageSection(
                selectedLanguage = appLanguage,
                accentColor = dynamicColors.accent,
                onSelectLanguage = { selected ->
                    if (selected != appLanguage) {
                        viewModel.setAppLanguage(selected)
                        context.findActivity()?.recreate()
                    }
                }
            )
        }

        item(key = "settings_quality", contentType = "section_card") {
            SettingsAudioQualitySection(
                streamQuality = streamQuality,
                onSelectWifiProfile = viewModel::updateWifiProfile,
                onSelectCellularProfile = viewModel::updateCellularProfile,
                onSelectDownloadProfile = viewModel::updateDownloadProfile,
                onSelectAudioEnhancementMode = viewModel::setAudioEnhancementMode,
                onSelectReplayGainMode = viewModel::updateReplayGainMode,
                onSelectCrossfadeSeconds = viewModel::setCrossfadeSeconds
            )
        }

        item(key = "settings_storage", contentType = "section_card") {
            SettingsOfflineStorageSection(
                storageStats = storageStats,
                streamQuality = streamQuality,
                isClearingStorage = isClearingStorage,
                storageMessage = storageMessage,
                accentColor = dynamicColors.accent,
                onOfflineOnlyChange = viewModel::updateOfflineOnlyMode,
                onDownloadWifiOnlyChange = viewModel::updateDownloadWifiOnly,
                onSelectCacheLimitMb = viewModel::updateStreamCacheLimitMb,
                onClearStreamCache = viewModel::clearStreamCache,
                onRequestClearDownloads = { showClearDownloadsDialog = true }
            )
        }

        item(key = "settings_integrations", contentType = "section_card") {
            SettingsIntegrationsSection(
                uiState = uiState,
                accentColor = dynamicColors.accent,
                onSlskdUrlChange = viewModel::onSlskdUrlChange,
                onSlskdApiKeyChange = viewModel::onSlskdApiKeyChange,
                onSaveSlskdConfig = viewModel::saveSlskdConfig,
                onTestSlskdConnection = viewModel::testSlskdConnection,
                onLastFmApiKeyChange = viewModel::onLastFmApiKeyChange,
                onSaveLastFmApiKey = viewModel::saveLastFmApiKey
            )
        }

        item(key = "settings_updates", contentType = "section_card") {
            SettingsUpdateSection(
                updateState = updateState,
                accentColor = dynamicColors.accent,
                onAccentColor = dynamicColors.onAccent,
                onOpenUpdateSheet = onOpenUpdateSheet,
                onCheckForUpdates = { viewModel.checkForUpdates(onUpdateAvailable = onOpenUpdateSheet) }
            )
        }
    }
}

@Composable
internal fun SettingsTopBar(onBack: () -> Unit) {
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
                contentDescription = stringResource(R.string.ps_settings_back_cd),
                tint = AmpColors.TextPrimary
            )
        }
        Text(
            text = stringResource(R.string.ps_settings_title),
            style = AmpTextStyles.Title1,
            color = AmpColors.TextPrimary
        )
    }
}

@Composable
internal fun SettingsSectionCard(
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
internal fun SettingsSwitchRow(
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
internal fun SettingsRadioOptionRow(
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
                contentDescription = stringResource(R.string.ps_selected_cd),
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
