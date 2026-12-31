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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.tabular
import java.util.Locale

@Composable
internal fun SlskdUnconfiguredCard(
    accentColor: Color,
    onAccentColor: Color,
    onOpenSettings: () -> Unit,
    contentBottomPadding: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AmpSpacing.Md)
            .padding(bottom = contentBottomPadding),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AmpRadii.LargeShape)
                .background(AmpColors.Surface1)
                .border(1.dp, AmpColors.Hairline, AmpRadii.LargeShape)
                .padding(AmpSpacing.Lg)
                .testTag("discover_slskd_unconfigured_card"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.disc_slskd_unconfigured_title),
                style = AmpTextStyles.Title3,
                color = AmpColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.disc_slskd_unconfigured_subtitle),
                style = AmpTextStyles.Subhead,
                color = AmpColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AmpSpacing.Xs))
            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("discover_slskd_configure_button"),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                )
            ) {
                Text(
                    text = stringResource(R.string.disc_slskd_configure_action),
                    style = AmpTextStyles.Headline
                )
            }
        }
    }
}

@Composable
internal fun SlskdAlbumResultCard(
    album: SlskdAlbumResult,
    isEnqueued: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onDownloadClick: () -> Unit
) {
    val trackLabel = if (album.trackCount == 1) {
        stringResource(R.string.disc_slskd_track_count_one)
    } else {
        stringResource(R.string.disc_slskd_track_count_many, album.trackCount)
    }
    val metadataLine = "$trackLabel · ${formatBytesMb(album.totalSizeBytes)} · @${album.username}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface1)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .padding(AmpSpacing.Md)
            .semantics(mergeDescendants = true) {}
            .testTag("discover_slskd_card_${album.id}"),
        verticalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = album.displayTitle,
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = album.displayArtist,
                    style = AmpTextStyles.Subhead,
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = AmpColors.Surface2,
                shape = AmpRadii.PillShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (album.isLossless) accentColor.copy(alpha = 0.55f) else AmpColors.Hairline
                )
            ) {
                Text(
                    text = album.formatLabel,
                    style = AmpTextStyles.Caption2.tabular(),
                    color = if (album.isLossless) accentColor else AmpColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = AmpSpacing.Xs, vertical = 4.dp)
                )
            }
        }

        Text(
            text = metadataLine,
            style = AmpTextStyles.Footnote.tabular(),
            color = AmpColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AmpColors.Surface2,
                shape = AmpRadii.PillShape,
                border = BorderStroke(1.dp, AmpColors.Hairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = AmpSpacing.Xs, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xxs)
                ) {
                    Icon(
                        imageVector = if (album.hasFreeUploadSlot) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Schedule
                        },
                        contentDescription = null,
                        tint = if (album.hasFreeUploadSlot) AmpColors.Success else AmpColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (album.hasFreeUploadSlot) {
                            stringResource(R.string.disc_slskd_free_slot)
                        } else {
                            stringResource(R.string.disc_slskd_queue_length, album.queueLength)
                        },
                        style = AmpTextStyles.Caption1.tabular(),
                        color = if (album.hasFreeUploadSlot) AmpColors.Success else AmpColors.TextSecondary
                    )
                }
            }

            Button(
                onClick = onDownloadClick,
                enabled = !isEnqueued,
                modifier = Modifier
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .testTag("discover_slskd_download_${album.id}"),
                shape = AmpRadii.MediumShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor,
                    disabledContainerColor = AmpColors.Surface2,
                    disabledContentColor = AmpColors.TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Xs)
            ) {
                Icon(
                    imageVector = if (isEnqueued) Icons.Rounded.Check else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = if (isEnqueued) AmpColors.Success else onAccentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AmpSpacing.Xxs))
                Text(
                    text = if (isEnqueued) {
                        stringResource(R.string.disc_slskd_enqueued)
                    } else {
                        stringResource(R.string.disc_slskd_download)
                    },
                    style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

internal fun formatBytesMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f MB", mb.coerceAtLeast(1.0))
    }
}
