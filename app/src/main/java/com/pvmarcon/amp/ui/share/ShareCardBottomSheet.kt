package com.pvmarcon.amp.ui.share

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ShareActionTarget {
    GENERIC,
    INSTAGRAM_STORIES
}

/**
 * Modal bottom sheet allowing the user to preview and share a native 9:16 or 1:1 track card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCardBottomSheet(
    data: ShareCardData,
    onDismiss: () -> Unit,
    onCreateShareLink: (suspend () -> Result<String>)? = null
) {
    val context = LocalContext.current
    val palette = LocalDynamicAlbumColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val instagramInstalled = remember(context) {
        SongShareLauncher.isInstagramInstalled(context)
    }

    var selectedFormat by remember { mutableStateOf(ShareCardFormat.STORIES_9_16) }
    var includeShareLink by remember { mutableStateOf(false) }
    var cachedShareUrl by remember(data.songId) { mutableStateOf<String?>(null) }
    var activeShareTarget by remember { mutableStateOf<ShareActionTarget?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isRendering = activeShareTarget != null

    fun buildLocalizedShareCaption(shareUrl: String?): String {
        val localized = AppLocaleHelper.localizedContext(context)
        val cleanTitle = data.title.trim().ifEmpty { localized.getString(R.string.share_untitled_song) }
        val cleanArtist = data.artist.trim()
        val baseCaption = if (cleanArtist.isNotEmpty()) {
            localized.getString(R.string.share_caption_with_artist, cleanTitle, cleanArtist)
        } else {
            localized.getString(R.string.share_caption_without_artist, cleanTitle)
        }
        val cleanUrl = shareUrl?.trim().orEmpty()
        return if (cleanUrl.isNotEmpty()) {
            "$baseCaption\n$cleanUrl"
        } else {
            baseCaption
        }
    }

    fun triggerShare(target: ShareActionTarget) {
        if (isRendering) return
        activeShareTarget = target
        statusMessage = null
        errorMessage = null

        scope.launch {
            try {
                val localized = AppLocaleHelper.localizedContext(context)
                var resolvedShareUrl: String? = null
                var linkFailed = false

                if (includeShareLink && onCreateShareLink != null) {
                    val existing = cachedShareUrl
                    if (existing != null) {
                        resolvedShareUrl = existing
                    } else {
                        val linkResult = onCreateShareLink()
                        val createdUrl = linkResult.getOrNull()?.trim().orEmpty()
                        if (createdUrl.isNotEmpty()) {
                            cachedShareUrl = createdUrl
                            resolvedShareUrl = createdUrl
                        } else {
                            linkFailed = true
                            includeShareLink = false
                            statusMessage = localized.getString(R.string.share_link_unavailable)
                        }
                    }
                }

                val renderResult = ShareCardRenderer.renderToCacheFile(
                    context = context,
                    data = data,
                    palette = palette,
                    format = selectedFormat
                )

                renderResult.fold(
                    onSuccess = { file ->
                        val caption = buildLocalizedShareCaption(shareUrl = resolvedShareUrl)
                        val launched = when (target) {
                            ShareActionTarget.GENERIC -> {
                                if (linkFailed) {
                                    delay(500)
                                }
                                SongShareLauncher.shareGeneric(
                                    context = context,
                                    imageFile = file,
                                    caption = caption
                                )
                            }

                            ShareActionTarget.INSTAGRAM_STORIES -> {
                                if (resolvedShareUrl != null) {
                                    statusMessage = localized.getString(R.string.share_link_copied_stories)
                                    delay(450)
                                } else if (linkFailed) {
                                    delay(500)
                                }
                                val topHex = colorChannelsToHex(
                                    palette.ambientTop.red,
                                    palette.ambientTop.green,
                                    palette.ambientTop.blue
                                )
                                val bottomHex = colorChannelsToHex(
                                    palette.ambientBottom.red,
                                    palette.ambientBottom.green,
                                    palette.ambientBottom.blue
                                )
                                SongShareLauncher.shareToInstagramStories(
                                    context = context,
                                    imageFile = file,
                                    topColorHex = topHex,
                                    bottomColorHex = bottomHex,
                                    fallbackCaption = caption,
                                    shareUrl = resolvedShareUrl
                                ).launched
                            }
                        }

                        if (launched) {
                            onDismiss()
                        } else {
                            errorMessage = localized.getString(R.string.share_error_open_menu)
                        }
                    },
                    onFailure = {
                        errorMessage = localized.getString(R.string.share_error_render_card)
                    }
                )
            } finally {
                activeShareTarget = null
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isRendering) onDismiss() },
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = AmpSpacing.Lg)
                .padding(bottom = AmpSpacing.Lg)
                .testTag("share_card_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.share_sheet_title),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AmpSpacing.Sm)
            )

            // Segmented format selector
            ShareFormatToggle(
                selectedFormat = selectedFormat,
                accentColor = palette.accent,
                enabled = !isRendering,
                onSelectFormat = { selectedFormat = it }
            )

            Spacer(modifier = Modifier.height(AmpSpacing.Md))

            // Live Compose card preview
            ShareCardPreview(
                data = data,
                palette = palette,
                format = selectedFormat
            )

            if (onCreateShareLink != null) {
                Spacer(modifier = Modifier.height(AmpSpacing.Md))
                ShareLinkOptInRow(
                    checked = includeShareLink,
                    accentColor = palette.accent,
                    enabled = !isRendering,
                    onCheckedChange = { checked ->
                        includeShareLink = checked
                        if (!checked) {
                            statusMessage = null
                        }
                    }
                )
            }

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                Text(
                    text = statusMessage.orEmpty(),
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                Text(
                    text = errorMessage.orEmpty(),
                    style = AmpTextStyles.Footnote,
                    color = AmpColors.Error,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(AmpSpacing.Md))

            // Primary action: generic Android Sharesheet
            ShareActionButton(
                label = stringResource(R.string.share_action_share),
                icon = Icons.Rounded.Share,
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                borderColor = Color.Transparent,
                isLoading = activeShareTarget == ShareActionTarget.GENERIC,
                enabled = !isRendering,
                testTag = "share_card_generic_button",
                onClick = { triggerShare(ShareActionTarget.GENERIC) }
            )

            // Secondary action: direct Instagram Stories (only when installed)
            if (instagramInstalled) {
                Spacer(modifier = Modifier.height(AmpSpacing.Xs))
                ShareActionButton(
                    label = stringResource(R.string.share_action_instagram_stories),
                    icon = Icons.Rounded.AutoStories,
                    containerColor = AmpColors.Surface2,
                    contentColor = AmpColors.TextPrimary,
                    borderColor = AmpColors.Hairline,
                    isLoading = activeShareTarget == ShareActionTarget.INSTAGRAM_STORIES,
                    enabled = !isRendering,
                    testTag = "share_card_instagram_button",
                    onClick = { triggerShare(ShareActionTarget.INSTAGRAM_STORIES) }
                )
            }
        }
    }
}

@Composable
private fun ShareLinkOptInRow(
    checked: Boolean,
    accentColor: Color,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface2)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            .testTag("share_include_link_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.share_include_link_title),
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.share_include_link_subtitle),
                style = AmpTextStyles.Caption1,
                color = AmpColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AmpColors.TextPrimary,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = AmpColors.TextSecondary,
                uncheckedTrackColor = AmpColors.Surface3,
                uncheckedBorderColor = AmpColors.Hairline
            )
        )
    }
}

@Composable
private fun ShareFormatToggle(
    selectedFormat: ShareCardFormat,
    accentColor: Color,
    enabled: Boolean,
    onSelectFormat: (ShareCardFormat) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AmpRadii.MediumShape)
            .background(AmpColors.Surface2)
            .border(1.dp, AmpColors.Hairline, AmpRadii.MediumShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val options = listOf(
            ShareCardFormat.STORIES_9_16 to "share_format_stories",
            ShareCardFormat.SQUARE_1_1 to "share_format_square"
        )
        options.forEach { (format, tag) ->
            val isSelected = selectedFormat == format
            val bgColor = if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent
            val borderColor = if (isSelected) accentColor.copy(alpha = 0.55f) else Color.Transparent
            val textColor = if (isSelected) AmpColors.TextPrimary else AmpColors.TextSecondary
            val formatLabel = when (format) {
                ShareCardFormat.STORIES_9_16 -> stringResource(R.string.share_format_stories)
                ShareCardFormat.SQUARE_1_1 -> stringResource(R.string.share_format_square)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                    .clip(AmpRadii.SmallShape)
                    .background(bgColor)
                    .border(1.dp, borderColor, AmpRadii.SmallShape)
                    .semantics(mergeDescendants = true) {
                        selected = isSelected
                    }
                    .clickable(
                        enabled = enabled,
                        role = Role.Tab,
                        onClick = { onSelectFormat(format) }
                    )
                    .testTag(tag),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatLabel,
                    style = AmpTextStyles.Footnote.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShareCardPreview(
    data: ShareCardData,
    palette: DynamicAlbumPalette,
    format: ShareCardFormat
) {
    val isStories = format == ShareCardFormat.STORIES_9_16
    val previewHeight = if (isStories) 288.dp else 224.dp
    val outerCorner = 16.dp
    val innerCardCorner = 12.dp
    val fallbackTitle = stringResource(R.string.share_fallback_untitled)
    val fallbackArtist = stringResource(R.string.share_fallback_unknown_artist)
    val cleanTitle = data.title.trim().ifEmpty { fallbackTitle }
    val cleanArtist = data.artist.trim().ifEmpty { fallbackArtist }
    val cleanAlbum = data.album.trim().takeIf {
        it.isNotEmpty() && !it.equals(cleanTitle, ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .height(previewHeight)
            .aspectRatio(format.aspectRatio)
            .shadow(elevation = 16.dp, shape = RoundedCornerShape(outerCorner))
            .clip(RoundedCornerShape(outerCorner))
            .background(
                Brush.verticalGradient(
                    0.0f to palette.ambientTop,
                    0.56f to palette.ambientBottom,
                    1.0f to Color(0xFF0A0A0C)
                )
            )
            .border(1.dp, AmpColors.GlassBorder, RoundedCornerShape(outerCorner))
            .padding(
                horizontal = if (isStories) 12.dp else 34.dp,
                vertical = 12.dp
            )
            .testTag("share_card_preview"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(innerCardCorner))
                .background(AmpColors.GlassRegular)
                .border(0.5.dp, AmpColors.GlassBorder, RoundedCornerShape(innerCardCorner))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArtworkImage(
                coverArtId = data.coverArtId,
                coverArtUrl = data.coverArtUrl,
                contentDescription = stringResource(R.string.share_preview_cover_cd, data.album),
                cornerRadius = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(elevation = 8.dp, shape = RoundedCornerShape(8.dp))
            )

            Spacer(modifier = Modifier.height(if (isStories) 10.dp else 8.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = cleanTitle,
                    style = AmpTextStyles.Caption1.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isStories) 12.sp else 11.sp,
                        lineHeight = 14.sp
                    ),
                    color = AmpColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cleanArtist,
                    style = AmpTextStyles.Caption2.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    ),
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (cleanAlbum != null) {
                    Text(
                        text = cleanAlbum,
                        style = AmpTextStyles.Caption2.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 9.sp,
                            lineHeight = 11.sp
                        ),
                        color = AmpColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(AmpRadii.MediumShape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.6f))
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor, AmpRadii.MediumShape)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {}
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
        Text(
            text = if (isLoading) stringResource(R.string.share_generating_card) else label,
            style = AmpTextStyles.Headline,
            color = contentColor
        )
    }
}
