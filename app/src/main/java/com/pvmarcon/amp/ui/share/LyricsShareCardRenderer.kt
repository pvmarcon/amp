package com.pvmarcon.amp.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.pvmarcon.amp.R
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Off-main-thread native Canvas PNG renderer for minimalist Spotify-style lyrics share cards.
 * Supports centered rounded cards in [LyricsShareFormat.CARD] and [LyricsShareFormat.STORY]
 * with zero watermarks, footers, or dividers.
 */
object LyricsShareCardRenderer {

    private const val SHARES_DIR_NAME = "shares"
    private const val MAX_CACHED_FILES = 12
    private const val ARTWORK_LOAD_SIZE_PX = 600

    private const val CARD_HORIZONTAL_MARGIN_PX = 64f
    private const val CARD_CORNER_RADIUS_PX = 48f
    private const val CARD_PADDING_PX = 64f
    private const val ARTWORK_SIZE_PX = 148f
    private const val ARTWORK_CORNER_RADIUS_PX = 18f
    private const val ARTWORK_TO_META_GAP_PX = 32f
    private const val HEADER_TO_LYRICS_GAP_PX = 64f
    private const val LYRIC_LINE_GAP_PX = 36f
    private const val MIN_FIT_FONT_SIZE_PX = 28f

    private data class FallbackVinylPalette(
        val baseStart: Int,
        val baseEnd: Int,
        val glow: Int,
        val ringTint: Int,
        val motifType: Int
    )

    private val fallbackPalettes = listOf(
        FallbackVinylPalette(0xFF4A0D1F.toInt(), 0xFF14070D.toInt(), 0xFFE94057.toInt(), 0xFFFF8A9B.toInt(), 0),
        FallbackVinylPalette(0xFF0E234A.toInt(), 0xFF060C1A.toInt(), 0xFF3B82F6.toInt(), 0xFF93C5FD.toInt(), 1),
        FallbackVinylPalette(0xFF4A2B07.toInt(), 0xFF160D04.toInt(), 0xFFF59E0B.toInt(), 0xFFFCD34D.toInt(), 2),
        FallbackVinylPalette(0xFF083B2B.toInt(), 0xFF051410.toInt(), 0xFF10B981.toInt(), 0xFF6EE7B7.toInt(), 0),
        FallbackVinylPalette(0xFF2E104E.toInt(), 0xFF0D0618.toInt(), 0xFFA855F7.toInt(), 0xFFD8B4FE.toInt(), 1),
        FallbackVinylPalette(0xFF4A0E31.toInt(), 0xFF150610.toInt(), 0xFFEC4899.toInt(), 0xFFF9A8D4.toInt(), 2),
        FallbackVinylPalette(0xFF0A3342.toInt(), 0xFF051116.toInt(), 0xFF06B6D4.toInt(), 0xFF67E8F9.toInt(), 0),
        FallbackVinylPalette(0xFF4D1E08.toInt(), 0xFF170A04.toInt(), 0xFFF97316.toInt(), 0xFFFDBA74.toInt(), 1)
    )

    suspend fun renderToCacheFile(
        context: Context,
        data: LyricsShareCardData,
        palette: DynamicAlbumPalette,
        theme: LyricsCardTheme,
        format: LyricsShareFormat
    ): Result<File> {
        return try {
            val localized = AppLocaleHelper.localizedContext(context)
            val fallbackTitle = localized.getString(R.string.share_fallback_untitled)
            val fallbackArtist = localized.getString(R.string.share_fallback_unknown_artist)
            val loadedArtwork = loadArtworkBitmap(context, data)

            val cardBitmap = withContext(Dispatchers.Default) {
                renderCardBitmap(
                    data = data,
                    palette = palette,
                    theme = theme,
                    format = format,
                    artwork = loadedArtwork?.bitmap,
                    fallbackTitle = fallbackTitle,
                    fallbackArtist = fallbackArtist
                )
            }

            try {
                val outFile = withContext(Dispatchers.IO) {
                    writeBitmapToCache(context, cardBitmap, data.songId, format, theme)
                }
                Result.success(outFile)
            } finally {
                cardBitmap.recycle()
                if (loadedArtwork?.ownsBitmap == true) {
                    loadedArtwork.bitmap.recycle()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private data class LoadedArtwork(
        val bitmap: Bitmap,
        val ownsBitmap: Boolean
    )

    private suspend fun loadArtworkBitmap(
        context: Context,
        data: LyricsShareCardData
    ): LoadedArtwork? {
        val isDemoCover = data.coverArtId?.startsWith("demo-cover-") == true
        val url = data.coverArtUrl?.takeIf { it.isNotBlank() }
        if (isDemoCover || url == null) return null

        return withContext(Dispatchers.IO) {
            try {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(ARTWORK_LOAD_SIZE_PX)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                val rawBitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return@withContext null
                if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                    val softwareCopy = rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                    softwareCopy?.let { LoadedArtwork(it, ownsBitmap = true) }
                } else {
                    LoadedArtwork(rawBitmap, ownsBitmap = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun renderCardBitmap(
        data: LyricsShareCardData,
        palette: DynamicAlbumPalette,
        theme: LyricsCardTheme,
        format: LyricsShareFormat,
        artwork: Bitmap?,
        fallbackTitle: String,
        fallbackArtist: String
    ): Bitmap {
        val canvasWidth = format.widthPx.toFloat()
        val canvasHeight = format.heightPx.toFloat()
        val bitmap = Bitmap.createBitmap(format.widthPx, format.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawBackdrop(canvas, canvasWidth, canvasHeight, palette, theme, format)

        val cardWidth = canvasWidth - CARD_HORIZONTAL_MARGIN_PX * 2f
        val innerWidth = (cardWidth - CARD_PADDING_PX * 2f).toInt().coerceAtLeast(1)
        val verticalOuterMargin = if (format == LyricsShareFormat.STORY) 140f else 64f
        val maxCardHeight = canvasHeight - verticalOuterMargin * 2f
        val minCardHeight = (cardWidth * 0.72f).coerceAtMost(maxCardHeight)

        val cleanLines = data.selectedLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_LYRICS_SHARE_LINES)

        val availableLyricsHeight = (
            maxCardHeight -
                CARD_PADDING_PX * 2f -
                ARTWORK_SIZE_PX -
                HEADER_TO_LYRICS_GAP_PX
            ).coerceAtLeast(120f)

        val fittedLyrics = buildFittedLyricLayouts(
            lines = cleanLines,
            maxWidthPx = innerWidth,
            maxTotalHeightPx = availableLyricsHeight
        )

        val naturalCardHeight = CARD_PADDING_PX +
            ARTWORK_SIZE_PX +
            HEADER_TO_LYRICS_GAP_PX +
            fittedLyrics.totalHeight +
            CARD_PADDING_PX

        val cardHeight = naturalCardHeight.coerceIn(minCardHeight, maxCardHeight)
        val cardTop = (canvasHeight - cardHeight) / 2f
        val cardRect = RectF(
            CARD_HORIZONTAL_MARGIN_PX,
            cardTop,
            CARD_HORIZONTAL_MARGIN_PX + cardWidth,
            cardTop + cardHeight
        )

        drawCardSurface(canvas, cardRect, palette, theme)

        // Top-left square artwork (148x148, 18px rounded corners)
        val artworkLeft = cardRect.left + CARD_PADDING_PX
        val artworkTop = cardRect.top + CARD_PADDING_PX
        val artworkRect = RectF(
            artworkLeft,
            artworkTop,
            artworkLeft + ARTWORK_SIZE_PX,
            artworkTop + ARTWORK_SIZE_PX
        )
        drawArtwork(canvas, artworkRect, ARTWORK_CORNER_RADIUS_PX, artwork, data)

        // Song title & artist vertically centered to the right of the artwork
        val metaLeft = artworkRect.right + ARTWORK_TO_META_GAP_PX
        val metaMaxWidth = (cardRect.right - CARD_PADDING_PX - metaLeft).coerceAtLeast(1f)
        drawHeaderMetadata(
            canvas = canvas,
            title = data.title.trim().ifEmpty { fallbackTitle },
            artist = data.artist.trim().ifEmpty { fallbackArtist },
            left = metaLeft,
            centerY = artworkRect.centerY(),
            maxWidth = metaMaxWidth
        )

        // Left-aligned bold white lyric lines occupying the main body of the card
        val lyricsStartX = cardRect.left + CARD_PADDING_PX
        var currentY = artworkRect.bottom + HEADER_TO_LYRICS_GAP_PX
        fittedLyrics.layouts.forEachIndexed { index, layout ->
            canvas.save()
            canvas.translate(lyricsStartX, currentY)
            layout.draw(canvas)
            canvas.restore()
            currentY += layout.height
            if (index < fittedLyrics.layouts.lastIndex) {
                currentY += fittedLyrics.lineGapPx
            }
        }

        return bitmap
    }

    private fun drawBackdrop(
        canvas: Canvas,
        width: Float,
        height: Float,
        palette: DynamicAlbumPalette,
        theme: LyricsCardTheme,
        format: LyricsShareFormat
    ) {
        val colors = when (theme) {
            LyricsCardTheme.OLED_BLACK -> if (format == LyricsShareFormat.STORY) {
                intArrayOf(0xFF141418.toInt(), 0xFF0A0A0C.toInt(), 0xFF050507.toInt())
            } else {
                intArrayOf(0xFF101013.toInt(), 0xFF0B0B0D.toInt(), 0xFF08080A.toInt())
            }

            LyricsCardTheme.ALBUM_DYNAMIC -> intArrayOf(
                palette.ambientTop.toArgb(),
                palette.ambientBottom.toArgb(),
                0xFF070709.toInt()
            )

            LyricsCardTheme.DARK_SLATE -> intArrayOf(
                0xFF121214.toInt(),
                0xFF0A0A0C.toInt(),
                0xFF050507.toInt()
            )
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                colors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        if (format == LyricsShareFormat.STORY || theme == LyricsCardTheme.ALBUM_DYNAMIC) {
            val accentArgb = palette.accent.toArgb()
            val glowAlpha = if (theme == LyricsCardTheme.ALBUM_DYNAMIC) 0x26 else 0x14
            val glowColor = (accentArgb and 0x00FFFFFF) or (glowAlpha shl 24)
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.5f,
                    height * 0.36f,
                    width * 0.85f,
                    intArrayOf(glowColor, 0x00000000),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width, height, glowPaint)
        }
    }

    private fun drawCardSurface(
        canvas: Canvas,
        rect: RectF,
        palette: DynamicAlbumPalette,
        theme: LyricsCardTheme
    ) {
        // Soft drop shadow behind the centered rounded card
        val shadowRect = RectF(rect.left + 6f, rect.top + 18f, rect.right - 6f, rect.bottom + 24f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x55000000
        }
        canvas.drawRoundRect(shadowRect, CARD_CORNER_RADIUS_PX, CARD_CORNER_RADIUS_PX, shadowPaint)

        val fillColor = when (theme) {
            LyricsCardTheme.OLED_BLACK -> 0xFF000000.toInt()
            LyricsCardTheme.ALBUM_DYNAMIC -> deriveLyricsDynamicCardColor(palette).toArgb()
            LyricsCardTheme.DARK_SLATE -> 0xFF1C1C1E.toInt()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        canvas.drawRoundRect(rect, CARD_CORNER_RADIUS_PX, CARD_CORNER_RADIUS_PX, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x1FFFFFFF
        }
        canvas.drawRoundRect(rect, CARD_CORNER_RADIUS_PX, CARD_CORNER_RADIUS_PX, borderPaint)
    }

    private fun drawHeaderMetadata(
        canvas: Canvas,
        title: String,
        artist: String,
        left: Float,
        centerY: Float,
        maxWidth: Float
    ) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB3B3B3.toInt()
            textSize = 32f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        val titleMetrics = titlePaint.fontMetrics
        val artistMetrics = artistPaint.fontMetrics
        val titleHeight = titleMetrics.bottom - titleMetrics.top
        val artistHeight = artistMetrics.bottom - artistMetrics.top
        val gap = 10f
        val blockHeight = titleHeight + gap + artistHeight

        val blockTop = centerY - blockHeight / 2f
        val titleBaseline = blockTop - titleMetrics.top
        val artistBaseline = titleBaseline + titleMetrics.bottom + gap - artistMetrics.top

        val ellipsizedTitle = TextUtils.ellipsize(title, titlePaint, maxWidth, TextUtils.TruncateAt.END).toString()
        val ellipsizedArtist = TextUtils.ellipsize(artist, artistPaint, maxWidth, TextUtils.TruncateAt.END).toString()

        canvas.drawText(ellipsizedTitle, left, titleBaseline, titlePaint)
        canvas.drawText(ellipsizedArtist, left, artistBaseline, artistPaint)
    }

    private data class FittedLyricLayouts(
        val layouts: List<StaticLayout>,
        val lineGapPx: Float,
        val totalHeight: Float
    )

    private fun buildFittedLyricLayouts(
        lines: List<String>,
        maxWidthPx: Int,
        maxTotalHeightPx: Float
    ): FittedLyricLayouts {
        if (lines.isEmpty()) {
            return FittedLyricLayouts(emptyList(), LYRIC_LINE_GAP_PX, 0f)
        }

        var fontSizePx = computeLyricFontSizePx(lines)
        var bestResult: FittedLyricLayouts

        while (true) {
            val scale = (fontSizePx / 56f).coerceIn(0.65f, 1f)
            val gapPx = LYRIC_LINE_GAP_PX * scale
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = fontSizePx
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            val layouts = lines.map { line ->
                StaticLayout.Builder.obtain(line, 0, line.length, paint, maxWidthPx)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.18f)
                    .setIncludePad(false)
                    .build()
            }
            val totalHeight = layouts.sumOf { it.height }.toFloat() +
                gapPx * (layouts.size - 1).coerceAtLeast(0)

            bestResult = FittedLyricLayouts(layouts, gapPx, totalHeight)
            if (totalHeight <= maxTotalHeightPx || fontSizePx <= MIN_FIT_FONT_SIZE_PX) {
                break
            }
            fontSizePx = (fontSizePx - 2f).coerceAtLeast(MIN_FIT_FONT_SIZE_PX)
        }

        return bestResult
    }

    private fun drawArtwork(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        artwork: Bitmap?,
        data: LyricsShareCardData
    ) {
        val saveCount = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        if (artwork != null && artwork.width > 0 && artwork.height > 0) {
            val side = min(artwork.width, artwork.height)
            val srcLeft = (artwork.width - side) / 2
            val srcTop = (artwork.height - side) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(artwork, srcRect, rect, bitmapPaint)
        } else {
            drawFallbackVinylCover(canvas, rect, data.coverArtId ?: data.songId)
        }

        canvas.restoreToCount(saveCount)

        val subtleBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x1FFFFFFF
        }
        canvas.drawRoundRect(rect, radius, radius, subtleBorder)
    }

    private fun drawFallbackVinylCover(canvas: Canvas, rect: RectF, seedId: String) {
        val index = DynamicAlbumThemeExtractor.demoCoverIndex(seedId.ifBlank { "amp" })
        val style = fallbackPalettes[index % fallbackPalettes.size]
        val minDim = min(rect.width(), rect.height())
        val cx = rect.centerX()
        val cy = rect.centerY()

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                style.baseStart,
                style.baseEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        val glowX = when (style.motifType) {
            0 -> rect.left + rect.width() * 0.28f
            1 -> rect.left + rect.width() * 0.72f
            else -> rect.left + rect.width() * 0.50f
        }
        val glowY = when (style.motifType) {
            0 -> rect.top + rect.height() * 0.25f
            1 -> rect.top + rect.height() * 0.30f
            else -> rect.top + rect.height() * 0.22f
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowX,
                glowY,
                minDim * 0.78f,
                intArrayOf(
                    withAlpha(style.glow, 0.58f),
                    withAlpha(style.glow, 0.16f),
                    0x00000000
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(glowX, glowY, minDim * 0.78f, glowPaint)

        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x61000000
            this.style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, minDim * 0.36f, discPaint)

        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(style.ringTint, 0.16f)
            this.style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.006f).coerceAtLeast(1.5f)
        }
        for (fraction in floatArrayOf(0.34f, 0.29f, 0.24f, 0.19f)) {
            canvas.drawCircle(cx, cy, minDim * fraction, groovePaint)
        }

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                minDim * 0.13f,
                withAlpha(style.ringTint, 0.90f),
                withAlpha(style.glow, 0.85f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, minDim * 0.125f, labelPaint)

        val spindlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.baseEnd
        }
        canvas.drawCircle(cx, cy, minDim * 0.032f, spindlePaint)
    }

    private fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val alpha = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt()
        return (argb and 0x00FFFFFF) or (alpha shl 24)
    }

    private fun writeBitmapToCache(
        context: Context,
        bitmap: Bitmap,
        songId: String,
        format: LyricsShareFormat,
        theme: LyricsCardTheme
    ): File {
        val sharesDir = File(context.cacheDir, SHARES_DIR_NAME)
        if (!sharesDir.exists()) {
            sharesDir.mkdirs()
        }

        val fileName = "${sanitizeLyricsFileName(songId, format, theme)}.png"
        val outFile = File(sharesDir, fileName)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.flush()
        }

        pruneOldShareFiles(sharesDir, keepFile = outFile)
        return outFile
    }

    private fun pruneOldShareFiles(sharesDir: File, keepFile: File) {
        val files = sharesDir.listFiles { file -> file.isFile && file.name.endsWith(".png") }
            ?: return
        if (files.size <= MAX_CACHED_FILES) return

        files.sortedByDescending { it.lastModified() }
            .drop(MAX_CACHED_FILES)
            .forEach { oldFile ->
                if (oldFile.absolutePath != keepFile.absolutePath) {
                    oldFile.delete()
                }
            }
    }
}
