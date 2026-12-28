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
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.pvmarcon.amp.ui.theme.DynamicAlbumPalette
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Off-main-thread native Canvas PNG generator for song share cards (9:16 Stories & 1:1 Square).
 */
object ShareCardRenderer {

    private const val SHARES_DIR_NAME = "shares"
    private const val MAX_CACHED_FILES = 10
    private const val ARTWORK_LOAD_SIZE_PX = 800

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
        data: ShareCardData,
        palette: DynamicAlbumPalette,
        format: ShareCardFormat
    ): Result<File> {
        return try {
            val loadedArtwork = loadArtworkBitmap(context, data)
            val cardBitmap = withContext(Dispatchers.Default) {
                renderCardBitmap(
                    data = data,
                    palette = palette,
                    format = format,
                    artwork = loadedArtwork?.bitmap
                )
            }

            try {
                val outFile = withContext(Dispatchers.IO) {
                    writeBitmapToCache(context, cardBitmap, data.songId, format)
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
        data: ShareCardData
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
        data: ShareCardData,
        palette: DynamicAlbumPalette,
        format: ShareCardFormat,
        artwork: Bitmap?
    ): Bitmap {
        val width = format.widthPx.toFloat()
        val height = format.heightPx.toFloat()
        val bitmap = Bitmap.createBitmap(format.widthPx, format.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawAmbientBackground(canvas, width, height, palette)

        val isStories = format == ShareCardFormat.STORIES_9_16
        val cardHorizontalMargin = if (isStories) 76f else 64f
        val cardWidth = width - cardHorizontalMargin * 2f
        val cardPadding = if (isStories) 56f else 48f
        val cardRadius = if (isStories) 56f else 48f
        val artworkSize = if (isStories) cardWidth - cardPadding * 2f else 540f
        val artworkRadius = if (isStories) 34f else 30f

        val cardHeight = if (isStories) {
            artworkSize + 440f
        } else {
            height - 128f
        }
        val cardTop = (height - cardHeight) / 2f
        val cardRect = RectF(
            cardHorizontalMargin,
            cardTop,
            cardHorizontalMargin + cardWidth,
            cardTop + cardHeight
        )

        drawCardContainer(canvas, cardRect, cardRadius)

        val artworkLeft = (width - artworkSize) / 2f
        val artworkTop = cardRect.top + cardPadding
        val artworkRect = RectF(
            artworkLeft,
            artworkTop,
            artworkLeft + artworkSize,
            artworkTop + artworkSize
        )

        drawArtworkShadow(canvas, artworkRect, artworkRadius)
        drawArtwork(canvas, artworkRect, artworkRadius, artwork, data)

        val textLeft = cardRect.left + cardPadding
        val textMaxWidth = cardWidth - cardPadding * 2f
        var cursorY = artworkRect.bottom + if (isStories) 64f else 46f

        cursorY = drawMetadataSection(
            canvas = canvas,
            data = data,
            left = textLeft,
            startY = cursorY,
            maxWidth = textMaxWidth,
            isStories = isStories
        )

        val footerBaselineY = cardRect.bottom - cardPadding + 6f
        val pillCenterY = ((cursorY + footerBaselineY) / 2f).coerceAtLeast(cursorY + 30f)

        if (data.qualityBadge.isNotBlank()) {
            drawQualityPill(
                canvas = canvas,
                badgeText = data.qualityBadge,
                left = textLeft,
                centerY = if (isStories) cursorY + 46f else pillCenterY - 24f,
                accentColor = palette.accent.toArgb(),
                isStories = isStories
            )
        }

        drawBrandingFooter(
            canvas = canvas,
            left = textLeft,
            right = cardRect.right - cardPadding,
            baselineY = footerBaselineY,
            accentColor = palette.accent.toArgb(),
            isStories = isStories
        )

        return bitmap
    }

    private fun drawAmbientBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        palette: DynamicAlbumPalette
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                intArrayOf(
                    palette.ambientTop.toArgb(),
                    palette.ambientBottom.toArgb(),
                    0xFF0A0A0C.toInt()
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val accentArgb = palette.accent.toArgb()
        val glowColor = (accentArgb and 0x00FFFFFF) or (0x2E shl 24)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f,
                height * 0.34f,
                width * 0.78f,
                intArrayOf(glowColor, 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, glowPaint)
    }

    private fun drawCardContainer(canvas: Canvas, rect: RectF, radius: Float) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xCC1C1C1E.toInt()
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x24FFFFFF
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }

    private fun drawArtworkShadow(canvas: Canvas, rect: RectF, radius: Float) {
        val shadowRect = RectF(rect.left + 8f, rect.top + 22f, rect.right - 8f, rect.bottom + 26f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x55000000
        }
        canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint)
    }

    private fun drawArtwork(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        artwork: Bitmap?,
        data: ShareCardData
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
            strokeWidth = (minDim * 0.006f).coerceAtLeast(2f)
        }
        val grooveFractions = floatArrayOf(0.34f, 0.29f, 0.24f, 0.19f)
        for (fraction in grooveFractions) {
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

    private fun drawMetadataSection(
        canvas: Canvas,
        data: ShareCardData,
        left: Float,
        startY: Float,
        maxWidth: Float,
        isStories: Boolean
    ): Float {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = if (isStories) 54f else 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8EBEBF5.toInt()
            textSize = if (isStories) 36f else 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val albumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x8CEBEBF5.toInt()
            textSize = if (isStories) 28f else 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val titleText = ellipsizeSingleLine(data.title.ifBlank { "Sem título" }, titlePaint, maxWidth)
        val titleBaseline = startY - titlePaint.fontMetrics.top
        canvas.drawText(titleText, left, titleBaseline, titlePaint)

        val artistText = ellipsizeSingleLine(data.artist.ifBlank { "Artista desconhecido" }, artistPaint, maxWidth)
        val artistBaseline = titleBaseline + titlePaint.fontMetrics.bottom + (if (isStories) 14f else 10f) - artistPaint.fontMetrics.top
        canvas.drawText(artistText, left, artistBaseline, artistPaint)

        var bottomY = artistBaseline + artistPaint.fontMetrics.bottom

        val cleanAlbum = data.album.trim()
        if (cleanAlbum.isNotEmpty() && !cleanAlbum.equals(data.title.trim(), ignoreCase = true)) {
            val albumText = ellipsizeSingleLine(cleanAlbum, albumPaint, maxWidth)
            val albumBaseline = bottomY + (if (isStories) 10f else 6f) - albumPaint.fontMetrics.top
            canvas.drawText(albumText, left, albumBaseline, albumPaint)
            bottomY = albumBaseline + albumPaint.fontMetrics.bottom
        }

        return bottomY
    }

    private fun drawQualityPill(
        canvas: Canvas,
        badgeText: String,
        left: Float,
        centerY: Float,
        accentColor: Int,
        isStories: Boolean
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xD9EBEBF5.toInt()
            textSize = if (isStories) 24f else 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val cleanBadge = badgeText.trim()
        val textWidth = textPaint.measureText(cleanBadge)
        val horizontalPad = if (isStories) 26f else 22f
        val dotRadius = if (isStories) 5.5f else 5f
        val dotGap = 12f
        val pillHeight = if (isStories) 48f else 42f
        val pillWidth = horizontalPad * 2f + dotRadius * 2f + dotGap + textWidth

        val pillRect = RectF(
            left,
            centerY - pillHeight / 2f,
            left + pillWidth,
            centerY + pillHeight / 2f
        )
        val pillRadius = pillHeight / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2C2C2E.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, pillRadius, pillRadius, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(pillRect, pillRadius, pillRadius, borderPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val dotCx = pillRect.left + horizontalPad + dotRadius
        canvas.drawCircle(dotCx, centerY, dotRadius, dotPaint)

        val fm = textPaint.fontMetrics
        val textBaseline = centerY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(cleanBadge, dotCx + dotRadius + dotGap, textBaseline, textPaint)
    }

    private fun drawBrandingFooter(
        canvas: Canvas,
        left: Float,
        right: Float,
        baselineY: Float,
        accentColor: Int,
        isStories: Boolean
    ) {
        val dividerY = baselineY - if (isStories) 54f else 44f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1AFFFFFF
            strokeWidth = 1.5f
        }
        canvas.drawLine(left, dividerY, right, dividerY, dividerPaint)

        val dotRadius = if (isStories) 7f else 6f
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = if (isStories) 30f else 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.02f
        }
        val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x80EBEBF5.toInt()
            textSize = if (isStories) 24f else 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val fm = brandPaint.fontMetrics
        val dotCy = baselineY + (fm.ascent + fm.descent) / 2f
        canvas.drawCircle(left + dotRadius, dotCy, dotRadius, dotPaint)

        val brandX = left + dotRadius * 2f + 14f
        canvas.drawText("amp", brandX, baselineY, brandPaint)

        val rightLabel = "Tocando agora"
        val rightLabelWidth = tagPaint.measureText(rightLabel)
        canvas.drawText(rightLabel, right - rightLabelWidth, baselineY, tagPaint)
    }

    private fun ellipsizeSingleLine(text: String, paint: TextPaint, maxWidth: Float): String {
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun withAlpha(argb: Int, alphaFraction: Float): Int {
        val alpha = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt()
        return (argb and 0x00FFFFFF) or (alpha shl 24)
    }

    private fun writeBitmapToCache(
        context: Context,
        bitmap: Bitmap,
        songId: String,
        format: ShareCardFormat
    ): File {
        val sharesDir = File(context.cacheDir, SHARES_DIR_NAME)
        if (!sharesDir.exists()) {
            sharesDir.mkdirs()
        }

        val fileName = "${sanitizeFileName(songId, format)}.png"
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
