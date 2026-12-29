package com.pvmarcon.amp.ui.components

/**
 * Resolution tiers for Coil artwork caching so small thumbnails never poison
 * high-resolution hero / Now Playing cache entries for the same `coverArtId`.
 */
enum class ArtworkCacheTier(val suffix: String) {
    THUMB("thumb"),
    CARD("card"),
    FULL("full")
}

/**
 * Pure JVM helper for resolving tier-scoped Coil memory/disk cache keys and
 * ordered placeholder lookup candidates from a Subsonic/Navidrome cover art URL.
 */
object ArtworkCacheKeyResolver {

    private const val CACHE_KEY_PREFIX = "cover_v2_"
    private const val THUMB_MAX_PX = 300
    private const val CARD_MAX_PX = 650

    private val sizeQueryParamRegex = Regex("""(?:[?&])size=([^&#]+)""")

    fun tierForUrl(coverArtUrl: String?): ArtworkCacheTier {
        if (coverArtUrl.isNullOrBlank()) return ArtworkCacheTier.FULL
        val sizePx = sizeQueryParamRegex.find(coverArtUrl)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: return ArtworkCacheTier.FULL

        return when {
            sizePx in 1..THUMB_MAX_PX -> ArtworkCacheTier.THUMB
            sizePx in (THUMB_MAX_PX + 1)..CARD_MAX_PX -> ArtworkCacheTier.CARD
            else -> ArtworkCacheTier.FULL
        }
    }

    fun cacheKey(coverArtId: String?, tier: ArtworkCacheTier): String? {
        if (coverArtId.isNullOrBlank()) return null
        return "$CACHE_KEY_PREFIX${coverArtId}_${tier.suffix}"
    }

    fun placeholderKeyCandidates(
        coverArtId: String?,
        targetTier: ArtworkCacheTier
    ): List<String> {
        if (coverArtId.isNullOrBlank()) return emptyList()
        val orderedTiers = when (targetTier) {
            ArtworkCacheTier.FULL -> listOf(
                ArtworkCacheTier.FULL,
                ArtworkCacheTier.CARD,
                ArtworkCacheTier.THUMB
            )

            ArtworkCacheTier.CARD -> listOf(
                ArtworkCacheTier.FULL,
                ArtworkCacheTier.CARD,
                ArtworkCacheTier.THUMB
            )

            ArtworkCacheTier.THUMB -> listOf(
                ArtworkCacheTier.THUMB,
                ArtworkCacheTier.CARD,
                ArtworkCacheTier.FULL
            )
        }
        return orderedTiers.map { tier -> "$CACHE_KEY_PREFIX${coverArtId}_${tier.suffix}" }
    }
}
