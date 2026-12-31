package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
internal fun SettingsIntegrationsSection(
    uiState: SettingsUiState,
    accentColor: Color,
    onSlskdUrlChange: (String) -> Unit,
    onSlskdApiKeyChange: (String) -> Unit,
    onSaveSlskdConfig: () -> Unit,
    onTestSlskdConnection: () -> Unit,
    onLastFmApiKeyChange: (String) -> Unit,
    onSaveLastFmApiKey: () -> Unit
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

    var showSlskdApiKey by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Lg)) {
        SettingsSectionCard(title = stringResource(R.string.ps_settings_slskd_title)) {
            val isConfigured = uiState.slskdUrlInput.isNotBlank() && uiState.slskdApiKeyInput.isNotBlank()
            SlskdStatusBadge(
                connected = uiState.slskdConnected,
                isConfigured = isConfigured
            )

            Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.ps_settings_slskd_url_label),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary
                )
                OutlinedTextField(
                    value = uiState.slskdUrlInput,
                    onValueChange = onSlskdUrlChange,
                    singleLine = true,
                    textStyle = AmpTextStyles.Body,
                    placeholder = {
                        Text(
                            text = "http://192.168.1.10:5030",
                            style = AmpTextStyles.Body
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    shape = AmpRadii.SmallShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_slskd_url_field")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.ps_settings_api_key_label),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary
                )
                OutlinedTextField(
                    value = uiState.slskdApiKeyInput,
                    onValueChange = onSlskdApiKeyChange,
                    singleLine = true,
                    textStyle = AmpTextStyles.Body,
                    visualTransformation = if (showSlskdApiKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showSlskdApiKey = !showSlskdApiKey },
                            modifier = Modifier.size(AmpSpacing.TouchTargetMin)
                        ) {
                            Icon(
                                imageVector = if (showSlskdApiKey) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showSlskdApiKey) {
                                    stringResource(R.string.ps_settings_hide_api_key_cd)
                                } else {
                                    stringResource(R.string.ps_settings_show_api_key_cd)
                                },
                                tint = AmpColors.TextSecondary
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    shape = AmpRadii.SmallShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_slskd_apikey_field")
                )
            }

            Button(
                onClick = onSaveSlskdConfig,
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AmpSpacing.TouchTargetMin)
                    .testTag("settings_slskd_save")
            ) {
                Text(text = stringResource(R.string.ps_settings_action_save), style = AmpTextStyles.Headline)
            }

            OutlinedButton(
                onClick = onTestSlskdConnection,
                enabled = !uiState.isTestingSlskd,
                shape = AmpRadii.MediumShape,
                border = BorderStroke(1.dp, AmpColors.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AmpSpacing.TouchTargetMin)
                    .testTag("settings_slskd_test")
            ) {
                if (uiState.isTestingSlskd) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(text = stringResource(R.string.ps_settings_slskd_testing), style = AmpTextStyles.Headline)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                    Text(
                        text = stringResource(R.string.ps_settings_slskd_test_connection),
                        style = AmpTextStyles.Headline
                    )
                }
            }

            uiState.slskdStatusMessage?.takeIf { it.isNotBlank() }?.let { message ->
                val messageColor = when (uiState.slskdConnected) {
                    true -> AmpColors.Success
                    false -> AmpColors.Error
                    null -> accentColor
                }
                Text(
                    text = message,
                    style = AmpTextStyles.Footnote,
                    color = messageColor,
                    modifier = Modifier.testTag("settings_slskd_status")
                )
            }
        }

        SettingsSectionCard(title = stringResource(R.string.ps_settings_lastfm_title)) {
            Text(
                text = stringResource(R.string.ps_settings_lastfm_subtitle),
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                Text(
                    text = stringResource(R.string.ps_settings_api_key_label),
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary
                )
                OutlinedTextField(
                    value = uiState.lastFmApiKeyInput,
                    onValueChange = onLastFmApiKeyChange,
                    singleLine = true,
                    textStyle = AmpTextStyles.Body,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ps_settings_lastfm_placeholder),
                            style = AmpTextStyles.Body
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    shape = AmpRadii.SmallShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_lastfm_apikey_field")
                )
            }

            Button(
                onClick = onSaveLastFmApiKey,
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AmpSpacing.TouchTargetMin)
                    .testTag("settings_lastfm_save")
            ) {
                Text(text = stringResource(R.string.ps_settings_action_save), style = AmpTextStyles.Headline)
            }

            uiState.lastFmStatusMessage?.takeIf { it.isNotBlank() }?.let { message ->
                Text(
                    text = message,
                    style = AmpTextStyles.Footnote,
                    color = accentColor,
                    modifier = Modifier.testTag("settings_lastfm_status")
                )
            }
        }
    }
}

@Composable
private fun SlskdStatusBadge(
    connected: Boolean?,
    isConfigured: Boolean
) {
    val (label, icon, tint, backgroundColor, borderColor) = when (connected) {
        true -> BadgeVisuals(
            label = stringResource(R.string.ps_settings_slskd_badge_connected),
            icon = Icons.Rounded.CheckCircle,
            tint = AmpColors.Success,
            background = AmpColors.Success.copy(alpha = 0.14f),
            border = AmpColors.Success.copy(alpha = 0.4f)
        )
        false -> BadgeVisuals(
            label = stringResource(R.string.ps_settings_slskd_badge_failed),
            icon = Icons.Rounded.ErrorOutline,
            tint = AmpColors.Error,
            background = AmpColors.Error.copy(alpha = 0.14f),
            border = AmpColors.Error.copy(alpha = 0.4f)
        )
        null -> BadgeVisuals(
            label = if (isConfigured) {
                stringResource(R.string.ps_settings_slskd_badge_configured)
            } else {
                stringResource(R.string.ps_settings_slskd_badge_not_configured)
            },
            icon = Icons.Rounded.RadioButtonUnchecked,
            tint = if (isConfigured) AmpColors.TextPrimary else AmpColors.TextSecondary,
            background = AmpColors.Surface2,
            border = AmpColors.Hairline
        )
    }

    Row(
        modifier = Modifier
            .clip(AmpRadii.PillShape)
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor, shape = AmpRadii.PillShape)
            .padding(horizontal = AmpSpacing.Sm, vertical = 6.dp)
            .testTag("settings_slskd_status_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = AmpTextStyles.Caption1.copy(fontWeight = FontWeight.SemiBold),
            color = tint
        )
    }
}

private data class BadgeVisuals(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: Color,
    val background: Color,
    val border: Color
)
