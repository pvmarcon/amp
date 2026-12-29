package com.pvmarcon.amp.domain.parser

import com.pvmarcon.amp.domain.model.LyricsLine
import com.pvmarcon.amp.domain.model.SyncedLyrics

object LrcParser {

    private val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]""")

    fun parse(songId: String, rawText: String, source: String? = null): SyncedLyrics {
        val parsedLines = mutableListOf<LyricsLine>()
        val rawLines = rawText.lines()

        for (rawLine in rawLines) {
            val matches = timestampRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue

            val lyricText = rawLine.replace(timestampRegex, "").trim()
            if (lyricText.isEmpty()) continue

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fractionStr = match.groupValues[3]
                val millis = when (fractionStr.length) {
                    0 -> 0L
                    1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
                    else -> fractionStr.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                parsedLines.add(LyricsLine(timeMs = totalMs, text = lyricText))
            }
        }

        if (parsedLines.isNotEmpty()) {
            return SyncedLyrics(
                songId = songId,
                isSynced = true,
                lines = parsedLines.sortedBy { it.timeMs },
                source = source
            )
        }

        val plainLines = rawLines
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[") }
            .mapIndexed { index, text -> LyricsLine(timeMs = index * 1000L, text = text) }

        return SyncedLyrics(
            songId = songId,
            isSynced = false,
            lines = plainLines,
            source = source
        )
    }

    fun findActiveLineIndex(lyrics: SyncedLyrics, positionMs: Long): Int {
        if (!lyrics.isSynced || lyrics.lines.isEmpty()) return -1
        var activeIndex = -1
        for (i in lyrics.lines.indices) {
            if (lyrics.lines[i].timeMs <= positionMs) {
                activeIndex = i
            } else {
                break
            }
        }
        return activeIndex
    }
}
