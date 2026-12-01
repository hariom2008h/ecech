package com.esech.app.engine

import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionWord
import java.util.Locale
import java.util.UUID

/**
 * Offline .SRT and .VTT subtitle parser & standard .SRT UTF-8 serializer.
 * Automatically computes proportional word-level timestamps by grapheme weight so imported
 * subtitles immediately support word-level karaoke, pop bounce, and per-character styling.
 */
object SubtitleCodec {

    private val timeRangeRegex = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})""",
    )
    private val htmlTagRegex = Regex("""<[^>]+>""")

    fun parse(rawContent: String): List<CaptionCue> {
        val normalized = rawContent
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()

        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<CaptionCue>()

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true) ||
                lines.first().startsWith("NOTE", ignoreCase = true) ||
                lines.first().startsWith("STYLE", ignoreCase = true)
            ) {
                continue
            }

            val timeLineIndex = lines.indexOfFirst { timeRangeRegex.containsMatchIn(it) }
            if (timeLineIndex == -1) continue

            val match = timeRangeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = parseTimestampMs(
                hours = match.groupValues[1].trimEnd(':'),
                minutes = match.groupValues[2],
                seconds = match.groupValues[3],
                millis = match.groupValues[4],
            )
            val endMs = parseTimestampMs(
                hours = match.groupValues[5].trimEnd(':'),
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8],
            ).coerceAtLeast(startMs + 250L)

            val textLines = lines.drop(timeLineIndex + 1)
                .map { htmlTagRegex.replace(it, "").trim() }
                .filter { it.isNotEmpty() }

            if (textLines.isEmpty()) continue
            val combinedText = textLines.joinToString(" ")
            val words = createTimedWords(combinedText, startMs, endMs)
            if (words.isNotEmpty()) {
                cues.add(
                    CaptionCue(
                        id = UUID.randomUUID().toString(),
                        startMs = startMs,
                        endMs = endMs,
                        words = words,
                    ),
                )
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun createTimedWords(text: String, startMs: Long, endMs: Long): List<CaptionWord> {
        val tokens = text.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        val totalDuration = (endMs - startMs).coerceAtLeast(tokens.size * 120L)
        val weights = tokens.map { GraphemeSplitter.split(it).size.coerceAtLeast(1) }
        val totalWeight = weights.sum().coerceAtLeast(1)

        var cursor = startMs
        return tokens.mapIndexed { index, token ->
            val wordDuration = if (index == tokens.lastIndex) {
                (startMs + totalDuration - cursor).coerceAtLeast(100L)
            } else {
                ((totalDuration * weights[index]) / totalWeight).coerceAtLeast(100L)
            }
            val wordEnd = (cursor + wordDuration).coerceAtMost(startMs + totalDuration)
            val word = CaptionWord(
                id = UUID.randomUUID().toString(),
                text = token,
                startMs = cursor,
                endMs = wordEnd.coerceAtLeast(cursor + 80L),
            )
            cursor = word.endMs
            word
        }
    }

    fun exportSrt(cues: List<CaptionCue>): String {
        if (cues.isEmpty()) return ""
        return buildString {
            cues.sortedBy { it.startMs }.forEachIndexed { index, cue ->
                append(index + 1)
                append("\n")
                append(formatSrtTimestamp(cue.startMs))
                append(" --> ")
                append(formatSrtTimestamp(cue.endMs))
                append("\n")
                append(cue.fullText)
                append("\n\n")
            }
        }
    }

    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatCompactTimecode(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val centis = (safe % 1_000L) / 10L
        return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
    }

    private fun parseTimestampMs(
        hours: String,
        minutes: String,
        seconds: String,
        millis: String,
    ): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return h * 3_600_000L + m * 60_000L + s * 1_000L + ms
    }
}
