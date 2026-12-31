package com.pvmarcon.amp.ui.share

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.ui.components.ArtworkImage
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpMotion
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.AmpSpacing
import com.pvmarcon.amp.ui.theme.AmpTextStyles
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.LocalDynamicAlbumColors
import com.pvmarcon.amp.ui.theme.LocalReducedMotion
import com.pvmarcon.amp.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LyricsShareStep {
    SELECT_LINES,
    PREVIEW_AND_SHARE
}

private enum class LyricsShareTarget {
    INSTAGRAM_STORIES,
    WHATSAPP,
    MORE_APPS
}

/**
 * 2-step ModalBottomSheet for selecting up to 4 lyric lines and exporting a minimalist
 * Spotify-style lyrics share card to Instagram Stories, WhatsApp, or any app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsShareBottomSheet(
    song: Song,
    lyrics: SyncedLyrics?,
    coverArtUrl: String?,
    isDemoMode: Boolean,
    onDismiss: () -> Unit,
    dynamicPalette: DynamicAlbumPalette = LocalDynamicAlbumColors.current,
    onCreateShareLink: (suspend () -> Result<String>)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectableLines = remember(lyrics) { extractSelectableLines(lyrics) }
    var currentStep by remember(song.id) { mutableStateOf(LyricsShareStep.SELECT_LINES) }
    var selectedIndices by remember(song.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedTheme by remember { mutableStateOf(LyricsCardTheme.OLED_BLACK) }
    var selectedFormat by remember { mutableStateOf(LyricsShareFormat.CARD) }
    var includeShareLink by remember { mutableStateOf(false) }
    var cachedShareUrl by remember(song.id) { mutableStateOf<String?>(null) }
    var activeTarget by remember { mutableStateOf<LyricsShareTarget?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val orderedLines = remember(selectableLines, selectedIndices) {
        orderedSelectedLines(selectableLines, selectedIndices)
    }
    val isRendering = activeTarget != null
    val canIncludeShareLink = !isDemoMode && onCreateShareLink != null

    fun buildCaption(shareUrl: String?): String {
        val localized = AppLocaleHelper.localizedContext(context)
        val cleanTitle = song.title.trim().ifEmpty { localized.getString(R.string.share_untitled_song) }
        val cleanArtist = song.artist.trim()
        val baseCaption = if (cleanArtist.isNotEmpty()) {
            localized.getString(R.string.share_caption_with_artist, cleanTitle, cleanArtist)
        } else {
            localized.getString(R.string.share_caption_without_artist, cleanTitle)
        }
        val cleanUrl = shareUrl?.trim().orEmpty()
        return if (cleanUrl.isNotEmpty()) "$baseCaption\n$cleanUrl" else baseCaption
    }

    fun triggerShare(target: LyricsShareTarget) {
        if (isRendering || orderedLines.isEmpty()) return
        activeTarget = target
        statusMessage = null
        errorMessage = null

        scope.launch {
            try {
                val localized = AppLocaleHelper.localizedContext(context)
                var resolvedShareUrl: String? = null
                var linkFailed = false

                if (includeShareLink && canIncludeShareLink && onCreateShareLink != null) {
                    val existing = cachedShareUrl
                    if (existing != null) {
                        resolvedShareUrl = existing
                    } else {
                        val createdUrl = onCreateShareLink().getOrNull()?.trim().orEmpty()
                        if (createdUrl.isNotEmpty()) {
                            cachedShareUrl = createdUrl
                            resolvedShareUrl = createdUrl
                        } else {
                            linkFailed = true
                            includeShareLink = false
                            statusMessage = localized.getString(R.string.lshare_link_unavailable)
                        }
                    }
                }

                val cardData = LyricsShareCardData(
                    songId = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    coverArtId = song.coverArtId,
                    coverArtUrl = coverArtUrl,
                    selectedLines = orderedLines
                )

                val renderResult = LyricsShareCardRenderer.renderToCacheFile(
                    context = context,
                    data = cardData,
                    palette = dynamicPalette,
                    theme = selectedTheme,
                    format = selectedFormat
                )

                renderResult.fold(
                    onSuccess = { file ->
                        val caption = buildCaption(resolvedShareUrl)
                        val launched = when (target) {
                            LyricsShareTarget.INSTAGRAM_STORIES -> {
                                if (resolvedShareUrl != null) {
                                    statusMessage = localized.getString(R.string.lshare_link_copied_stories)
                                    delay(450)
                                } else if (linkFailed) {
                                    delay(500)
                                }
                                val topHex = colorChannelsToHex(
                                    dynamicPalette.ambientTop.red,
                                    dynamicPalette.ambientTop.green,
                                    dynamicPalette.ambientTop.blue
                                )
                                val bottomHex = colorChannelsToHex(
                                    dynamicPalette.ambientBottom.red,
                                    dynamicPalette.ambientBottom.green,
                                    dynamicPalette.ambientBottom.blue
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

                            LyricsShareTarget.WHATSAPP -> {
                                if (linkFailed) delay(500)
                                SongShareLauncher.shareToWhatsApp(
                                    context = context,
                                    imageFile = file,
                                    caption = caption
                                )
                            }

                            LyricsShareTarget.MORE_APPS -> {
                                if (linkFailed) delay(500)
                                SongShareLauncher.shareGeneric(
                                    context = context,
                                    imageFile = file,
                                    caption = caption
                                )
                            }
                        }

                        if (launched) {
                            onDismiss()
                        } else {
                            errorMessage = localized.getString(R.string.lshare_error_launch)
                        }
                    },
                    onFailure = {
                        errorMessage = localized.getString(R.string.lshare_error_render)
                    }
                )
            } finally {
                activeTarget = null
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
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val duration = if (reducedMotion) AmpMotion.ReducedMotionDurationMs else 240
                fadeIn(tween(duration, easing = AmpMotion.AmpEasing)) togetherWith
                    fadeOut(tween(duration / 2, easing = AmpMotion.AmpEasing))
            },
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("lyrics_share_sheet"),
            label = "lyrics_share_step"
        ) { step ->
            when (step) {
                LyricsShareStep.SELECT_LINES -> SelectLyricsStepContent(
                    lines = selectableLines,
                    selectedIndices = selectedIndices,
                    accentColor = dynamicPalette.accent,
                    onAccentColor = dynamicPalette.onAccent,
                    onToggleLine = { index ->
                        val next = toggleLineSelection(selectedIndices, index)
                        if (next != selectedIndices) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndices = next
                        }
                    },
                    onContinue = {
                        statusMessage = null
                        errorMessage = null
                        currentStep = LyricsShareStep.PREVIEW_AND_SHARE
                    }
                )

                LyricsShareStep.PREVIEW_AND_SHARE -> PreviewAndShareStepContent(
                    song = song,
                    coverArtUrl = coverArtUrl,
                    selectedLines = orderedLines,
                    palette = dynamicPalette,
                    selectedTheme = selectedTheme,
                    selectedFormat = selectedFormat,
                    canIncludeShareLink = canIncludeShareLink,
                    includeShareLink = includeShareLink,
                    activeTarget = activeTarget,
                    statusMessage = statusMessage,
                    errorMessage = errorMessage,
                    onBack = { currentStep = LyricsShareStep.SELECT_LINES },
                    onSelectTheme = { selectedTheme = it },
                    onSelectFormat = { selectedFormat = it },
                    onToggleShareLink = { checked ->
                        includeShareLink = checked
                        if (!checked) statusMessage = null
                    },
                    onShareTarget = ::triggerShare
                )
            }
        }
    }
}

@Composable
private fun SelectLyricsStepContent(
    lines: List<String>,
    selectedIndices: Set<Int>,
    accentColor: Color,
    onAccentColor: Color,
    onToggleLine: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val selectedCount = selectedIndices.size
    val isAtLimit = selectedCount >= MAX_LYRICS_SHARE_LINES

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AmpSpacing.Lg)
            .padding(bottom = AmpSpacing.Lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lshare_sheet_title),
                    style = AmpTextStyles.Headline,
                    color = AmpColors.TextPrimary
                )
                Text(
                    text = if (isAtLimit) {
                        stringResource(R.string.lshare_max_reached, MAX_LYRICS_SHARE_LINES)
                    } else {
                        stringResource(R.string.lshare_select_subtitle, MAX_LYRICS_SHARE_LINES)
                    },
                    style = AmpTextStyles.Footnote,
                    color = if (isAtLimit) accentColor else AmpColors.TextSecondary
                )
            }

            Box(
                modifier = Modifier
                    .clip(AmpRadii.PillShape)
                    .background(
                        if (selectedCount > 0) accentColor.copy(alpha = 0.20f) else AmpColors.Surface2
                    )
                    .border(
                        width = 1.dp,
                        color = if (selectedCount > 0) accentColor.copy(alpha = 0.55f) else AmpColors.Hairline,
                        shape = AmpRadii.PillShape
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("lyrics_share_counter"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.lshare_counter, selectedCount, MAX_LYRICS_SHARE_LINES),
                    style = AmpTextStyles.Footnote.copy(fontWeight = FontWeight.SemiBold).tabular(),
                    color = if (selectedCount > 0) AmpColors.TextPrimary else AmpColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 380.dp)
                .testTag("lyrics_share_lines_list"),
            contentPadding = PaddingValues(vertical = AmpSpacing.Xxs),
            verticalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            itemsIndexed(
                items = lines,
                key = { index, _ -> index },
                contentType = { _, _ -> "selectable_lyric_line" }
            ) { index, lineText ->
                val isSelected = index in selectedIndices
                val bgColor = when {
                    isSelected -> accentColor.copy(alpha = 0.22f)
                    else -> AmpColors.Surface2.copy(alpha = if (isAtLimit) 0.35f else 0.70f)
                }
                val borderColor = if (isSelected) {
                    accentColor.copy(alpha = 0.75f)
                } else {
                    AmpColors.Hairline
                }
                val textColor = when {
                    isSelected -> AmpColors.TextPrimary
                    isAtLimit -> AmpColors.TextSecondary.copy(alpha = 0.55f)
                    else -> AmpColors.TextPrimary.copy(alpha = 0.90f)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
                        .clip(AmpRadii.MediumShape)
                        .background(bgColor)
                        .border(1.dp, borderColor, AmpRadii.MediumShape)
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                        }
                        .clickable(
                            role = Role.Checkbox,
                            onClick = { onToggleLine(index) }
                        )
                        .padding(horizontal = AmpSpacing.Md, vertical = AmpSpacing.Sm)
                        .testTag("lyrics_share_line_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
                ) {
                    Text(
                        text = lineText,
                        style = AmpTextStyles.Body.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = textColor,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        val canContinue = selectedCount > 0
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .clip(AmpRadii.MediumShape)
                .background(if (canContinue) accentColor else AmpColors.Surface3)
                .clickable(
                    enabled = canContinue,
                    role = Role.Button,
                    onClick = onContinue
                )
                .testTag("lyrics_share_continue_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.lshare_continue),
                style = AmpTextStyles.Headline,
                color = if (canContinue) onAccentColor else AmpColors.TextTertiary
            )
        }
    }
}

@Composable
private fun PreviewAndShareStepContent(
    song: Song,
    coverArtUrl: String?,
    selectedLines: List<String>,
    palette: DynamicAlbumPalette,
    selectedTheme: LyricsCardTheme,
    selectedFormat: LyricsShareFormat,
    canIncludeShareLink: Boolean,
    includeShareLink: Boolean,
    activeTarget: LyricsShareTarget?,
    statusMessage: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onSelectTheme: (LyricsCardTheme) -> Unit,
    onSelectFormat: (LyricsShareFormat) -> Unit,
    onToggleShareLink: (Boolean) -> Unit,
    onShareTarget: (LyricsShareTarget) -> Unit
) {
    val isRendering = activeTarget != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AmpSpacing.Lg)
            .padding(bottom = AmpSpacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header with Back button to edit line selection
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                enabled = !isRendering,
                modifier = Modifier
                    .size(AmpSpacing.TouchTargetMin)
                    .testTag("lyrics_share_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.lshare_back_cd),
                    tint = AmpColors.TextPrimary
                )
            }
            Text(
                text = stringResource(R.string.lshare_preview_title),
                style = AmpTextStyles.Headline,
                color = AmpColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Sm))

        // Live minimalist Spotify-style rounded lyrics card preview
        LyricsCardLivePreview(
            song = song,
            coverArtUrl = coverArtUrl,
            selectedLines = selectedLines,
            palette = palette,
            theme = selectedTheme,
            format = selectedFormat
        )

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        // Theme selector pills (Black / Album / Dark)
        LyricsThemeSelector(
            selectedTheme = selectedTheme,
            accentColor = palette.accent,
            enabled = !isRendering,
            onSelectTheme = onSelectTheme
        )

        Spacer(modifier = Modifier.height(AmpSpacing.Xs))

        // Format selector pills (Card / Story 9:16)
        LyricsFormatSelector(
            selectedFormat = selectedFormat,
            accentColor = palette.accent,
            enabled = !isRendering,
            onSelectFormat = onSelectFormat
        )

        if (canIncludeShareLink) {
            Spacer(modifier = Modifier.height(AmpSpacing.Sm))
            LyricsShareLinkToggle(
                checked = includeShareLink,
                accentColor = palette.accent,
                enabled = !isRendering,
                onCheckedChange = onToggleShareLink
            )
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(AmpSpacing.Xs))
            Text(
                text = statusMessage,
                style = AmpTextStyles.Footnote,
                color = AmpColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(AmpSpacing.Xs))
            Text(
                text = errorMessage,
                style = AmpTextStyles.Footnote,
                color = AmpColors.Error,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(AmpSpacing.Md))

        LyricsShareActionButton(
            label = stringResource(R.string.lshare_action_instagram),
            icon = Icons.Rounded.AutoStories,
            containerColor = palette.accent,
            contentColor = palette.onAccent,
            borderColor = Color.Transparent,
            isLoading = activeTarget == LyricsShareTarget.INSTAGRAM_STORIES,
            enabled = !isRendering,
            testTag = "lyrics_share_instagram_button",
            onClick = { onShareTarget(LyricsShareTarget.INSTAGRAM_STORIES) }
        )

        Spacer(modifier = Modifier.height(AmpSpacing.Xs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Xs)
        ) {
            LyricsShareActionButton(
                label = stringResource(R.string.lshare_action_whatsapp),
                icon = Icons.Rounded.ChatBubbleOutline,
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                borderColor = AmpColors.Hairline,
                isLoading = activeTarget == LyricsShareTarget.WHATSAPP,
                enabled = !isRendering,
                testTag = "lyrics_share_whatsapp_button",
                onClick = { onShareTarget(LyricsShareTarget.WHATSAPP) },
                modifier = Modifier.weight(1f)
            )
            LyricsShareActionButton(
                label = stringResource(R.string.lshare_action_more),
                icon = Icons.Rounded.Share,
                containerColor = AmpColors.Surface2,
                contentColor = AmpColors.TextPrimary,
                borderColor = AmpColors.Hairline,
                isLoading = activeTarget == LyricsShareTarget.MORE_APPS,
                enabled = !isRendering,
                testTag = "lyrics_share_more_button",
                onClick = { onShareTarget(LyricsShareTarget.MORE_APPS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LyricsCardLivePreview(
    song: Song,
    coverArtUrl: String?,
    selectedLines: List<String>,
    palette: DynamicAlbumPalette,
    theme: LyricsCardTheme,
    format: LyricsShareFormat
) {
    val isStory = format == LyricsShareFormat.STORY
    val previewHeight = if (isStory) 300.dp else 264.dp
    val outerShape = RoundedCornerShape(18.dp)
    val cardShape = RoundedCornerShape(14.dp)

    val backdropBrush = when (theme) {
        LyricsCardTheme.OLED_BLACK -> Brush.verticalGradient(
            listOf(Color(0xFF141418), Color(0xFF0A0A0C), Color(0xFF060608))
        )

        LyricsCardTheme.ALBUM_DYNAMIC -> Brush.verticalGradient(
            listOf(palette.ambientTop, palette.ambientBottom, Color(0xFF070709))
        )

        LyricsCardTheme.DARK_SLATE -> Brush.verticalGradient(
            listOf(Color(0xFF121214), Color(0xFF0A0A0C), Color(0xFF050507))
        )
    }

    val cardColor = when (theme) {
        LyricsCardTheme.OLED_BLACK -> Color(0xFF000000)
        LyricsCardTheme.ALBUM_DYNAMIC -> remember(palette) { deriveLyricsDynamicCardColor(palette) }
        LyricsCardTheme.DARK_SLATE -> AmpColors.Surface1
    }

    val computedPx = remember(selectedLines) { computeLyricFontSizePx(selectedLines) }
    val previewFontSp = remember(computedPx, isStory) {
        val scale = if (isStory) 0.24f else 0.29f
        (computedPx * scale).coerceIn(10.5f, 16.5f).sp
    }
    val previewLineHeightSp = remember(previewFontSp) {
        (previewFontSp.value * 1.25f).sp
    }

    val fallbackTitle = stringResource(R.string.share_fallback_untitled)
    val fallbackArtist = stringResource(R.string.share_fallback_unknown_artist)
    val cleanTitle = song.title.trim().ifEmpty { fallbackTitle }
    val cleanArtist = song.artist.trim().ifEmpty { fallbackArtist }

    Box(
        modifier = Modifier
            .height(previewHeight)
            .aspectRatio(format.aspectRatio)
            .shadow(elevation = 16.dp, shape = outerShape)
            .clip(outerShape)
            .background(backdropBrush)
            .border(1.dp, AmpColors.GlassBorder, outerShape)
            .padding(horizontal = if (isStory) 12.dp else 14.dp, vertical = 14.dp)
            .testTag("lyrics_share_card_preview"),
        contentAlignment = Alignment.Center
    ) {
        // Minimalist centered rounded card: artwork + title/artist + lyrics ONLY
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardColor)
                .border(0.75.dp, Color(0x1FFFFFFF), cardShape)
                .padding(if (isStory) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isStory) 12.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArtworkImage(
                    coverArtId = song.coverArtId,
                    coverArtUrl = coverArtUrl,
                    contentDescription = stringResource(R.string.lshare_preview_cover_cd, song.album),
                    cornerRadius = 6.dp,
                    modifier = Modifier.size(if (isStory) 30.dp else 36.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = cleanTitle,
                        style = AmpTextStyles.Caption1.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isStory) 10.sp else 11.5.sp,
                            lineHeight = if (isStory) 12.sp else 14.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cleanArtist,
                        style = AmpTextStyles.Caption2.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = if (isStory) 8.5.sp else 9.5.sp,
                            lineHeight = if (isStory) 10.sp else 12.sp
                        ),
                        color = Color(0xFFB3B3B3),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isStory) 7.dp else 9.dp)
            ) {
                selectedLines.forEach { line ->
                    Text(
                        text = line,
                        style = AmpTextStyles.Headline.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = previewFontSp,
                            lineHeight = previewLineHeightSp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsThemeSelector(
    selectedTheme: LyricsCardTheme,
    accentColor: Color,
    enabled: Boolean,
    onSelectTheme: (LyricsCardTheme) -> Unit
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
            Triple(LyricsCardTheme.OLED_BLACK, R.string.lshare_theme_black, "lyrics_share_theme_black"),
            Triple(LyricsCardTheme.ALBUM_DYNAMIC, R.string.lshare_theme_album, "lyrics_share_theme_album"),
            Triple(LyricsCardTheme.DARK_SLATE, R.string.lshare_theme_dark, "lyrics_share_theme_dark")
        )
        options.forEach { (theme, labelRes, tag) ->
            SegmentedOptionPill(
                label = stringResource(labelRes),
                isSelected = selectedTheme == theme,
                accentColor = accentColor,
                enabled = enabled,
                testTag = tag,
                onClick = { onSelectTheme(theme) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LyricsFormatSelector(
    selectedFormat: LyricsShareFormat,
    accentColor: Color,
    enabled: Boolean,
    onSelectFormat: (LyricsShareFormat) -> Unit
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
            Triple(LyricsShareFormat.CARD, R.string.lshare_format_card, "lyrics_share_format_card"),
            Triple(LyricsShareFormat.STORY, R.string.lshare_format_story, "lyrics_share_format_story")
        )
        options.forEach { (format, labelRes, tag) ->
            SegmentedOptionPill(
                label = stringResource(labelRes),
                isSelected = selectedFormat == format,
                accentColor = accentColor,
                enabled = enabled,
                testTag = tag,
                onClick = { onSelectFormat(format) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SegmentedOptionPill(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent
    val borderColor = if (isSelected) accentColor.copy(alpha = 0.55f) else Color.Transparent
    val textColor = if (isSelected) AmpColors.TextPrimary else AmpColors.TextSecondary

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = AmpSpacing.TouchTargetMin)
            .clip(AmpRadii.SmallShape)
            .background(bgColor)
            .border(1.dp, borderColor, AmpRadii.SmallShape)
            .semantics(mergeDescendants = true) { selected = isSelected }
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AmpTextStyles.Footnote.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LyricsShareLinkToggle(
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
            .testTag("lyrics_share_include_link_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AmpSpacing.Sm)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.lshare_include_link_title),
                style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.Medium),
                color = AmpColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.lshare_include_link_subtitle),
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
private fun LyricsShareActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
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
            .padding(horizontal = AmpSpacing.Sm, vertical = AmpSpacing.Sm)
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
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(AmpSpacing.Xs))
        Text(
            text = if (isLoading) stringResource(R.string.lshare_generating) else label,
            style = AmpTextStyles.Subhead.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
