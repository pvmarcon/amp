package com.pvmarcon.amp.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.LibraryDiagnosticSeverity
import com.pvmarcon.amp.domain.model.LibrarySyncDiagnostic
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles

@Composable
internal fun HomeErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Error.copy(alpha = 0.4f), AmpRadii.MediumShape)
            .padding(AmpSpacing.Md)
            .testTag("home_error_banner"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        Text(
            text = message,
            style = AmpTextStyles.Footnote,
            color = AmpColors.TextPrimary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_error_retry_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_retry),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.DefaultAccentLight
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_error_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_dismiss),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}

@Composable
internal fun HomeDiagnosticBanner(
    diagnostic: LibrarySyncDiagnostic,
    isSyncing: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val borderColor = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning.copy(alpha = 0.45f)
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error.copy(alpha = 0.45f)
        LibraryDiagnosticSeverity.INFO -> AmpColors.Hairline
    }
    val iconVector = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber
        LibraryDiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline
        LibraryDiagnosticSeverity.INFO -> Icons.Rounded.Info
    }
    val iconTint = when (diagnostic.severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error
        LibraryDiagnosticSeverity.INFO -> AmpColors.TextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, borderColor, AmpRadii.MediumShape)
            .padding(
                start = AmpSpacing.Md,
                end = AmpSpacing.Md,
                top = AmpSpacing.Sm,
                bottom = AmpSpacing.Xxs
            )
            .testTag("home_diagnostic_banner"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = diagnostic.title,
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary
            )
        }
        Text(
            text = diagnostic.message,
            style = AmpTextStyles.Footnote,
            color = AmpColors.TextSecondary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onRetry,
                enabled = !isSyncing,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_diagnostic_retry_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_refresh),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.DefaultAccentLight
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("home_diagnostic_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.cat_action_dismiss),
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}

@Composable
internal fun HomeEmptyState(
    diagnostic: LibrarySyncDiagnostic?,
    accentColor: Color,
    onAccentColor: Color,
    onSyncClick: () -> Unit,
    contentBottomPadding: Dp
) {
    val iconVector = when (diagnostic?.severity) {
        LibraryDiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber
        LibraryDiagnosticSeverity.ERROR -> Icons.Rounded.ErrorOutline
        LibraryDiagnosticSeverity.INFO -> Icons.Rounded.Info
        null -> Icons.Rounded.Album
    }
    val iconTint = when (diagnostic?.severity) {
        LibraryDiagnosticSeverity.WARNING -> AmpColors.Warning
        LibraryDiagnosticSeverity.ERROR -> AmpColors.Error
        LibraryDiagnosticSeverity.INFO -> AmpColors.TextSecondary
        null -> AmpColors.TextTertiary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = AmpSpacing.Xl,
                end = AmpSpacing.Xl,
                bottom = contentBottomPadding + AmpSpacing.Xl
            )
            .testTag("home_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Md))
        Text(
            text = diagnostic?.title ?: stringResource(R.string.cat_home_empty_title),
            style = AmpTextStyles.Title3,
            color = AmpColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Xs))
        Text(
            text = diagnostic?.message ?: stringResource(R.string.cat_home_empty_subtitle),
            style = AmpTextStyles.Subhead,
            color = AmpColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(AmpSpacing.Lg))
        Button(
            onClick = onSyncClick,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor
            ),
            modifier = Modifier
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .testTag("home_empty_sync_button")
        ) {
            Text(
                text = stringResource(R.string.cat_action_refresh),
                style = AmpTextStyles.Headline
            )
        }
    }
}
