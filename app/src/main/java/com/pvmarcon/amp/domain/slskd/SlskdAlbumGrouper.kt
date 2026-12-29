package com.pvmarcon.amp.domain.slskd

import com.pvmarcon.amp.domain.model.SlskdAlbumResult
import com.pvmarcon.amp.domain.model.SlskdQualityFilter
import com.pvmarcon.amp.domain.model.SlskdRemoteFile
import java.util.Locale

data class RawPeerSearchResponse(
    val username: String,
    val hasFreeUploadSlot: Boolean,
    val queueLength: Int,
    val uploadSpeedBytesPerSec: Long,
    val files: List<SlskdRemoteFile>
)

/**
 * Pure domain grouper and quality ranker for raw Soulseek / slskd search responses.
 * Groups peer files by parent album folder, extracts human-readable artist/album labels,
 * filters by quality tier, and ranks candidates by availability, completeness, quality, and speed.
 */
object SlskdAlbumGrouper {

    private const val MAX_RESULTS = 40
    private const val UNKNOWN_ARTIST = "Artista desconhecido"
    private const val UNKNOWN_ALBUM = "Álbum desconhecido"

    private val LOSSLESS_EXTENSIONS = setOf("flac", "alac", "wav", "aiff", "wv", "ape")
    private val LOSSY_EXTENSIONS = setOf("mp3", "opus", "ogg", "m4a", "aac")
    val AUDIO_EXTENSIONS: Set<String> = LOSSLESS_EXTENSIONS + LOSSY_EXTENSIONS

    private val DRIVE_LETTER_REGEX = Regex("^[A-Za-z]:$")
    private val DISC_SUBFOLDER_REGEX = Regex("^(?:cd|disc|disk)\\s*\\d+$", RegexOption.IGNORE_CASE)
    private val LEADING_YEAR_REGEX = Regex("^(?:\\[\\d{4}\\]|\\(\\d{4}\\)|\\d{4})\\s*[-._]?\\s+")
    private val TRAILING_BRACKET_TAG_REGEX = Regex("\\s*(?:\\[[^\\]]+\\]|\\{[^\\}]+\\})$")
    private val TRAILING_PAREN_QUALITY_REGEX = Regex(
        "\\s*\\([^)]*(?:flac|alac|wav|mp3|opus|aac|ogg|lossless|web|cd|vinyl|24-?bit|16-?bit|24-\\d+|16-\\d+|320|v0|kbps)[^)]*\\)$",
        RegexOption.IGNORE_CASE
    )
    private val GENERIC_ROOT_SEGMENTS = setOf(
        "music",
        "musica",
        "música",
        "audio",
        "flac",
        "lossless",
        "mp3",
        "albums",
        "albuns",
        "álbuns",
        "downloads",
        "download",
        "soulseek",
        "slsk",
        "slskd",
        "shared",
        "share",
        "complete",
        "completed",
        "library",
        "media",
        "mnt",
        "home",
        "users",
        "data"
    )

    fun isAudioFile(filename: String): Boolean {
        val ext = extractExtension(filename) ?: return false
        return ext in AUDIO_EXTENSIONS
    }

    fun extractParentFolder(filePath: String): String {
        val lastSlash = maxOf(filePath.lastIndexOf('\\'), filePath.lastIndexOf('/'))
        return if (lastSlash > 0) filePath.substring(0, lastSlash) else ""
    }

    /**
     * Splits Windows (`\`) and Unix (`/`) paths and extracts a clean `(artist, album)` pair
     * from typical Soulseek folder structures such as:
     * `Music\Pink Floyd\1973 - Dark Side of the Moon [FLAC]`.
     */
    fun parseFolderDisplayInfo(folderPath: String): Pair<String, String> {
        val rawSegments = folderPath
            .split('\\', '/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !DRIVE_LETTER_REGEX.matches(it) }

        if (rawSegments.isEmpty()) {
            return UNKNOWN_ARTIST to UNKNOWN_ALBUM
        }

        // Handle multi-disc leaf folders such as ".../The Wall [FLAC]/CD1"
        val effectiveSegments = if (rawSegments.size >= 2 && DISC_SUBFOLDER_REGEX.matches(rawSegments.last())) {
            rawSegments.dropLast(1)
        } else {
            rawSegments
        }

        val leafRaw = effectiveSegments.last()
        val parentRaw = effectiveSegments.getOrNull(effectiveSegments.size - 2)
        val cleanedLeaf = cleanFolderSegment(leafRaw)

        val hasGenericParent = parentRaw == null || isGenericRoot(parentRaw)
        if (hasGenericParent && " - " in cleanedLeaf) {
            val parts = cleanedLeaf.split(" - ", limit = 2)
            val parsedArtist = parts[0].trim().ifBlank { UNKNOWN_ARTIST }
            val parsedAlbum = cleanFolderSegment(parts[1]).ifBlank { cleanedLeaf }
            return parsedArtist to parsedAlbum
        }

        val artist = parentRaw
            ?.takeUnless { isGenericRoot(it) }
            ?.let(::cleanArtistSegment)
            ?.ifBlank { null }
            ?: UNKNOWN_ARTIST

        val album = cleanedLeaf.ifBlank { leafRaw.ifBlank { UNKNOWN_ALBUM } }
        return artist to album
    }

    fun groupAndRank(
        responses: List<RawPeerSearchResponse>,
        qualityFilter: SlskdQualityFilter
    ): List<SlskdAlbumResult> {
        if (responses.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<Pair<String, String>, MutableGroup>()

        for (response in responses) {
            val username = response.username.trim()
            if (username.isEmpty()) continue

            for (file in response.files) {
                if (!isAudioFile(file.filename)) continue
                val folderPath = extractParentFolder(file.filename)
                val key = username to folderPath
                val group = grouped.getOrPut(key) {
                    MutableGroup(
                        username = username,
                        folderPath = folderPath,
                        hasFreeUploadSlot = response.hasFreeUploadSlot,
                        queueLength = response.queueLength.coerceAtLeast(0),
                        uploadSpeedBytesPerSec = response.uploadSpeedBytesPerSec.coerceAtLeast(0L)
                    )
                }
                group.mergePeerStats(response)
                group.addFile(file)
            }
        }

        return grouped.values
            .mapNotNull { group -> buildRankedResult(group, qualityFilter) }
            .sortedWith(
                compareByDescending<SlskdAlbumResult> { it.score }
                    .thenByDescending { it.trackCount }
                    .thenByDescending { it.uploadSpeedBytesPerSec }
                    .thenBy { it.id }
            )
            .take(MAX_RESULTS)
    }

    private fun buildRankedResult(
        group: MutableGroup,
        qualityFilter: SlskdQualityFilter
    ): SlskdAlbumResult? {
        val files = group.files.values.toList()
        if (files.isEmpty()) return null

        val extCounts = files
            .mapNotNull { extractExtension(it.filename) }
            .groupingBy { it }
            .eachCount()

        val dominantExt = extCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenByDescending { it.key == "flac" }
                    .thenByDescending { it.key in LOSSLESS_EXTENSIONS }
                    .thenBy { it.key }
            )
            .firstOrNull()
            ?.key
            ?: return null

        val isFlac = dominantExt == "flac"
        val isLossless = dominantExt in LOSSLESS_EXTENSIONS
        val maxBitDepth = files.mapNotNull { it.bitDepth?.takeIf { depth -> depth > 0 } }.maxOrNull()
        val bitRates = files.mapNotNull { it.bitRateKbps?.takeIf { rate -> rate > 0 } }
        val avgBitRateKbps = bitRates.takeIf { it.isNotEmpty() }?.average()?.toInt()

        val matchesFilter = when (qualityFilter) {
            SlskdQualityFilter.FLAC_ONLY -> isFlac
            SlskdQualityFilter.LOSSLESS -> isLossless
            SlskdQualityFilter.MP3_320_PLUS -> isLossless || (avgBitRateKbps ?: 0) >= 320
            SlskdQualityFilter.ANY -> true
        }
        if (!matchesFilter) return null

        val formatLabel = buildFormatLabel(
            dominantExt = dominantExt,
            isLossless = isLossless,
            maxBitDepth = maxBitDepth,
            avgBitRateKbps = avgBitRateKbps
        )

        val trackCount = files.size
        val totalSizeBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val score = computeScore(
            hasFreeUploadSlot = group.hasFreeUploadSlot,
            queueLength = group.queueLength,
            trackCount = trackCount,
            isLossless = isLossless,
            is24Bit = isLossless && (maxBitDepth ?: 0) >= 24,
            uploadSpeedBytesPerSec = group.uploadSpeedBytesPerSec
        )

        val (displayArtist, displayTitle) = parseFolderDisplayInfo(group.folderPath)

        return SlskdAlbumResult(
            id = "${group.username}::${group.folderPath}",
            username = group.username,
            folderPath = group.folderPath,
            displayTitle = displayTitle,
            displayArtist = displayArtist,
            formatLabel = formatLabel,
            isFlac = isFlac,
            isLossless = isLossless,
            avgBitRateKbps = avgBitRateKbps,
            trackCount = trackCount,
            totalSizeBytes = totalSizeBytes,
            hasFreeUploadSlot = group.hasFreeUploadSlot,
            queueLength = group.queueLength,
            uploadSpeedBytesPerSec = group.uploadSpeedBytesPerSec,
            files = files.sortedBy { it.filename },
            score = score
        )
    }

    private fun buildFormatLabel(
        dominantExt: String,
        isLossless: Boolean,
        maxBitDepth: Int?,
        avgBitRateKbps: Int?
    ): String {
        val upper = dominantExt.uppercase(Locale.ROOT)
        return when {
            dominantExt == "flac" && (maxBitDepth ?: 0) >= 24 -> "FLAC 24-bit"
            dominantExt == "flac" -> "FLAC"
            isLossless && (maxBitDepth ?: 0) >= 24 -> "$upper 24-bit"
            isLossless -> upper
            dominantExt == "mp3" && avgBitRateKbps != null -> "MP3 $avgBitRateKbps"
            else -> upper
        }
    }

    private fun computeScore(
        hasFreeUploadSlot: Boolean,
        queueLength: Int,
        trackCount: Int,
        isLossless: Boolean,
        is24Bit: Boolean,
        uploadSpeedBytesPerSec: Long
    ): Double {
        var score = 0.0
        if (hasFreeUploadSlot) {
            score += 50.0
        }
        score -= minOf(queueLength.coerceAtLeast(0), 100) * 0.5
        score += minOf(trackCount, 20) * 2.5
        if (isLossless) {
            score += 20.0
            if (is24Bit) {
                score += 5.0
            }
        }
        score += (uploadSpeedBytesPerSec.coerceAtLeast(0L) / 500_000.0).coerceAtMost(15.0)
        return score
    }

    private fun extractExtension(filename: String): String? {
        val lastSeparator = maxOf(filename.lastIndexOf('\\'), filename.lastIndexOf('/'))
        val lastDot = filename.lastIndexOf('.')
        if (lastDot <= lastSeparator || lastDot == filename.lastIndex) return null
        return filename.substring(lastDot + 1).lowercase(Locale.ROOT)
    }

    private fun isGenericRoot(segment: String): Boolean {
        val normalized = segment.trim().trimStart('@').lowercase(Locale.ROOT)
        return normalized in GENERIC_ROOT_SEGMENTS
    }

    private fun cleanArtistSegment(raw: String): String {
        return raw.trim().replace(TRAILING_BRACKET_TAG_REGEX, "").trim()
    }

    private fun cleanFolderSegment(raw: String): String {
        var result = raw.trim()
        while (true) {
            val stripped = result
                .replace(TRAILING_BRACKET_TAG_REGEX, "")
                .replace(TRAILING_PAREN_QUALITY_REGEX, "")
                .trim()
            if (stripped == result) break
            result = stripped
        }
        result = result.replace(LEADING_YEAR_REGEX, "").trim()
        return result
    }

    private class MutableGroup(
        val username: String,
        val folderPath: String,
        var hasFreeUploadSlot: Boolean,
        var queueLength: Int,
        var uploadSpeedBytesPerSec: Long
    ) {
        val files: LinkedHashMap<String, SlskdRemoteFile> = LinkedHashMap()

        fun mergePeerStats(response: RawPeerSearchResponse) {
            hasFreeUploadSlot = hasFreeUploadSlot || response.hasFreeUploadSlot
            queueLength = minOf(queueLength, response.queueLength.coerceAtLeast(0))
            uploadSpeedBytesPerSec = maxOf(uploadSpeedBytesPerSec, response.uploadSpeedBytesPerSec.coerceAtLeast(0L))
        }

        fun addFile(file: SlskdRemoteFile) {
            files.putIfAbsent(file.filename, file)
        }
    }
}
