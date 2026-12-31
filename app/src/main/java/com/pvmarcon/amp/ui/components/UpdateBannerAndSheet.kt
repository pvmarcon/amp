package com.pvmarcon.amp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.AppRelease
import com.pvmarcon.amp.domain.model.UpdateState
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.tabular

/**
 * Non-intrusive pill banner displayed at the top of Home or Settings when a newer GitHub release
 * is available, downloading, or ready to install.
 */
@Composable
fun UpdateAvailableBanner(
    updateState: UpdateState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val bannerCopy: Pair<String, String>? = when (updateState) {
        is UpdateState.Available -> stringResource(R.string.update_available_title) to
            stringResource(R.string.update_banner_available_subtitle, updateState.release.tagName)
        is UpdateState.Downloading -> {
            val pct = (updateState.progress.coerceIn(0f, 1f) * 100).toInt()
            stringResource(R.string.update_downloading_title) to
                stringResource(R.string.update_banner_downloading_subtitle, updateState.release.tagName, pct)
        }
        is UpdateState.ReadyToInstall -> stringResource(R.string.update_ready_title) to
            stringResource(R.string.update_banner_ready_subtitle, updateState.release.tagName)
        else -> null
    }

    if (bannerCopy == null) return

    val openDetailsLabel = stringResource(R.string.update_banner_open_cd)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(width = 1.dp, color = AmpColors.Hairline, shape = AmpRadii.MediumShape)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = openDetailsLabel,
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            .testTag("update_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(AmpRadii.PillShape)
                .background(dynamicColors.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = dynamicColors.accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = bannerCopy.first,
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bannerCopy.second,
                style = AmpTextStyles.Footnote.tabular(),
                color = AmpColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AmpColors.TextTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Functional-layer modal bottom sheet displaying GitHub Release notes, determinate download
 * progress, and native APK installation CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    updateState: UpdateState,
    onDismiss: () -> Unit,
    onStartDownload: (AppRelease) -> Unit,
    onInstallApk: (String) -> Unit,
    onRetryCheck: (() -> Unit)? = null
) {
    val dynamicColors = LocalDynamicAlbumColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val release: AppRelease? = when (updateState) {
        is UpdateState.Available -> updateState.release
        is UpdateState.Downloading -> updateState.release
        is UpdateState.ReadyToInstall -> updateState.release
        else -> null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .padding(horizontal = AmpSpacing.Lg)
                .padding(bottom = AmpSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
            ) {
                Text(
                    text = stringResource(R.string.update_available_title),
                    style = AmpTextStyles.Title2,
                    color = AmpColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (release != null) {
                    Box(
                        modifier = Modifier
                            .clip(AmpRadii.PillShape)
                            .background(dynamicColors.accent.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = release.tagName,
                            style = AmpTextStyles.Caption1.tabular().copy(fontWeight = FontWeight.SemiBold),
                            color = dynamicColors.accent
                        )
                    }
                }
            }

            if (release != null) {
                val defaultNotes = stringResource(R.string.update_default_release_notes)
                val notes = release.releaseNotes.trim().ifBlank { defaultNotes }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(AmpRadii.MediumShape)
                        .background(AmpColors.Surface2)
                        .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
                        .verticalScroll(rememberScrollState())
                        .padding(AmpSpacing.Md)
                ) {
                    Text(
                        text = notes,
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.TextPrimary
                    )
                }
            }

            when (updateState) {
                is UpdateState.Available -> {
                    Button(
                        onClick = { onStartDownload(updateState.release) },
                        shape = AmpRadii.MediumShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dynamicColors.accent,
                            contentColor = dynamicColors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AmpSpacing.TouchTargetMin)
                            .testTag("update_sheet_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_update),
                            style = AmpTextStyles.Headline
                        )
                    }
                }

                is UpdateState.Downloading -> {
                    val progress = updateState.progress.coerceIn(0f, 1f)
                    val percent = (progress * 100).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.update_downloading_progress),
                                style = AmpTextStyles.Subhead,
                                color = AmpColors.TextPrimary
                            )
                            Text(
                                text = "$percent%",
                                style = AmpTextStyles.Footnote.tabular(),
                                color = AmpColors.TextSecondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(AmpRadii.PillShape),
                            color = dynamicColors.accent,
                            trackColor = AmpColors.Surface3,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }

                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstallApk(updateState.apkFilePath) },
                        shape = AmpRadii.MediumShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dynamicColors.accent,
                            contentColor = dynamicColors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AmpSpacing.TouchTargetMin)
                            .testTag("update_sheet_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_action_install),
                            style = AmpTextStyles.Headline
                        )
                    }
                }

                is UpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = AmpTextStyles.Subhead,
                        color = AmpColors.Error
                    )
                    if (onRetryCheck != null) {
                        Button(
                            onClick = onRetryCheck,
                            shape = AmpRadii.MediumShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = dynamicColors.accent,
                                contentColor = dynamicColors.onAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AmpSpacing.TouchTargetMin)
                                .testTag("update_sheet_confirm_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_retry),
                                style = AmpTextStyles.Headline
                            )
                        }
                    }
                }

                else -> {
                    Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AmpSpacing.TouchTargetMin)
                    .testTag("update_sheet_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.update_action_later),
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextSecondary
                )
            }
        }
    }
}
