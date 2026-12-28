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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
        // Brand & editorial header
        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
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

            Spacer(modifier = Modifier.height(AmpSpacing.Xs))

            Text(
                text = "Conectar servidor",
                style = AmpTextStyles.LargeTitle,
                color = AmpColors.TextPrimary
            )
            Text(
                text = "Acesse sua biblioteca Navidrome ou OpenSubsonic com áudio sem perdas e letras sincronizadas.",
                style = AmpTextStyles.Subhead,
                color = AmpColors.TextSecondary
            )
        }

        // Auth mode selector (Senha vs. Chave de API)
        AuthModeToggle(
            selectedMode = uiState.authMode,
            enabled = !uiState.isBusy,
            onSelectMode = viewModel::onAuthModeChange
        )

        // Form fields with visible labels above each input
        Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)) {
            LabeledInput(
                label = "Endereço do servidor",
                value = uiState.url,
                onValueChange = viewModel::onUrlChange,
                placeholder = "https://musica.exemplo.com",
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
                    label = "Usuário",
                    value = uiState.username,
                    onValueChange = viewModel::onUsernameChange,
                    placeholder = "seu.usuario",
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
                label = if (isApiKey) "Chave de API" else "Senha",
                value = uiState.passwordOrApiKey,
                onValueChange = viewModel::onPasswordChange,
                placeholder = if (isApiKey) "Cole sua chave de API" else "Digite sua senha",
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
                            contentDescription = if (uiState.isPasswordVisible) {
                                if (isApiKey) "Ocultar chave de API" else "Ocultar senha"
                            } else {
                                if (isApiKey) "Mostrar chave de API" else "Mostrar senha"
                            },
                            tint = AmpColors.TextSecondary
                        )
                    }
                },
                fieldColors = fieldColors,
                testTag = "connect_pass_field"
            )

            LabeledInput(
                label = "URL local (Wi-Fi, opcional)",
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
                        text = "Trocar automaticamente no Wi-Fi",
                        style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                        color = AmpColors.TextPrimary
                    )
                    Text(
                        text = "Usa a URL local automaticamente na sua rede Wi-Fi.",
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
                    text = "Conectar",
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
                text = "ou",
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
                        text = "Explorar Modo Demo",
                        style = AmpTextStyles.Headline
                    )
                }
            }

            Text(
                text = "Experimente o player, o tema dinâmico e as letras sincronizadas sem configurar um servidor.",
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary
            )
        }
    }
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
            label = "Senha",
            isSelected = selectedMode == AuthMode.SUBSONIC_TOKEN,
            enabled = enabled,
            onClick = { onSelectMode(AuthMode.SUBSONIC_TOKEN) },
            modifier = Modifier
                .weight(1f)
                .testTag("connect_auth_password")
        )
        AuthModeOption(
            label = "Chave de API",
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
