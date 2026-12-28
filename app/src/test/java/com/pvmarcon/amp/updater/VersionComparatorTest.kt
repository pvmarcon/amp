package com.pvmarcon.amp.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun `handles leading v prefix`() {
        assertTrue(VersionComparator.isNewer("v1.2.0", "1.1.0"))
        assertTrue(VersionComparator.isNewer("V1.2.0", "v1.1.9"))
        assertFalse(VersionComparator.isNewer("v1.2.0", "1.2.0"))
        assertFalse(VersionComparator.isNewer("1.2.0", "v1.2.0"))
    }

    @Test
    fun `detects major minor and patch bumps`() {
        assertTrue(VersionComparator.isNewer("2.0.0", "1.9.9"))
        assertTrue(VersionComparator.isNewer("1.3.0", "1.2.9"))
        assertTrue(VersionComparator.isNewer("1.2.1", "1.2.0"))
        assertTrue(VersionComparator.isNewer("1.10.0", "1.2.0"))
    }

    @Test
    fun `handles missing patch or minor segments`() {
        assertFalse(VersionComparator.isNewer("1.2", "1.2.0"))
        assertFalse(VersionComparator.isNewer("1.2.0", "1.2"))
        assertEquals(0, VersionComparator.compare("1.2", "1.2.0"))
        assertEquals(0, VersionComparator.compare("1", "1.0.0"))
        assertTrue(VersionComparator.isNewer("1.2.1", "1.2"))
        assertTrue(VersionComparator.isNewer("1.3", "1.2.9"))
    }

    @Test
    fun `handles pre-release suffixes`() {
        assertTrue(VersionComparator.isNewer("0.1.0", "0.1.0-dev"))
        assertTrue(VersionComparator.isNewer("v0.1.0", "0.1.0-dev"))
        assertTrue(VersionComparator.isNewer("0.2.0", "0.2.0-beta.1"))
        assertFalse(VersionComparator.isNewer("0.2.0-beta.1", "0.2.0"))
        assertTrue(VersionComparator.isNewer("0.2.0-beta.10", "0.2.0-beta.2"))
        assertTrue(VersionComparator.isNewer("0.2.0-beta", "0.2.0-alpha"))
        assertTrue(VersionComparator.isNewer("1.0.0-alpha.1", "1.0.0-alpha"))
        assertTrue(VersionComparator.isNewer("1.0.0-alpha", "1.0.0-1"))
    }

    @Test
    fun `ignores build metadata`() {
        assertEquals(0, VersionComparator.compare("1.0.0+20261228", "1.0.0"))
        assertFalse(VersionComparator.isNewer("1.0.0+build.2", "1.0.0+build.1"))
    }

    @Test
    fun `returns false for equal versions and downgrades`() {
        assertFalse(VersionComparator.isNewer("1.0.0", "1.0.0"))
        assertFalse(VersionComparator.isNewer("0.1.0-dev", "0.1.0-dev"))
        assertFalse(VersionComparator.isNewer("1.0.0", "2.0.0"))
        assertFalse(VersionComparator.isNewer("1.2.0", "1.2.1"))
        assertFalse(VersionComparator.isNewer("0.1.0-dev", "0.1.0"))
    }

    @Test
    fun `handles invalid inputs safely`() {
        assertFalse(VersionComparator.isNewer("", "1.0.0"))
        assertFalse(VersionComparator.isNewer("1.0.0", ""))
        assertFalse(VersionComparator.isNewer("   ", "1.0.0"))
        assertFalse(VersionComparator.isNewer("v", "1.0.0"))
        assertFalse(VersionComparator.isNewer("abc", "1.0.0"))
        assertFalse(VersionComparator.isNewer("1.x.0", "1.0.0"))
        assertFalse(VersionComparator.isNewer("1.0.0-", "1.0.0"))
        assertFalse(VersionComparator.isNewer("-dev", "1.0.0"))
        assertNull(VersionComparator.compare("invalid", "1.0.0"))
    }
}
