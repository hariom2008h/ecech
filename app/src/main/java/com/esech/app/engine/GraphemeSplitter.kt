package com.esech.app.engine

import android.icu.text.BreakIterator
import java.util.Locale

/**
 * Represents a single user-perceived grapheme cluster (e.g., a complete Devanagari syllable
 * with consonant + halant + conjunct + vowel matra + anusvara kept intact so Hindi never breaks).
 */
data class GraphemeCluster(
    val index: Int,
    val text: String,
    val startOffset: Int,
    val endOffset: Int,
)

object GraphemeSplitter {

    private val hindiLocale: Locale = Locale.forLanguageTag("hi-IN")

    /**
     * Splits text into extended grapheme clusters using ICU BreakIterator (available on API 24+).
     * Guarantees Devanagari vowel matras (ि, ी, ु, ू, े, ै, ो, ौ), nuktas, anusvaras, and
     * half-letter conjuncts (e.g., क् + ष = क्ष, त् + य + ो + ं = त्यों) remain intact as single units.
     */
    fun split(text: String): List<GraphemeCluster> {
        if (text.isEmpty()) return emptyList()
        val rawSegments = extractBreakSegments(text)
        val clusters = mutableListOf<GraphemeCluster>()
        var index = 0
        for ((start, end) in rawSegments) {
            val raw = text.substring(start, end)
            // Merge trailing Devanagari virama (halant U+094D) conjuncts if iterator stopped before next consonant
            if (clusters.isNotEmpty() && shouldMergeWithPreviousDevanagari(clusters.last().text, raw)) {
                val prev = clusters.removeAt(clusters.lastIndex)
                clusters.add(
                    GraphemeCluster(
                        index = prev.index,
                        text = prev.text + raw,
                        startOffset = prev.startOffset,
                        endOffset = end,
                    ),
                )
            } else {
                clusters.add(
                    GraphemeCluster(
                        index = index++,
                        text = raw,
                        startOffset = start,
                        endOffset = end,
                    ),
                )
            }
        }
        return clusters
    }

    private fun extractBreakSegments(text: String): List<Pair<Int, Int>> {
        val icuResult = runCatching {
            val iterator = BreakIterator.getCharacterInstance(hindiLocale)
            iterator.setText(text)
            val segments = mutableListOf<Pair<Int, Int>>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                segments.add(start to end)
                start = end
                end = iterator.next()
            }
            segments
        }.getOrNull()

        if (!icuResult.isNullOrEmpty()) return icuResult

        val jvmIterator = java.text.BreakIterator.getCharacterInstance(hindiLocale)
        jvmIterator.setText(text)
        val segments = mutableListOf<Pair<Int, Int>>()
        var start = jvmIterator.first()
        var end = jvmIterator.next()
        while (end != java.text.BreakIterator.DONE) {
            segments.add(start to end)
            start = end
            end = jvmIterator.next()
        }
        return segments
    }

    /**
     * Checks if a previous cluster ended with Devanagari Virama (U+094D) or ZWJ,
     * meaning the next Devanagari consonant forms a single visual akshara/conjunct.
     */
    private fun shouldMergeWithPreviousDevanagari(previous: String, current: String): Boolean {
        if (previous.isEmpty() || current.isEmpty()) return false
        val lastChar = previous.last()
        val firstCurrent = current.first()
        val isDevanagariVirama = lastChar == '\u094D' || lastChar == '\u200D'
        val isNextDevanagariLetter = firstCurrent in '\u0900'..'\u097F'
        return isDevanagariVirama && isNextDevanagariLetter
    }

    fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }
}
