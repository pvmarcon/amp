package com.pvmarcon.amp.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.domain.model.AudioEnhancementMode
import com.pvmarcon.amp.domain.model.ReplayGainMode
import com.pvmarcon.amp.domain.model.StreamQualitySettings
import com.pvmarcon.amp.domain.model.TranscodingProfile
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

private data class QualityPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val profile: TranscodingProfile
)

private val QualityPresets: List<QualityPreset> = listOf(
    QualityPreset(
        id = "original",
        title = "Original (FLAC)",
        subtitle = "Sem transcodificação · máxima fidelidade",
        profile = TranscodingProfile(format = "raw", maxBitRateKbps = 0)
    ),
    QualityPreset(
        id = "opus_192",
        title = "Opus 192 kbps",
        subtitle = "Alta qualidade com economia de banda",
        profile = TranscodingProfile(format = "opus", maxBitRateKbps = 192)
    ),
    QualityPreset(
        id = "mp3_128",
        title = "MP3 128 kbps",
        subtitle = "Economia de dados móveis",
        profile = TranscodingProfile(format = "mp3", maxBitRateKbps = 128)
    )
)

private data class AudioEnhancementOption(
    val mode: AudioEnhancementMode,
    val id: String,
    val title: String,
    val subtitle: String
)

private val AudioEnhancementOptions: List<AudioEnhancementOption> = listOf(
    AudioEnhancementOption(
        mode = AudioEnhancementMode.DYNAMIC,
        id = "dynamic",
        title = "Dinâmico",
        subtitle = "Mais volume e nitidez sem distorção"
    ),
    AudioEnhancementOption(
        mode = AudioEnhancementMode.NATURAL,
        id = "natural",
        title = "Natural",
        subtitle = "Som original sem processamento"
    ),
    AudioEnhancementOption(
        mode = AudioEnhancementMode.VOCAL_CLARITY,
        id = "vocal_clarity",
        title = "Vocais nítidos",
        subtitle = "Destaque para vozes e instrumentos"
    )
)

private data class ReplayGainOption(
    val mode: ReplayGainMode,
    val id: String,
    val title: String,
    val subtitle: String
)

private val ReplayGainOptions: List<ReplayGainOption> = listOf(
    ReplayGainOption(
        mode = ReplayGainMode.OFF,
        id = "off",
        title = "Desativado",
        subtitle = "Mantém o volume original de cada faixa"
    ),
    ReplayGainOption(
        mode = ReplayGainMode.TRACK,
        id = "track",
        title = "Faixa",
        subtitle = "Equilibra o volume individualmente por música"
    ),
    ReplayGainOption(
        mode = ReplayGainMode.ALBUM,
        id = "album",
        title = "Álbum",
        subtitle = "Preserva a dinâmica original entre faixas do álbum"
    )
)

@Composable
internal fun SettingsAudioQualitySection(
    streamQuality: StreamQualitySettings,
    onSelectWifiProfile: (TranscodingProfile) -> Unit,
    onSelectCellularProfile: (TranscodingProfile) -> Unit,
    onSelectDownloadProfile: (TranscodingProfile) -> Unit,
    onSelectAudioEnhancementMode: (AudioEnhancementMode) -> Unit,
    onSelectReplayGainMode: (ReplayGainMode) -> Unit,
    onSelectCrossfadeSeconds: (Int) -> Unit
) {
    SettingsSectionCard(title = "Qualidade e transcodificação") {
        QualitySelectorGroup(
            groupLabel = "Wi-Fi",
            selectedProfile = streamQuality.wifiProfile,
            onSelect = onSelectWifiProfile,
            testTagPrefix = "settings_wifi"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        QualitySelectorGroup(
            groupLabel = "Dados móveis",
            selectedProfile = streamQuality.cellularProfile,
            onSelect = onSelectCellularProfile,
            testTagPrefix = "settings_cellular"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        QualitySelectorGroup(
            groupLabel = "Downloads offline",
            selectedProfile = streamQuality.downloadProfile,
            onSelect = onSelectDownloadProfile,
            testTagPrefix = "settings_download"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        AudioEnhancementSelectorGroup(
            selectedMode = streamQuality.audioEnhancementMode,
            onSelect = onSelectAudioEnhancementMode
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        ReplayGainSelectorGroup(
            selectedMode = streamQuality.replayGainMode,
            onSelect = onSelectReplayGainMode
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        CrossfadeSelectorGroup(
            selectedSeconds = streamQuality.crossfadeSeconds,
            onSelect = onSelectCrossfadeSeconds
        )
    }
}

@Composable
private fun QualitySelectorGroup(
    groupLabel: String,
    selectedProfile: TranscodingProfile,
    onSelect: (TranscodingProfile) -> Unit,
    testTagPrefix: String
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = groupLabel,
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        QualityPresets.forEach { preset ->
            val isSelected = selectedProfile.format.equals(preset.profile.format, ignoreCase = true) &&
                selectedProfile.maxBitRateKbps == preset.profile.maxBitRateKbps

            SettingsRadioOptionRow(
                title = preset.title,
                subtitle = preset.subtitle,
                isSelected = isSelected,
                accentColor = dynamicColors.accent,
                onClick = { onSelect(preset.profile) },
                testTag = "${testTagPrefix}_${preset.id}"
            )
        }
    }
}

@Composable
private fun AudioEnhancementSelectorGroup(
    selectedMode: AudioEnhancementMode,
    onSelect: (AudioEnhancementMode) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = "Perfil de áudio",
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        AudioEnhancementOptions.forEach { option ->
            SettingsRadioOptionRow(
                title = option.title,
                subtitle = option.subtitle,
                isSelected = selectedMode == option.mode,
                accentColor = dynamicColors.accent,
                onClick = { onSelect(option.mode) },
                testTag = "settings_audio_enhancement_${option.id}"
            )
        }
    }
}

@Composable
private fun ReplayGainSelectorGroup(
    selectedMode: ReplayGainMode,
    onSelect: (ReplayGainMode) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Text(
            text = "ReplayGain",
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        ReplayGainOptions.forEach { option ->
            SettingsRadioOptionRow(
                title = option.title,
                subtitle = option.subtitle,
                isSelected = selectedMode == option.mode,
                accentColor = dynamicColors.accent,
                onClick = { onSelect(option.mode) },
                testTag = "settings_replaygain_${option.id}"
            )
        }
    }
}

@Composable
private fun CrossfadeSelectorGroup(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val offSelected = selectedSeconds <= 0
    val timedOptions = listOf(3, 5, 8, 10)

    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Crossfade entre faixas",
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary
            )
            Text(
                text = "Transição suave de volume entre faixas",
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                .clip(AmpRadii.SmallShape)
                .background(if (offSelected) AmpColors.Surface2 else AmpColors.Canvas.copy(alpha = 0.25f))
                .border(
                    width = 1.dp,
                    color = if (offSelected) dynamicColors.accent.copy(alpha = 0.7f) else AmpColors.Hairline,
                    shape = AmpRadii.SmallShape
                )
                .semantics(mergeDescendants = true) { selected = offSelected }
                .clickable(
                    role = Role.RadioButton,
                    onClick = { onSelect(0) }
                )
                .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Xs)
                .testTag("settings_crossfade_option_0"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Desativado",
                style = AmpTextStyles.Subhead.copy(
                    fontWeight = if (offSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (offSelected) dynamicColors.accent else AmpColors.TextPrimary
            )
            if (offSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selecionado",
                    tint = dynamicColors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            timedOptions.forEach { seconds ->
                val isSelected = selectedSeconds == seconds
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
                            onClick = { onSelect(seconds) }
                        )
                        .testTag("settings_crossfade_option_$seconds"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${seconds}s",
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
