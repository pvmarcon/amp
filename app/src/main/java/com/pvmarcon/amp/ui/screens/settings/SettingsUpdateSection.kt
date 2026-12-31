package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.BuildConfig
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.ui.components.UpdateAvailableBanner
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular

@Composable
internal fun SettingsUpdateSection(
    updateState: UpdateState,
    accentColor: Color,
    onAccentColor: Color,
    onOpenUpdateSheet: () -> Unit,
    onCheckForUpdates: () -> Unit
) {
    SettingsSectionCard(title = stringResource(R.string.ps_settings_updates_title)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ps_settings_updates_installed_version),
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
            is UpdateState.Idle -> stringResource(R.string.ps_settings_updates_idle)
            is UpdateState.Checking -> stringResource(R.string.ps_settings_updates_checking)
            is UpdateState.UpToDate -> stringResource(R.string.ps_settings_updates_up_to_date)
            is UpdateState.Available -> stringResource(R.string.ps_settings_updates_available, state.release.tagName)
            is UpdateState.Downloading -> {
                val pct = (state.progress.coerceIn(0f, 1f) * 100).toInt()
                stringResource(R.string.ps_settings_updates_downloading, state.release.tagName, pct)
            }
            is UpdateState.ReadyToInstall -> stringResource(R.string.ps_settings_updates_ready, state.release.tagName)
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
            onClick = onCheckForUpdates,
            enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
            shape = AmpRadii.MediumShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor,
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
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(text = stringResource(R.string.ps_settings_checking), style = AmpTextStyles.Headline)
            } else {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(text = stringResource(R.string.ps_settings_updates_check_button), style = AmpTextStyles.Headline)
            }
        }
    }
}
