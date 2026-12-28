package com.pvmarcon.amp.updater

/**
 * Pure Kotlin SemVer comparator for GitHub Release tags and app version names.
 *
 * Handles leading `v`/`V` prefixes, missing minor/patch segments (`1.2` == `1.2.0`),
 * pre-release suffixes (`0.1.0-dev` < `0.1.0`, `0.2.0-beta.1` < `0.2.0`),
 * build metadata (`+...` ignored for precedence), and invalid inputs safely.
 */
object VersionComparator {

    private data class SemVer(
        val core: List<Int>,
        val preRelease: List<String>
    ) : Comparable<SemVer> {

        override fun compareTo(other: SemVer): Int {
            val maxCoreLength = maxOf(core.size, other.core.size)
            for (i in 0 until maxCoreLength) {
                val a = core.getOrElse(i) { 0 }
                val b = other.core.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }

            // Equal core versions: release > pre-release
            val thisIsRelease = preRelease.isEmpty()
            val otherIsRelease = other.preRelease.isEmpty()
            if (thisIsRelease && otherIsRelease) return 0
            if (thisIsRelease) return 1
            if (otherIsRelease) return -1

            // Both have pre-release identifiers: compare left-to-right per SemVer 2.0.0
            val minPreLen = minOf(preRelease.size, other.preRelease.size)
            for (i in 0 until minPreLen) {
                val cmp = comparePreReleaseIdentifier(preRelease[i], other.preRelease[i])
                if (cmp != 0) return cmp
            }
            return preRelease.size.compareTo(other.preRelease.size)
        }

        private fun comparePreReleaseIdentifier(a: String, b: String): Int {
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // Numeric identifiers have lower precedence than non-numeric
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
    }

    /**
     * Returns `true` if [remoteVersion] is strictly newer than [currentVersion].
     * Returns `false` if either version cannot be parsed or if [remoteVersion] <= [currentVersion].
     */
    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remote = parse(remoteVersion) ?: return false
        val current = parse(currentVersion) ?: return false
        return remote > current
    }

    /**
     * Compares two version strings. Returns positive if [first] > [second],
     * negative if [first] < [second], `0` if equal, or `null` if either is invalid.
     */
    fun compare(first: String, second: String): Int? {
        val a = parse(first) ?: return null
        val b = parse(second) ?: return null
        return a.compareTo(b)
    }

    private fun parse(raw: String): SemVer? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val withoutPrefix = if (trimmed.startsWith("v", ignoreCase = true)) {
            trimmed.substring(1)
        } else {
            trimmed
        }
        if (withoutPrefix.isEmpty()) return null

        // Strip build metadata (+...) as it does not affect version precedence
        val withoutBuild = withoutPrefix.substringBefore('+')
        if (withoutBuild.isEmpty()) return null

        val dashIndex = withoutBuild.indexOf('-')
        val corePart: String
        val preReleasePart: String?
        if (dashIndex >= 0) {
            corePart = withoutBuild.substring(0, dashIndex)
            preReleasePart = withoutBuild.substring(dashIndex + 1)
            if (preReleasePart.isEmpty()) return null
        } else {
            corePart = withoutBuild
            preReleasePart = null
        }

        if (corePart.isEmpty()) return null

        val coreSegments = corePart.split('.')
        val coreNumbers = ArrayList<Int>(maxOf(coreSegments.size, 3))
        for (segment in coreSegments) {
            if (segment.isEmpty() || !segment.all { it.isDigit() }) return null
            val number = segment.toIntOrNull() ?: return null
            if (number < 0) return null
            coreNumbers.add(number)
        }
        while (coreNumbers.size < 3) {
            coreNumbers.add(0)
        }

        val preReleaseIdentifiers = if (preReleasePart != null) {
            val parts = preReleasePart.split('.')
            if (parts.any { it.isEmpty() }) return null
            parts
        } else {
            emptyList()
        }

        return SemVer(core = coreNumbers, preRelease = preReleaseIdentifiers)
    }
}
