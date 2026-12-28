package com.pvmarcon.amp.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.SleepTimerState
import com.pvmarcon.amp.ui.components.formatDurationMs
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors

internal fun formatSleepTimerShortLabel(sleepTimer: SleepTimerState): String? = when {
    !sleepTimer.isActive -> null
    sleepTimer.mode == SleepTimerMode.END_OF_TRACK -> "Fim"
    sleepTimer.remainingMs != null -> formatDurationMs(sleepTimer.remainingMs)
    else -> null
}

internal fun sleepTimerFeedbackMessage(mode: SleepTimerMode): String = when (mode) {
    SleepTimerMode.MINUTES_15 -> "Temporizador definido para 15 minutos"
    SleepTimerMode.MINUTES_30 -> "Temporizador definido para 30 minutos"
    SleepTimerMode.MINUTES_60 -> "Temporizador definido para 60 minutos"
    SleepTimerMode.END_OF_TRACK -> "Reprodução pausará no fim da faixa"
    SleepTimerMode.OFF -> "Temporizador desativado"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepTimerBottomSheet(
    sleepTimer: SleepTimerState,
    onDismiss: () -> Unit,
    onSelectMode: (SleepTimerMode) -> Unit,
    onCancelTimer: () -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = AmpSpacing.Lg)
                .testTag("now_playing_sleep_timer_sheet")
        ) {
            Text(
                text = "Temporizador de sono",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                modifier = Modifier.padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Xs)
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                thickness = 0.5.dp,
                color = AmpColors.Hairline
            )

            val options = listOf(
                SleepTimerMode.MINUTES_15 to ("15 minutos" to "sleep_timer_15m"),
                SleepTimerMode.MINUTES_30 to ("30 minutos" to "sleep_timer_30m"),
                SleepTimerMode.MINUTES_60 to ("60 minutos" to "sleep_timer_60m"),
                SleepTimerMode.END_OF_TRACK to ("No fim da faixa" to "sleep_timer_end_of_track")
            )

            options.forEach { (mode, labelAndTag) ->
                val (label, tag) = labelAndTag
                val isSelected = sleepTimer.mode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                        }
                        .clickable(role = Role.Button) { onSelectMode(mode) }
                        .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
                        .testTag(tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = AmpTextStyles.Body.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) dynamicColors.accent else AmpColors.TextPrimary
                    )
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

            if (sleepTimer.isActive) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = AmpSpacing.Xs),
                    thickness = 0.5.dp,
                    color = AmpColors.Hairline
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .semantics(mergeDescendants = true) {}
                        .clickable(role = Role.Button, onClick = onCancelTimer)
                        .padding(horizontal = AmpSpacing.Lg, vertical = AmpSpacing.Sm)
                        .testTag("sleep_timer_cancel"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Desativar temporizador",
                        style = AmpTextStyles.Body,
                        color = AmpColors.Error
                    )
                }
            }
        }
    }
}
