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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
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
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalDynamicAlbumColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val instagramInstalled = remember(context) {
        SongShareLauncher.isInstagramInstalled(context)
    }

    var selectedFormat by remember { mutableStateOf(ShareCardFormat.STORIES_9_16) }
    var activeShareTarget by remember { mutableStateOf<ShareActionTarget?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isRendering = activeShareTarget != null

    fun triggerShare(target: ShareActionTarget) {
        if (isRendering) return
        activeShareTarget = target
        errorMessage = null

        scope.launch {
            val renderResult = ShareCardRenderer.renderToCacheFile(
                context = context,
                data = data,
                palette = palette,
                format = selectedFormat
            )
            activeShareTarget = null

            renderResult.fold(
                onSuccess = { file ->
                    val caption = buildShareCaption(data)
                    val launched = when (target) {
                        ShareActionTarget.GENERIC -> {
                            SongShareLauncher.shareGeneric(
                                context = context,
                                imageFile = file,
                                caption = caption
                            )
                        }

                        ShareActionTarget.INSTAGRAM_STORIES -> {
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
                                fallbackCaption = caption
                            )
                        }
                    }

                    if (launched) {
                        onDismiss()
                    } else {
                        errorMessage = "Não foi possível abrir o menu de compartilhamento."
                    }
                },
                onFailure = {
                    errorMessage = "Não foi possível gerar a imagem do card. Tente novamente."
                }
            )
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
                .navigationBarsPadding()
                .padding(horizontal = AmpSpacing.Lg)
                .padding(bottom = AmpSpacing.Lg)
                .testTag("share_card_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Compartilhar música",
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

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(AmpSpacing.Sm))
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
                label = "Compartilhar",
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
                    label = "Instagram Stories",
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
                    text = format.label,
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
    val previewHeight = if (isStories) 300.dp else 232.dp
    val outerCorner = 16.dp
    val innerCardCorner = 12.dp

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
            .padding(if (isStories) 12.dp else 14.dp)
            .testTag("share_card_preview"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(innerCardCorner))
                .background(AmpColors.GlassRegular)
                .border(0.5.dp, AmpColors.GlassBorder, RoundedCornerShape(innerCardCorner))
                .padding(if (isStories) 10.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArtworkImage(
                coverArtId = data.coverArtId,
                coverArtUrl = data.coverArtUrl,
                contentDescription = "Prévia da capa de ${data.album}",
                cornerRadius = 8.dp,
                modifier = if (isStories) {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                } else {
                    Modifier
                        .size(104.dp)
                }
            )

            Spacer(modifier = Modifier.height(if (isStories) 10.dp else 8.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = data.title.ifBlank { "Sem título" },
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
                    text = data.artist.ifBlank { "Artista desconhecido" },
                    style = AmpTextStyles.Caption2.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    ),
                    color = AmpColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (data.qualityBadge.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(AmpRadii.PillShape)
                            .background(AmpColors.Surface2)
                            .border(0.5.dp, AmpColors.Hairline, AmpRadii.PillShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                        Text(
                            text = data.qualityBadge,
                            style = AmpTextStyles.Caption2.copy(fontSize = 8.sp, lineHeight = 10.sp),
                            color = AmpColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isStories) 10.dp else 6.dp))
            HorizontalDivider(thickness = 0.5.dp, color = AmpColors.Hairline)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                    Text(
                        text = "amp",
                        style = AmpTextStyles.Caption2.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            lineHeight = 11.sp
                        ),
                        color = AmpColors.TextPrimary
                    )
                }
                Text(
                    text = "Tocando agora",
                    style = AmpTextStyles.Caption2.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 8.sp,
                        lineHeight = 10.sp
                    ),
                    color = AmpColors.TextTertiary
                )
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
            text = if (isLoading) "Gerando card…" else label,
            style = AmpTextStyles.Headline,
            color = contentColor
        )
    }
}
