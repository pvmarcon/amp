package com.pvmarcon.amp.ui.screens.settings

import androidx.annotation.StringRes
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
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
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val profile: TranscodingProfile
)

private val QualityPresets: List<QualityPreset> = listOf(
    QualityPreset(
        id = "original",
        titleRes = R.string.ps_settings_quality_original_title,
        subtitleRes = R.string.ps_settings_quality_original_subtitle,
        profile = TranscodingProfile(format = "raw", maxBitRateKbps = 0)
    ),
    QualityPreset(
        id = "opus_192",
        titleRes = R.string.ps_settings_quality_opus_title,
        subtitleRes = R.string.ps_settings_quality_opus_subtitle,
        profile = TranscodingProfile(format = "opus", maxBitRateKbps = 192)
    ),
    QualityPreset(
        id = "mp3_128",
        titleRes = R.string.ps_settings_quality_mp3_title,
        subtitleRes = R.string.ps_settings_quality_mp3_subtitle,
        profile = TranscodingProfile(format = "mp3", maxBitRateKbps = 128)
    )
)

private data class AudioEnhancementOption(
    val mode: AudioEnhancementMode,
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int
)

private val AudioEnhancementOptions: List<AudioEnhancementOption> = listOf(
    AudioEnhancementOption(
        mode = AudioEnhancementMode.DYNAMIC,
        id = "dynamic",
        titleRes = R.string.ps_settings_audio_profile_dynamic_title,
        subtitleRes = R.string.ps_settings_audio_profile_dynamic_subtitle
    ),
    AudioEnhancementOption(
        mode = AudioEnhancementMode.NATURAL,
        id = "natural",
        titleRes = R.string.ps_settings_audio_profile_natural_title,
        subtitleRes = R.string.ps_settings_audio_profile_natural_subtitle
    ),
    AudioEnhancementOption(
        mode = AudioEnhancementMode.VOCAL_CLARITY,
        id = "vocal_clarity",
        titleRes = R.string.ps_settings_audio_profile_vocal_title,
        subtitleRes = R.string.ps_settings_audio_profile_vocal_subtitle
    )
)

private data class ReplayGainOption(
    val mode: ReplayGainMode,
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int
)

private val ReplayGainOptions: List<ReplayGainOption> = listOf(
    ReplayGainOption(
        mode = ReplayGainMode.OFF,
        id = "off",
        titleRes = R.string.ps_settings_off,
        subtitleRes = R.string.ps_settings_replaygain_off_subtitle
    ),
    ReplayGainOption(
        mode = ReplayGainMode.TRACK,
        id = "track",
        titleRes = R.string.ps_settings_replaygain_track_title,
        subtitleRes = R.string.ps_settings_replaygain_track_subtitle
    ),
    ReplayGainOption(
        mode = ReplayGainMode.ALBUM,
        id = "album",
        titleRes = R.string.ps_settings_replaygain_album_title,
        subtitleRes = R.string.ps_settings_replaygain_album_subtitle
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
    SettingsSectionCard(title = stringResource(R.string.ps_settings_audio_title)) {
        QualitySelectorGroup(
            groupLabel = stringResource(R.string.ps_settings_audio_wifi),
            selectedProfile = streamQuality.wifiProfile,
            onSelect = onSelectWifiProfile,
            testTagPrefix = "settings_wifi"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        QualitySelectorGroup(
            groupLabel = stringResource(R.string.ps_settings_audio_cellular),
            selectedProfile = streamQuality.cellularProfile,
            onSelect = onSelectCellularProfile,
            testTagPrefix = "settings_cellular"
        )

        HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)

        QualitySelectorGroup(
            groupLabel = stringResource(R.string.ps_settings_audio_downloads),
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
                title = stringResource(preset.titleRes),
                subtitle = stringResource(preset.subtitleRes),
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
            text = stringResource(R.string.ps_settings_audio_profile_title),
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        AudioEnhancementOptions.forEach { option ->
            SettingsRadioOptionRow(
                title = stringResource(option.titleRes),
                subtitle = stringResource(option.subtitleRes),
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
            text = stringResource(R.string.ps_settings_replaygain_title),
            style = AmpTextStyles.Headline,
            color = AmpColors.TextPrimary
        )

        ReplayGainOptions.forEach { option ->
            SettingsRadioOptionRow(
                title = stringResource(option.titleRes),
                subtitle = stringResource(option.subtitleRes),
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
                text = stringResource(R.string.ps_settings_crossfade_title),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary
            )
            Text(
                text = stringResource(R.string.ps_settings_crossfade_subtitle),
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
                text = stringResource(R.string.ps_settings_off),
                style = AmpTextStyles.Subhead.copy(
                    fontWeight = if (offSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (offSelected) dynamicColors.accent else AmpColors.TextPrimary
            )
            if (offSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.ps_selected_cd),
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
                        text = stringResource(R.string.ps_settings_crossfade_seconds, seconds),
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
