package com.pvmarcon.amp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkCacheKeyResolverTest {

    @Test
    fun `tierForUrl maps sizes 1 to 300 to THUMB`() {
        assertEquals(
            ArtworkCacheTier.THUMB,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=200")
        )
        assertEquals(
            ArtworkCacheTier.THUMB,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?size=300&id=al-1")
        )
    }

    @Test
    fun `tierForUrl maps sizes 301 to 650 to CARD`() {
        assertEquals(
            ArtworkCacheTier.CARD,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=400")
        )
        assertEquals(
            ArtworkCacheTier.CARD,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=600")
        )
    }

    @Test
    fun `tierForUrl maps sizes above 650 to FULL`() {
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=800")
        )
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=1000")
        )
    }

    @Test
    fun `tierForUrl defaults to FULL when size is missing, unparseable, or url is blank`() {
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1")
        )
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("https://music.example.com/rest/getCoverArt?id=al-1&size=auto")
        )
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("")
        )
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl("   ")
        )
        assertEquals(
            ArtworkCacheTier.FULL,
            ArtworkCacheKeyResolver.tierForUrl(null)
        )
    }

    @Test
    fun `cacheKey uses cover_v2 prefix and tier suffix`() {
        assertEquals(
            "cover_v2_al-42_thumb",
            ArtworkCacheKeyResolver.cacheKey("al-42", ArtworkCacheTier.THUMB)
        )
        assertEquals(
            "cover_v2_al-42_card",
            ArtworkCacheKeyResolver.cacheKey("al-42", ArtworkCacheTier.CARD)
        )
        assertEquals(
            "cover_v2_al-42_full",
            ArtworkCacheKeyResolver.cacheKey("al-42", ArtworkCacheTier.FULL)
        )
    }

    @Test
    fun `cacheKey returns null for null or blank coverArtId`() {
        assertNull(ArtworkCacheKeyResolver.cacheKey(null, ArtworkCacheTier.FULL))
        assertNull(ArtworkCacheKeyResolver.cacheKey("", ArtworkCacheTier.CARD))
        assertNull(ArtworkCacheKeyResolver.cacheKey("   ", ArtworkCacheTier.THUMB))
    }

    @Test
    fun `placeholderKeyCandidates returns expected fallback order per tier`() {
        assertEquals(
            listOf("cover_v2_al-9_full", "cover_v2_al-9_card", "cover_v2_al-9_thumb"),
            ArtworkCacheKeyResolver.placeholderKeyCandidates("al-9", ArtworkCacheTier.FULL)
        )
        assertEquals(
            listOf("cover_v2_al-9_full", "cover_v2_al-9_card", "cover_v2_al-9_thumb"),
            ArtworkCacheKeyResolver.placeholderKeyCandidates("al-9", ArtworkCacheTier.CARD)
        )
        assertEquals(
            listOf("cover_v2_al-9_thumb", "cover_v2_al-9_card", "cover_v2_al-9_full"),
            ArtworkCacheKeyResolver.placeholderKeyCandidates("al-9", ArtworkCacheTier.THUMB)
        )
        assertTrue(ArtworkCacheKeyResolver.placeholderKeyCandidates(null, ArtworkCacheTier.FULL).isEmpty())
        assertTrue(ArtworkCacheKeyResolver.placeholderKeyCandidates(" ", ArtworkCacheTier.THUMB).isEmpty())
    }
}
