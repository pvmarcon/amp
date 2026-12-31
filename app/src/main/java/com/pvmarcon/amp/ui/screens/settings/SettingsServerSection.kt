package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.ActiveEndpointInfo
import com.pvmarcon.amp.domain.model.ServerConfig
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
internal fun SettingsServerSection(
    serverConfig: ServerConfig?,
    activeEndpointInfo: ActiveEndpointInfo?,
    localUrlInput: String,
    onLocalUrlInputChange: (String) -> Unit,
    onSaveLocalUrl: () -> Unit,
    onAutoSwitchChange: (Boolean) -> Unit,
    isCheckingLocalConnection: Boolean,
    onVerifyLocalConnection: () -> Unit,
    endpointMessage: String?,
    isSyncing: Boolean,
    syncMessage: String?,
    onSyncLibrary: () -> Unit,
    onDisconnect: () -> Unit,
    accentColor: Color
) {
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

    SettingsSectionCard(title = stringResource(R.string.ps_settings_server_title)) {
        val isDemo = serverConfig?.isDemoMode == true
        val statusColor = if (isDemo) AmpColors.Warning else AmpColors.Success
        val notConnectedLabel = stringResource(R.string.ps_settings_server_not_connected)
        val statusTitle = if (isDemo) {
            stringResource(R.string.ps_settings_server_demo_active)
        } else {
            serverConfig?.baseUrl?.ifBlank { notConnectedLabel } ?: notConnectedLabel
        }
        val statusSubtitle = if (isDemo) {
            stringResource(R.string.ps_settings_server_demo_subtitle)
        } else {
            val username = serverConfig?.username?.takeIf { it.isNotBlank() }
            if (username != null) {
                stringResource(R.string.ps_settings_server_user, username)
            } else {
                stringResource(R.string.ps_settings_server_opensubsonic)
            }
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
            ActiveEndpointBadge(isLocal = activeEndpointInfo.isUsingLocal)
        }

        if (!isDemo && serverConfig != null) {
            HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

            Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.ps_settings_server_local_url_label),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary
                )
                OutlinedTextField(
                    value = localUrlInput,
                    onValueChange = onLocalUrlInputChange,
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
                onClick = onSaveLocalUrl,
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
                Text(
                    text = stringResource(R.string.ps_settings_server_save_local_url),
                    style = AmpTextStyles.Headline
                )
            }

            SettingsSwitchRow(
                title = stringResource(R.string.ps_settings_server_autoswitch_title),
                subtitle = stringResource(R.string.ps_settings_server_autoswitch_subtitle),
                checked = serverConfig.autoSwitchLocalUrl,
                onCheckedChange = onAutoSwitchChange,
                accentColor = accentColor,
                testTag = "settings_autoswitch_toggle"
            )

            OutlinedButton(
                onClick = onVerifyLocalConnection,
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
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(text = stringResource(R.string.ps_settings_checking), style = AmpTextStyles.Headline)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(
                        text = stringResource(R.string.ps_settings_server_verify_local),
                        style = AmpTextStyles.Headline
                    )
                }
            }

            endpointMessage?.takeIf { it.isNotBlank() }?.let { message ->
                Text(
                    text = message,
                    style = AmpTextStyles.Footnote,
                    color = accentColor,
                    modifier = Modifier.testTag("settings_endpoint_message")
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)
        }

        syncMessage?.takeIf { it.isNotBlank() }?.let { message ->
            Text(
                text = message,
                style = AmpTextStyles.Footnote,
                color = accentColor
            )
        }

        Button(
            onClick = onSyncLibrary,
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
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(text = stringResource(R.string.ps_settings_server_syncing), style = AmpTextStyles.Headline)
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(text = stringResource(R.string.ps_settings_server_sync_library), style = AmpTextStyles.Headline)
            }
        }

        OutlinedButton(
            onClick = onDisconnect,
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
            Text(text = stringResource(R.string.ps_settings_server_disconnect), style = AmpTextStyles.Headline)
        }
    }
}

@Composable
private fun ActiveEndpointBadge(isLocal: Boolean) {
    val badgeLabel = if (isLocal) {
        stringResource(R.string.ps_settings_server_using_local)
    } else {
        stringResource(R.string.ps_settings_server_using_external)
    }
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
