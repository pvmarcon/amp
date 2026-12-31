package com.pvmarcon.amp.ui.screens.connect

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.AppLanguage
import com.pvmarcon.amp.domain.model.AuthMode
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
fun ConnectScreen(
    onConnected: () -> Unit,
    viewModel: ConnectViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.isConnected) {
        if (uiState.isConnected) {
            viewModel.onConnectedHandled()
            onConnected()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AmpColors.TextPrimary,
        unfocusedTextColor = AmpColors.TextPrimary,
        disabledTextColor = AmpColors.TextSecondary,
        focusedContainerColor = AmpColors.Surface1,
        unfocusedContainerColor = AmpColors.Surface1,
        disabledContainerColor = AmpColors.Surface1,
        cursorColor = AmpColors.TextPrimary,
        focusedBorderColor = AmpColors.TextSecondary,
        unfocusedBorderColor = AmpColors.Hairline,
        focusedPlaceholderColor = AmpColors.TextTertiary,
        unfocusedPlaceholderColor = AmpColors.TextTertiary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmpColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xl)
            .testTag("connect_screen"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Lg)
    ) {
        // Brand & editorial header with top-right language switcher
        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(AmpRadii.SmallShape)
                            .background(AmpColors.DefaultAccentFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "amp",
                        style = AmpTextStyles.Title2,
                        color = AmpColors.TextPrimary
                    )
                }

                ConnectLanguageToggle(
                    selectedLanguage = appLanguage,
                    enabled = !uiState.isBusy,
                    onToggle = {
                        val nextLanguage = when (appLanguage) {
                            AppLanguage.ENGLISH -> AppLanguage.PORTUGUESE_BR
                            AppLanguage.PORTUGUESE_BR -> AppLanguage.ENGLISH
                        }
                        viewModel.setAppLanguage(nextLanguage)
                        context.findActivity()?.recreate()
                    }
                )
            }

            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

            Text(
                text = stringResource(R.string.connect_title),
                style = AmpTextStyles.LargeTitle,
                color = AmpColors.TextPrimary
            )
            Text(
                text = stringResource(R.string.connect_subtitle),
                style = AmpTextStyles.Subhead,
                color = AmpColors.TextSecondary
            )
        }

        // Auth mode selector (Password vs. API key)
        AuthModeToggle(
            selectedMode = uiState.authMode,
            enabled = !uiState.isBusy,
            onSelectMode = viewModel::onAuthModeChange
        )

        // Form fields with visible labels above each input
        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)) {
            LabeledInput(
                label = stringResource(R.string.connect_server_url_label),
                value = uiState.url,
                onValueChange = viewModel::onUrlChange,
                placeholder = stringResource(R.string.connect_server_url_placeholder),
                enabled = !uiState.isBusy,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                ),
                fieldColors = fieldColors,
                testTag = "connect_url_field"
            )

            if (uiState.authMode == AuthMode.SUBSONIC_TOKEN) {
                LabeledInput(
                    label = stringResource(R.string.connect_username_label),
                    value = uiState.username,
                    onValueChange = viewModel::onUsernameChange,
                    placeholder = stringResource(R.string.connect_username_placeholder),
                    enabled = !uiState.isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    fieldColors = fieldColors,
                    testTag = "connect_user_field"
                )
            }

            val isApiKey = uiState.authMode == AuthMode.API_KEY
            LabeledInput(
                label = stringResource(
                    if (isApiKey) R.string.connect_api_key_label else R.string.connect_password_label
                ),
                value = uiState.passwordOrApiKey,
                onValueChange = viewModel::onPasswordChange,
                placeholder = stringResource(
                    if (isApiKey) {
                        R.string.connect_api_key_placeholder
                    } else {
                        R.string.connect_password_placeholder
                    }
                ),
                enabled = !uiState.isBusy,
                visualTransformation = if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { viewModel.connect() }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = viewModel::onTogglePasswordVisibility,
                        modifier = Modifier
                            .size(AmpSpacing.TouchTargetMin)
                            .testTag("connect_pass_visibility_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.isPasswordVisible) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = stringResource(
                                if (uiState.isPasswordVisible) {
                                    if (isApiKey) {
                                        R.string.connect_hide_api_key_cd
                                    } else {
                                        R.string.connect_hide_password_cd
                                    }
                                } else {
                                    if (isApiKey) {
                                        R.string.connect_show_api_key_cd
                                    } else {
                                        R.string.connect_show_password_cd
                                    }
                                }
                            ),
                            tint = AmpColors.TextSecondary
                        )
                    }
                },
                fieldColors = fieldColors,
                testTag = "connect_pass_field"
            )

            LabeledInput(
                label = stringResource(R.string.connect_local_url_label),
                value = uiState.localUrl,
                onValueChange = viewModel::onLocalUrlChange,
                placeholder = "http://192.168.1.10:4533",
                enabled = !uiState.isBusy,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { viewModel.connect() }
                ),
                fieldColors = fieldColors,
                testTag = "connect_local_url_field"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.SmallShape)
                    .background(AmpColors.Surface1)
                    .border(1.dp, AmpColors.Hairline, AmpRadii.SmallShape)
                    .clickable(
                        enabled = !uiState.isBusy,
                        role = Role.Switch,
                        onClick = { viewModel.onAutoSwitchLocalUrlChange(!uiState.autoSwitchLocalUrl) }
                    )
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.connect_auto_switch_title),
                        style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                        color = AmpColors.TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.connect_auto_switch_subtitle),
                        style = AmpTextStyles.Footnote,
                        color = AmpColors.TextSecondary
                    )
                }
                Switch(
                    checked = uiState.autoSwitchLocalUrl,
                    onCheckedChange = viewModel::onAutoSwitchLocalUrlChange,
                    enabled = !uiState.isBusy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AmpColors.DefaultAccentFill,
                        uncheckedThumbColor = AmpColors.TextSecondary,
                        uncheckedTrackColor = AmpColors.Surface3,
                        uncheckedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("connect_autoswitch_toggle")
                )
            }
        }

        // Inline non-blaming error banner
        if (uiState.errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AmpRadii.SmallShape)
                    .background(AmpColors.Error.copy(alpha = 0.14f))
                    .border(
                        width = 1.dp,
                        color = AmpColors.Error.copy(alpha = 0.35f),
                        shape = AmpRadii.SmallShape
                    )
                    .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
                    .testTag("connect_error_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = AmpColors.Error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = uiState.errorMessage!!,
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextPrimary
                )
            }
        }

        // Primary connect button (fixed DefaultAccentFill for >= 4.5:1 contrast with white text)
        Button(
            onClick = viewModel::connect,
            enabled = !uiState.isBusy,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = AmpColors.DefaultAccentFill,
                contentColor = Color.White,
                disabledContainerColor = AmpColors.DefaultAccentFill.copy(alpha = 0.5f),
                disabledContentColor = Color.White.copy(alpha = 0.7f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("connect_submit_button")
        ) {
            if (uiState.isConnecting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.connect_action_connect),
                    style = AmpTextStyles.Headline
                )
            }
        }

        // Divider between server auth and Demo Mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = AmpColors.Hairline
            )
            Text(
                text = stringResource(R.string.connect_divider_or),
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = AmpColors.Hairline
            )
        }

        // Prominent secondary button for Demo Mode
        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
            OutlinedButton(
                onClick = viewModel::enableDemoMode,
                enabled = !uiState.isBusy,
                shape = AmpRadii.MediumShape,
                border = BorderStroke(1.dp, AmpColors.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary,
                    disabledContainerColor = AmpColors.Surface1,
                    disabledContentColor = AmpColors.TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("connect_demo_button")
            ) {
                if (uiState.isEnablingDemo) {
                    CircularProgressIndicator(
                        color = AmpColors.TextPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.connect_action_demo),
                        style = AmpTextStyles.Headline
                    )
                }
            }

            Text(
                text = stringResource(R.string.connect_demo_description),
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary
            )
        }
    }
}

@Composable
private fun ConnectLanguageToggle(
    selectedLanguage: AppLanguage,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val toggleCd = stringResource(R.string.connect_language_toggle_cd)
    val isEnglish = selectedLanguage == AppLanguage.ENGLISH

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = AmpSpacing.TouchTargetMin, minHeight = AmpSpacing.TouchTargetMin)
            .semantics(mergeDescendants = true) {
                contentDescription = toggleCd
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = toggleCd,
                onClick = onToggle
            )
            .testTag("connect_language_toggle"),
        contentAlignment = Alignment.CenterEnd
    ) {
        Row(
            modifier = Modifier
                .clip(AmpRadii.PillShape)
                .background(AmpColors.Surface1)
                .border(1.dp, AmpColors.Hairline, AmpRadii.PillShape)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            LanguagePillSegment(label = "EN", isSelected = isEnglish)
            LanguagePillSegment(label = "PT", isSelected = !isEnglish)
        }
    }
}

@Composable
private fun LanguagePillSegment(
    label: String,
    isSelected: Boolean
) {
    Box(
        modifier = Modifier
            .clip(AmpRadii.PillShape)
            .background(if (isSelected) AmpColors.Surface2 else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Caption1.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isSelected) AmpColors.TextPrimary else AmpColors.TextSecondary
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun AuthModeToggle(
    selectedMode: AuthMode,
    enabled: Boolean,
    onSelectMode: (AuthMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .padding(AmpSpacing.Xxs),
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
    ) {
        AuthModeOption(
            label = stringResource(R.string.connect_password_label),
            isSelected = selectedMode == AuthMode.SUBSONIC_TOKEN,
            enabled = enabled,
            onClick = { onSelectMode(AuthMode.SUBSONIC_TOKEN) },
            modifier = Modifier
                .weight(1f)
                .testTag("connect_auth_password")
        )
        AuthModeOption(
            label = stringResource(R.string.connect_api_key_label),
            isSelected = selectedMode == AuthMode.API_KEY,
            enabled = enabled,
            onClick = { onSelectMode(AuthMode.API_KEY) },
            modifier = Modifier
                .weight(1f)
                .testTag("connect_auth_apikey")
        )
    }
}

@Composable
private fun AuthModeOption(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val innerRadius = AmpRadii.concentricInner(AmpRadii.Medium, AmpSpacing.Xxs)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(innerRadius))
            .background(if (isSelected) AmpColors.Surface3 else Color.Transparent)
            .semantics { selected = isSelected }
            .clickable(
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Subhead.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (isSelected) AmpColors.TextPrimary else AmpColors.TextSecondary
        )
    }
}

@Composable
private fun LabeledInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    fieldColors: androidx.compose.material3.TextFieldColors,
    testTag: String,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
            color = AmpColors.TextPrimary
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = AmpTextStyles.Body,
            placeholder = {
                Text(
                    text = placeholder,
                    style = AmpTextStyles.Body
                )
            },
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            trailingIcon = trailingIcon,
            shape = AmpRadii.SmallShape,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
