package com.pvmarcon.amp.ui.screens.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.SlskdTransferItem
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiscoverTransfersSheet(
    transfers: List<SlskdTransferItem>,
    isLoadingTransfers: Boolean,
    isSyncingLibrary: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onRefreshTransfers: () -> Unit,
    onSyncNavidromeLibrary: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AmpColors.Surface1,
        contentColor = AmpColors.TextPrimary,
        shape = RoundedCornerShape(topStart = AmpRadii.Large, topEnd = AmpRadii.Large),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = AmpColors.TextTertiary)
        },
        modifier = Modifier.testTag("discover_transfers_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AmpSpacing.Md)
                .padding(bottom = AmpSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.disc_transfers_title),
                        style = AmpTextStyles.Title3,
                        color = AmpColors.TextPrimary
                    )
                    if (transfers.isNotEmpty()) {
                        val activeCount = transfers.count { it.isInProgress }
                        val summary = when {
                            activeCount > 0 -> stringResource(
                                R.string.disc_transfers_summary_active,
                                activeCount,
                                transfers.size
                            )
                            transfers.size == 1 -> stringResource(R.string.disc_transfers_summary_total_one)
                            else -> stringResource(R.string.disc_transfers_summary_total_many, transfers.size)
                        }
                        Text(
                            text = summary,
                            style = AmpTextStyles.Footnote.tabular(),
                            color = AmpColors.TextSecondary
                        )
                    }
                }

                TextButton(
                    onClick = onRefreshTransfers,
                    enabled = !isLoadingTransfers,
                    modifier = Modifier
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .testTag("discover_transfers_refresh_button")
                ) {
                    if (isLoadingTransfers) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = accentColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(AmpSpacing.Xxs))
                    Text(
                        text = stringResource(R.string.disc_action_refresh),
                        style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor
                    )
                }
            }

            Button(
                onClick = onSyncNavidromeLibrary,
                enabled = !isSyncingLibrary,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("discover_transfers_sync_button"),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor,
                    disabledContainerColor = AmpColors.Surface2,
                    disabledContentColor = AmpColors.TextSecondary
                ),
                contentPadding = PaddingValues(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            ) {
                if (isSyncingLibrary) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = AmpColors.TextSecondary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(AmpSpacing.Xs))
                Text(
                    text = if (isSyncingLibrary) {
                        stringResource(R.string.disc_transfers_syncing_library)
                    } else {
                        stringResource(R.string.disc_transfers_sync_navidrome)
                    },
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            when {
                isLoadingTransfers && transfers.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.5.dp
                        )
                    }
                }

                transfers.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.disc_transfers_empty),
                            style = AmpTextStyles.Subhead,
                            color = AmpColors.TextSecondary
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .testTag("discover_transfers_list"),
                        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
                    ) {
                        items(
                            items = transfers,
                            key = { it.id },
                            contentType = { "slskd_transfer_row" }
                        ) { transfer ->
                            SlskdTransferRow(
                                item = transfer,
                                accentColor = accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlskdTransferRow(
    item: SlskdTransferItem,
    accentColor: Color
) {
    val progressFraction = (item.percentComplete / 100f).coerceIn(0f, 1f)
    val percentInt = item.percentComplete.roundToInt().coerceIn(0, 100)

    val (stateLabel, stateColor, stateIcon) = when {
        item.isCompleted -> Triple(
            stringResource(R.string.disc_transfer_state_completed),
            AmpColors.Success,
            Icons.Rounded.CheckCircle
        )
        item.isFailed -> Triple(
            stringResource(R.string.disc_transfer_state_failed),
            AmpColors.Error,
            Icons.Rounded.ErrorOutline
        )
        item.isInProgress -> Triple(
            stringResource(R.string.disc_transfer_state_downloading),
            accentColor,
            Icons.Rounded.Download
        )
        else -> Triple(
            item.state.ifBlank { stringResource(R.string.disc_transfer_state_queued) },
            AmpColors.TextSecondary,
            Icons.Rounded.Download
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface2)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .padding(AmpSpacing.Sm)
            .semantics(mergeDescendants = true) {}
            .testTag("discover_transfer_row_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${item.username} · ${formatBytesMb(item.bytesTransferred)} / ${formatBytesMb(item.sizeBytes)}",
                    style = AmpTextStyles.Footnote.tabular(),
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = AmpColors.Surface1,
                shape = AmpRadii.PillShape,
                border = BorderStroke(1.dp, AmpColors.Hairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = AmpSpacing.Xs, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = stateIcon,
                        contentDescription = null,
                        tint = stateColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stateLabel,
                        style = AmpTextStyles.Caption2,
                        color = stateColor
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(AmpRadii.PillShape),
                color = when {
                    item.isCompleted -> AmpColors.Success
                    item.isFailed -> AmpColors.Error
                    else -> accentColor
                },
                trackColor = AmpColors.Surface3
            )

            Text(
                text = "$percentInt%",
                style = AmpTextStyles.Caption1.tabular(),
                color = AmpColors.TextSecondary
            )
        }
    }
}
