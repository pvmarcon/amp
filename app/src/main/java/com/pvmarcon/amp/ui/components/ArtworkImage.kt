package com.pvmarcon.amp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.pvmarcon.amp.ui.theme.AmpColors
import com.pvmarcon.amp.ui.theme.AmpRadii
import com.pvmarcon.amp.ui.theme.DynamicAlbumThemeExtractor

private data class DemoCoverStyle(
    val baseStart: Color,
    val baseEnd: Color,
    val glow: Color,
    val ringTint: Color,
    val motifType: Int
)

private val DemoCoverStyles: List<DemoCoverStyle> = listOf(
    DemoCoverStyle(
        baseStart = Color(0xFF4A0D1F),
        baseEnd = Color(0xFF14070D),
        glow = Color(0xFFE94057),
        ringTint = Color(0xFFFF8A9B),
        motifType = 0
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF0E234A),
        baseEnd = Color(0xFF060C1A),
        glow = Color(0xFF3B82F6),
        ringTint = Color(0xFF93C5FD),
        motifType = 1
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF4A2B07),
        baseEnd = Color(0xFF160D04),
        glow = Color(0xFFF59E0B),
        ringTint = Color(0xFFFCD34D),
        motifType = 2
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF083B2B),
        baseEnd = Color(0xFF051410),
        glow = Color(0xFF10B981),
        ringTint = Color(0xFF6EE7B7),
        motifType = 0
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF2E104E),
        baseEnd = Color(0xFF0D0618),
        glow = Color(0xFFA855F7),
        ringTint = Color(0xFFD8B4FE),
        motifType = 1
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF4A0E31),
        baseEnd = Color(0xFF150610),
        glow = Color(0xFFEC4899),
        ringTint = Color(0xFFF9A8D4),
        motifType = 2
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF0A3342),
        baseEnd = Color(0xFF051116),
        glow = Color(0xFF06B6D4),
        ringTint = Color(0xFF67E8F9),
        motifType = 0
    ),
    DemoCoverStyle(
        baseStart = Color(0xFF4D1E08),
        baseEnd = Color(0xFF170A04),
        glow = Color(0xFFF97316),
        ringTint = Color(0xFFFDBA74),
        motifType = 1
    )
)

/**
 * Renders album, artist, or playlist artwork via Coil 3 when a remote URL is provided,
 * or a deterministic editorial vinyl/gradient canvas for Demo Mode (`demo-cover-*`) IDs.
 */
@Composable
fun ArtworkImage(
    coverArtId: String?,
    coverArtUrl: String? = null,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AmpRadii.Medium,
    isCircular: Boolean = false
) {
    val shape: Shape = remember(cornerRadius, isCircular) {
        if (isCircular) CircleShape else RoundedCornerShape(cornerRadius)
    }

    val demoCoverId = coverArtId?.takeIf { it.startsWith("demo-cover-") }
    val hasRemoteUrl = !coverArtUrl.isNullOrBlank() && demoCoverId == null

    Box(
        modifier = modifier
            .clip(shape)
            .background(AmpColors.Surface1),
        contentAlignment = Alignment.Center
    ) {
        when {
            hasRemoteUrl -> {
                val context = LocalContext.current
                val targetTier = remember(coverArtUrl) {
                    ArtworkCacheKeyResolver.tierForUrl(coverArtUrl)
                }
                val targetKey = remember(coverArtId, targetTier) {
                    ArtworkCacheKeyResolver.cacheKey(coverArtId, targetTier)
                }
                val placeholderKey = remember(coverArtId, targetTier, context) {
                    val memoryCache = SingletonImageLoader.get(context).memoryCache
                    if (memoryCache == null) {
                        null
                    } else {
                        ArtworkCacheKeyResolver
                            .placeholderKeyCandidates(coverArtId, targetTier)
                            .firstOrNull { candidate ->
                                memoryCache[MemoryCache.Key(candidate)] != null
                            }
                            ?.let { MemoryCache.Key(it) }
                    }
                }
                var loadFailed by remember(coverArtUrl) { mutableStateOf(false) }

                val request = remember(coverArtUrl, targetKey, placeholderKey, context) {
                    ImageRequest.Builder(context)
                        .data(coverArtUrl)
                        .apply {
                            if (targetKey != null) {
                                memoryCacheKey(targetKey)
                                diskCacheKey(targetKey)
                            }
                            if (placeholderKey != null) {
                                placeholderMemoryCacheKey(placeholderKey)
                                crossfade(false)
                            } else {
                                crossfade(180)
                            }
                        }
                        .build()
                }
                if (loadFailed) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = contentDescription,
                        tint = AmpColors.TextTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                AsyncImage(
                    model = request,
                    contentDescription = if (loadFailed) null else contentDescription,
                    contentScale = ContentScale.Crop,
                    onSuccess = { loadFailed = false },
                    onError = { loadFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }

            demoCoverId != null -> {
                DemoVinylArtworkCanvas(
                    coverArtId = demoCoverId,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = contentDescription,
                    tint = AmpColors.TextTertiary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun DemoVinylArtworkCanvas(
    coverArtId: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val style = remember(coverArtId) {
        val index = DynamicAlbumThemeExtractor.demoCoverIndex(coverArtId)
        DemoCoverStyles[index % DemoCoverStyles.size]
    }

    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Canvas(modifier = semanticsModifier) {
        val minDim = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)

        // Rich editorial gradient base
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(style.baseStart, style.baseEnd),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )

        // Ambient glow bloom positioned deterministically by motif
        val glowCenter = when (style.motifType) {
            0 -> Offset(size.width * 0.28f, size.height * 0.25f)
            1 -> Offset(size.width * 0.72f, size.height * 0.30f)
            else -> Offset(size.width * 0.50f, size.height * 0.22f)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    style.glow.copy(alpha = 0.58f),
                    style.glow.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = glowCenter,
                radius = minDim * 0.78f
            ),
            radius = minDim * 0.78f,
            center = glowCenter
        )

        // Subtle vinyl disc silhouette & concentric grooves
        val vinylRadius = minDim * 0.36f
        drawCircle(
            color = Color.Black.copy(alpha = 0.38f),
            radius = vinylRadius,
            center = center
        )

        val grooveFractions = floatArrayOf(0.34f, 0.29f, 0.24f, 0.19f)
        for (fraction in grooveFractions) {
            drawCircle(
                color = style.ringTint.copy(alpha = 0.14f),
                radius = minDim * fraction,
                center = center,
                style = Stroke(width = (minDim * 0.008f).coerceAtLeast(1f))
            )
        }

        // Center record label & spindle
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(style.ringTint.copy(alpha = 0.90f), style.glow.copy(alpha = 0.85f)),
                center = center,
                radius = minDim * 0.13f
            ),
            radius = minDim * 0.125f,
            center = center
        )
        drawCircle(
            color = style.baseEnd,
            radius = minDim * 0.032f,
            center = center
        )
    }
}
