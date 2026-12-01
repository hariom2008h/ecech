package com.esech.app.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.esech.app.model.AnimationStyle
import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionFont
import com.esech.app.model.CaptionLayoutConfig
import com.esech.app.model.CaptionPreset
import com.esech.app.model.CaptionPresetId
import com.esech.app.model.CaptionWord
import com.esech.app.model.GraphemeStyle
import com.esech.app.model.ResolvedGraphemeStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Unified Android Canvas renderer shared identically by:
 * 1) Live Jetpack Compose video preview stage (zero-latency 60fps preview)
 * 2) On-device Media3 Transformer CanvasOverlay MP4 frame burn-in
 *
 * Renders true per-grapheme-cluster styling (preserving Devanagari matras and conjuncts),
 * all 6 Cinema-Graded Presets, smooth karaoke pill interpolation, typewriter reveal,
 * pop bounce overshoot, frosted-glass Devanagari pills, and cinema lower-thirds.
 */
class CaptionCanvasRenderer(
    private val fontRegistry: FontRegistry,
) {
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val rectScratch = RectF()

    private data class MeasuredCluster(
        val text: String,
        val style: ResolvedGraphemeStyle,
        val width: Float,
        val ascent: Float,
        val descent: Float,
        val fontSizePx: Float,
        val typeface: Typeface,
        val visibleFraction: Float,
    )

    private data class MeasuredWord(
        val word: CaptionWord,
        val wordIndexInCue: Int,
        val isActive: Boolean,
        val activeProgress: Float,
        val scaleMultiplier: Float,
        val clusters: List<MeasuredCluster>,
        val width: Float,
        val maxAscent: Float,
        val maxDescent: Float,
    )

    private data class MeasuredLine(
        val words: List<MeasuredWord>,
        val totalWidth: Float,
        val maxAscent: Float,
        val maxDescent: Float,
        val spaceWidth: Float,
    )

    fun drawFrame(
        canvas: Canvas,
        frameWidth: Float,
        frameHeight: Float,
        currentTimeMs: Long,
        cues: List<CaptionCue>,
        layout: CaptionLayoutConfig,
        availableFonts: List<CaptionFont>,
        selectedCueId: String? = null,
        selectedWordId: String? = null,
        selectedGraphemeIndex: Int? = null,
        showSelectionHighlight: Boolean = false,
    ) {
        if (frameWidth <= 1f || frameHeight <= 1f || cues.isEmpty()) return

        val activeCue = cues.firstOrNull { currentTimeMs in it.startMs..it.endMs }
            ?: return

        val preset = CaptionPreset.byId(layout.presetId)
        val unitScale = min(frameWidth, frameHeight) / 360f
        val baseTextPx = layout.baseFontSizeSp * unitScale
        val maxLineWidth = frameWidth * 0.84f
        val spacePx = baseTextPx * 0.30f

        val containsHindi = activeCue.words.any { GraphemeSplitter.containsDevanagari(it.text) }
        val devanagariPadFactor = if (preset.devanagariExtraPadding || containsHindi) 0.24f else 0.08f

        // Compute total graphemes for Typewriter animation
        val cueClustersTotal = activeCue.words.sumOf { GraphemeSplitter.split(it.text).size }.coerceAtLeast(1)
        val cueDuration = (activeCue.endMs - activeCue.startMs).coerceAtLeast(1L)
        val cueProgress = ((currentTimeMs - activeCue.startMs).toFloat() / cueDuration.toFloat()).coerceIn(0f, 1f)
        val revealedClustersTarget = if (layout.animationStyle == AnimationStyle.TYPEWRITER) {
            (cueProgress * cueClustersTotal * 1.12f).toInt().coerceIn(1, cueClustersTotal)
        } else {
            Int.MAX_VALUE
        }

        // Measure all words and grapheme clusters
        var runningClusterCursor = 0
        val measuredWords = activeCue.words.mapIndexed { wordIdx, word ->
            val isActive = currentTimeMs in word.startMs..word.endMs
            val wordDur = (word.endMs - word.startMs).coerceAtLeast(1L)
            val wordProgress = ((currentTimeMs - word.startMs).toFloat() / wordDur.toFloat()).coerceIn(0f, 1f)

            val popScale = when (layout.animationStyle) {
                AnimationStyle.POP_BOUNCE -> {
                    if (isActive) {
                        val t = (wordProgress / 0.28f).coerceIn(0f, 1f)
                        1f + 0.14f * sin(t * PI).toFloat()
                    } else {
                        1f
                    }
                }
                else -> 1f
            }

            val displayText = if (preset.uppercase && !GraphemeSplitter.containsDevanagari(word.text)) {
                word.text.uppercase()
            } else {
                word.text
            }
            val clusters = GraphemeSplitter.split(displayText)

            val measuredClusters = clusters.mapIndexed { clusterIdx, cluster ->
                val globalIndex = runningClusterCursor++
                val visible = if (globalIndex < revealedClustersTarget) 1f else 0f

                val resolved = resolveStyle(
                    preset = preset,
                    word = word,
                    wordIndexInCue = wordIdx,
                    clusterIndex = clusterIdx,
                    isActiveWord = isActive,
                    isDevanagariWord = GraphemeSplitter.containsDevanagari(word.text),
                )

                val tf = fontRegistry.getTypeface(resolved.fontId, availableFonts)
                val fontSizePx = baseTextPx * resolved.sizeScale * popScale
                configurePaintForStyle(textPaint, tf, resolved, fontSizePx)

                val fm = textPaint.fontMetrics
                val width = if (visible > 0f) textPaint.measureText(cluster.text) else 0f
                MeasuredCluster(
                    text = cluster.text,
                    style = resolved,
                    width = width,
                    ascent = -fm.ascent,
                    descent = fm.descent,
                    fontSizePx = fontSizePx,
                    typeface = tf,
                    visibleFraction = visible,
                )
            }

            val wordWidth = measuredClusters.sumOf { it.width.toDouble() }.toFloat()
            val maxAsc = measuredClusters.maxOfOrNull { it.ascent } ?: (baseTextPx * 0.85f)
            val maxDesc = measuredClusters.maxOfOrNull { it.descent } ?: (baseTextPx * 0.25f)

            MeasuredWord(
                word = word,
                wordIndexInCue = wordIdx,
                isActive = isActive,
                activeProgress = wordProgress,
                scaleMultiplier = popScale,
                clusters = measuredClusters,
                width = wordWidth,
                maxAscent = maxAsc,
                maxDescent = maxDesc,
            )
        }

        // Group words into visual lines respecting maxWordsPerLine and maxLineWidth
        val lines = mutableListOf<MeasuredLine>()
        var currentLineWords = mutableListOf<MeasuredWord>()
        var currentWidth = 0f

        for (mw in measuredWords) {
            val extraSpace = if (currentLineWords.isEmpty()) 0f else spacePx
            val exceedsWidth = currentLineWords.isNotEmpty() && (currentWidth + extraSpace + mw.width > maxLineWidth)
            val exceedsCount = currentLineWords.size >= layout.maxWordsPerLine.coerceAtLeast(1)
            if (exceedsWidth || exceedsCount) {
                lines.add(buildLine(currentLineWords, spacePx))
                currentLineWords = mutableListOf(mw)
                currentWidth = mw.width
            } else {
                currentLineWords.add(mw)
                currentWidth += extraSpace + mw.width
            }
        }
        if (currentLineWords.isNotEmpty()) {
            lines.add(buildLine(currentLineWords, spacePx))
        }

        if (lines.isEmpty()) return

        // Fade-Rise animation offset & alpha
        val cueAlpha = when (layout.animationStyle) {
            AnimationStyle.FADE_RISE -> (cueProgress / 0.16f).coerceIn(0f, 1f)
            else -> 1f
        }
        val riseOffsetPx = when (layout.animationStyle) {
            AnimationStyle.FADE_RISE -> (1f - cueAlpha) * (18f * unitScale)
            else -> 0f
        }

        val lineSpacingPx = baseTextPx * (0.28f + devanagariPadFactor)
        val totalTextHeight = lines.sumOf { (it.maxAscent + it.maxDescent).toDouble() }.toFloat() +
            lineSpacingPx * (lines.size - 1)
        val maxVisualWidth = lines.maxOf { it.totalWidth }

        val centerY = frameHeight * layout.verticalPosition.coerceIn(0.15f, 0.88f) + riseOffsetPx
        val blockTop = centerY - totalTextHeight / 2f
        val blockBottom = centerY + totalTextHeight / 2f

        val padH = baseTextPx * (if (preset.id == CaptionPresetId.CINEMA_LOWER_THIRD) 0.75f else 0.56f)
        val padV = baseTextPx * (0.34f + devanagariPadFactor)

        // Draw preset container backdrop (Frosted Glass Pill, Karaoke Plate, Typewriter Ribbon, Cinema Lower-Third)
        drawPresetBackdrop(
            canvas = canvas,
            preset = preset,
            frameWidth = frameWidth,
            blockLeft = (frameWidth - maxVisualWidth) / 2f - padH,
            blockTop = blockTop - padV,
            blockRight = (frameWidth + maxVisualWidth) / 2f + padH,
            blockBottom = blockBottom + padV,
            unitScale = unitScale,
            cueAlpha = cueAlpha,
        )

        // Compute per-line word bounding rectangles so Sliding Karaoke Pill can glide smoothly
        val wordRects = HashMap<String, RectF>()
        var lineY = blockTop
        lines.forEach { line ->
            var cursorX = (frameWidth - line.totalWidth) / 2f
            val baselineY = lineY + line.maxAscent
            line.words.forEach { mw ->
                val pillPadX = baseTextPx * 0.20f
                val pillPadTop = baseTextPx * (0.14f + devanagariPadFactor * 0.6f)
                val pillPadBottom = baseTextPx * (0.14f + devanagariPadFactor * 0.4f)
                wordRects[mw.word.id] = RectF(
                    cursorX - pillPadX,
                    baselineY - mw.maxAscent - pillPadTop,
                    cursorX + mw.width + pillPadX,
                    baselineY + mw.maxDescent + pillPadBottom,
                )
                cursorX += mw.width + line.spaceWidth
            }
            lineY += line.maxAscent + line.maxDescent + lineSpacingPx
        }

        // Draw Sliding Karaoke Pill behind active word
        if (layout.animationStyle == AnimationStyle.KARAOKE_SLIDE && Color.alpha(preset.accentPillColorArgb) > 0) {
            drawSlidingKaraokePill(
                canvas = canvas,
                activeCue = activeCue,
                wordRects = wordRects,
                currentTimeMs = currentTimeMs,
                pillColorArgb = preset.accentPillColorArgb,
                unitScale = unitScale,
                cueAlpha = cueAlpha,
            )
        }

        // Draw each line, word, and individual grapheme cluster
        lineY = blockTop
        var lastVisibleRightX = frameWidth / 2f
        var lastVisibleTopY = blockTop
        var lastVisibleBottomY = blockBottom

        lines.forEach { line ->
            var cursorX = (frameWidth - line.totalWidth) / 2f
            val baselineY = lineY + line.maxAscent

            line.words.forEach { mw ->
                val isSelectedWord = showSelectionHighlight &&
                    selectedCueId == activeCue.id &&
                    selectedWordId == mw.word.id

                // Subtle studio outline for currently selected word in Style tab
                if (isSelectedWord && selectedGraphemeIndex == null) {
                    wordRects[mw.word.id]?.let { r ->
                        strokePaint.color = 0xCCF59E0B.toInt()
                        strokePaint.strokeWidth = 1.6f * unitScale
                        canvas.drawRoundRect(r, 8f * unitScale, 8f * unitScale, strokePaint)
                    }
                }

                mw.clusters.forEachIndexed { clusterIdx, cluster ->
                    if (cluster.visibleFraction <= 0f) return@forEachIndexed

                    val clusterLeft = cursorX
                    val clusterRight = cursorX + cluster.width
                    val clusterCenterX = (clusterLeft + clusterRight) / 2f
                    val clusterCenterY = baselineY - (cluster.ascent - cluster.descent) * 0.5f

                    val isSelectedCluster = isSelectedWord && selectedGraphemeIndex == clusterIdx

                    canvas.save()
                    if (abs(cluster.style.tiltDegrees) > 0.1f) {
                        canvas.rotate(cluster.style.tiltDegrees, clusterCenterX, clusterCenterY)
                    }

                    // Per-grapheme highlight pill (if user customized pill color)
                    if (Color.alpha(cluster.style.highlightPillColorArgb) > 0) {
                        bgPaint.shader = null
                        bgPaint.color = applyAlpha(cluster.style.highlightPillColorArgb, cueAlpha)
                        val cpX = cluster.fontSizePx * 0.11f
                        val cpY = cluster.fontSizePx * (0.10f + devanagariPadFactor * 0.35f)
                        rectScratch.set(
                            clusterLeft - cpX,
                            baselineY - cluster.ascent - cpY,
                            clusterRight + cpX,
                            baselineY + cluster.descent + cpY,
                        )
                        val cr = 6f * unitScale
                        canvas.drawRoundRect(rectScratch, cr, cr, bgPaint)
                    }

                    // Selection highlight box around individual selected grapheme cluster
                    if (isSelectedCluster) {
                        strokePaint.color = 0xFFFBBF24.toInt()
                        strokePaint.strokeWidth = 2f * unitScale
                        rectScratch.set(
                            clusterLeft - 2f * unitScale,
                            baselineY - cluster.ascent - 2f * unitScale,
                            clusterRight + 2f * unitScale,
                            baselineY + cluster.descent + 2f * unitScale,
                        )
                        canvas.drawRoundRect(rectScratch, 5f * unitScale, 5f * unitScale, strokePaint)
                    }

                    // Configure text paint with exact grapheme cluster font, weight, italic, color & glow
                    configurePaintForStyle(textPaint, cluster.typeface, cluster.style, cluster.fontSizePx)
                    textPaint.color = applyAlpha(cluster.style.colorArgb, cueAlpha)

                    if (cluster.style.glowRadius > 0.5f && Color.alpha(cluster.style.glowColorArgb) > 0) {
                        textPaint.setShadowLayer(
                            cluster.style.glowRadius * unitScale,
                            0f,
                            if (cluster.style.glowColorArgb == preset.shadowColorArgb) 2.5f * unitScale else 0f,
                            applyAlpha(cluster.style.glowColorArgb, cueAlpha),
                        )
                    } else if (Color.alpha(preset.shadowColorArgb) > 0) {
                        textPaint.setShadowLayer(
                            6f * unitScale,
                            0f,
                            2.5f * unitScale,
                            applyAlpha(preset.shadowColorArgb, cueAlpha),
                        )
                    } else {
                        textPaint.clearShadowLayer()
                    }

                    canvas.drawText(cluster.text, clusterLeft, baselineY, textPaint)
                    canvas.restore()

                    lastVisibleRightX = clusterRight
                    lastVisibleTopY = baselineY - cluster.ascent
                    lastVisibleBottomY = baselineY + cluster.descent
                    cursorX += cluster.width
                }

                cursorX += line.spaceWidth
            }

            lineY += line.maxAscent + line.maxDescent + lineSpacingPx
        }

        // Blinking amber typewriter cursor for Investigative Ribbon preset or Typewriter animation
        if (layout.animationStyle == AnimationStyle.TYPEWRITER) {
            val blinkOn = ((currentTimeMs / 320L) % 2L) == 0L
            if (blinkOn) {
                bgPaint.shader = null
                bgPaint.color = applyAlpha(0xFFF59E0B.toInt(), cueAlpha)
                val cursorW = 2.6f * unitScale
                rectScratch.set(
                    lastVisibleRightX + 3f * unitScale,
                    lastVisibleTopY + 2f * unitScale,
                    lastVisibleRightX + 3f * unitScale + cursorW,
                    lastVisibleBottomY - 1f * unitScale,
                )
                canvas.drawRoundRect(rectScratch, 1.5f * unitScale, 1.5f * unitScale, bgPaint)
            }
        }

        textPaint.clearShadowLayer()
    }

    private fun drawPresetBackdrop(
        canvas: Canvas,
        preset: CaptionPreset,
        frameWidth: Float,
        blockLeft: Float,
        blockTop: Float,
        blockRight: Float,
        blockBottom: Float,
        unitScale: Float,
        cueAlpha: Float,
    ) {
        if (Color.alpha(preset.plateColorArgb) == 0 && preset.id != CaptionPresetId.CINEMA_LOWER_THIRD) {
            return
        }

        when (preset.id) {
            CaptionPresetId.CINEMA_LOWER_THIRD -> {
                val left = (frameWidth * 0.08f).coerceAtMost(blockLeft)
                val right = (frameWidth * 0.92f).coerceAtLeast(blockRight)
                bgPaint.shader = LinearGradient(
                    left,
                    blockTop,
                    right,
                    blockTop,
                    intArrayOf(
                        applyAlpha(0xD90A0D13.toInt(), cueAlpha),
                        applyAlpha(0xB30D1119.toInt(), cueAlpha),
                        applyAlpha(0x330A0D13.toInt(), cueAlpha),
                    ),
                    floatArrayOf(0f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
                rectScratch.set(left, blockTop, right, blockBottom)
                canvas.drawRoundRect(rectScratch, 6f * unitScale, 6f * unitScale, bgPaint)
                bgPaint.shader = null

                // Crisp vertical cinema amber accent rule on the left
                bgPaint.color = applyAlpha(preset.accentPillColorArgb, cueAlpha)
                rectScratch.set(left, blockTop + 4f * unitScale, left + 3.5f * unitScale, blockBottom - 4f * unitScale)
                canvas.drawRoundRect(rectScratch, 2f * unitScale, 2f * unitScale, bgPaint)
            }

            CaptionPresetId.FROSTED_GLASS_HINDI -> {
                // Multi-layer translucent frosted-glass pill with subtle top-to-bottom sheen and rim border
                val corner = 18f * unitScale
                rectScratch.set(blockLeft, blockTop, blockRight, blockBottom)
                bgPaint.shader = LinearGradient(
                    blockLeft,
                    blockTop,
                    blockLeft,
                    blockBottom,
                    applyAlpha(0xCC22293A.toInt(), cueAlpha),
                    applyAlpha(0xBA111520.toInt(), cueAlpha),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRoundRect(rectScratch, corner, corner, bgPaint)
                bgPaint.shader = null

                // Frosted inner glass rim
                strokePaint.color = applyAlpha(preset.borderColorArgb, cueAlpha)
                strokePaint.strokeWidth = 1.2f * unitScale
                canvas.drawRoundRect(rectScratch, corner, corner, strokePaint)
            }

            CaptionPresetId.INVESTIGATIVE_TYPEWRITER -> {
                val corner = 5f * unitScale
                rectScratch.set(blockLeft, blockTop, blockRight, blockBottom)
                bgPaint.shader = null
                bgPaint.color = applyAlpha(preset.plateColorArgb, cueAlpha)
                canvas.drawRoundRect(rectScratch, corner, corner, bgPaint)

                // Top amber tape hairline
                bgPaint.color = applyAlpha(preset.accentPillColorArgb, cueAlpha)
                canvas.drawRect(blockLeft, blockTop, blockRight, blockTop + 2.2f * unitScale, bgPaint)
            }

            else -> {
                val corner = 14f * unitScale
                rectScratch.set(blockLeft, blockTop, blockRight, blockBottom)
                bgPaint.shader = null
                bgPaint.color = applyAlpha(preset.plateColorArgb, cueAlpha)
                canvas.drawRoundRect(rectScratch, corner, corner, bgPaint)
                if (Color.alpha(preset.borderColorArgb) > 0) {
                    strokePaint.color = applyAlpha(preset.borderColorArgb, cueAlpha)
                    strokePaint.strokeWidth = 1f * unitScale
                    canvas.drawRoundRect(rectScratch, corner, corner, strokePaint)
                }
            }
        }
    }

    private fun drawSlidingKaraokePill(
        canvas: Canvas,
        activeCue: CaptionCue,
        wordRects: Map<String, RectF>,
        currentTimeMs: Long,
        pillColorArgb: Int,
        unitScale: Float,
        cueAlpha: Float,
    ) {
        val activeIdx = activeCue.words.indexOfFirst { currentTimeMs in it.startMs..it.endMs }
        if (activeIdx == -1) return

        val currentWord = activeCue.words[activeIdx]
        val currentRect = wordRects[currentWord.id] ?: return

        val prevRect = if (activeIdx > 0) wordRects[activeCue.words[activeIdx - 1].id] else null
        val elapsedInWord = (currentTimeMs - currentWord.startMs).coerceAtLeast(0L)
        val slideDurationMs = 110f
        val t = (elapsedInWord / slideDurationMs).coerceIn(0f, 1f)
        // Smooth ease-out cubic interpolation between previous word pill and active word pill (on same row)
        val eased = 1f - (1f - t) * (1f - t) * (1f - t)

        val sameRow = prevRect != null && abs(prevRect.centerY() - currentRect.centerY()) < currentRect.height() * 0.6f
        if (sameRow && prevRect != null && t < 1f) {
            rectScratch.set(
                lerp(prevRect.left, currentRect.left, eased),
                lerp(prevRect.top, currentRect.top, eased),
                lerp(prevRect.right, currentRect.right, eased),
                lerp(prevRect.bottom, currentRect.bottom, eased),
            )
        } else {
            rectScratch.set(currentRect)
        }

        bgPaint.shader = null
        bgPaint.color = applyAlpha(pillColorArgb, cueAlpha)
        val radius = 10f * unitScale
        canvas.drawRoundRect(rectScratch, radius, radius, bgPaint)
    }

    private fun resolveStyle(
        preset: CaptionPreset,
        word: CaptionWord,
        wordIndexInCue: Int,
        clusterIndex: Int,
        isActiveWord: Boolean,
        isDevanagariWord: Boolean,
    ): ResolvedGraphemeStyle {
        val wordOverride = word.wordStyle
        val charOverride = word.graphemeStyles[clusterIndex]

        // Editorial Mixed Serif automatically alternates Sans + Italic Serif on emphasis / active words
        val editorialSerifWord = preset.id == CaptionPresetId.EDITORIAL_MIXED_SERIF &&
            (isActiveWord || wordIndexInCue % 3 == 1)

        val defaultFontId = when {
            isDevanagariWord && preset.primaryFontId == CaptionFont.ID_BEBAS_NEUE ->
                CaptionFont.ID_NOTO_DEVANAGARI
            isDevanagariWord && preset.id == CaptionPresetId.FROSTED_GLASS_HINDI ->
                CaptionFont.ID_NOTO_DEVANAGARI
            editorialSerifWord -> preset.secondaryFontId
            else -> preset.primaryFontId
        }

        val defaultColor = if (isActiveWord) preset.activeWordColorArgb else preset.baseTextColorArgb
        val defaultItalic = editorialSerifWord
        val defaultScale = if (editorialSerifWord) 1.09f else 1.0f

        val fontId = charOverride?.fontId ?: wordOverride.fontId ?: defaultFontId
        val isBold = charOverride?.isBold ?: wordOverride.isBold ?: preset.isBoldDefault
        val isItalic = charOverride?.isItalic ?: wordOverride.isItalic ?: defaultItalic
        val sizeScale = (charOverride?.sizeScale ?: wordOverride.sizeScale ?: defaultScale).coerceIn(0.6f, 2.2f)
        val colorArgb = charOverride?.colorArgb ?: wordOverride.colorArgb ?: defaultColor
        val pillArgb = charOverride?.highlightPillColorArgb ?: wordOverride.highlightPillColorArgb ?: 0x00000000
        val glowArgb = charOverride?.glowColorArgb ?: wordOverride.glowColorArgb ?: preset.shadowColorArgb
        val glowRadius = charOverride?.glowRadius ?: wordOverride.glowRadius ?: 0f
        val tiltDegrees = (charOverride?.tiltDegrees ?: wordOverride.tiltDegrees ?: 0f).coerceIn(-25f, 25f)

        return ResolvedGraphemeStyle(
            fontId = fontId,
            isBold = isBold,
            isItalic = isItalic,
            sizeScale = sizeScale,
            colorArgb = colorArgb,
            highlightPillColorArgb = pillArgb,
            glowColorArgb = glowArgb,
            glowRadius = glowRadius,
            tiltDegrees = tiltDegrees,
        )
    }

    private fun configurePaintForStyle(
        paint: Paint,
        baseTypeface: Typeface,
        style: ResolvedGraphemeStyle,
        fontSizePx: Float,
    ) {
        val tfStyle = when {
            style.isBold && style.isItalic -> Typeface.BOLD_ITALIC
            style.isBold -> Typeface.BOLD
            style.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        paint.typeface = Typeface.create(baseTypeface, tfStyle)
        paint.textSize = fontSizePx
        paint.isFakeBoldText = style.isBold
        paint.textSkewX = if (style.isItalic) -0.20f else 0f
    }

    private fun buildLine(words: List<MeasuredWord>, spaceWidth: Float): MeasuredLine {
        val totalWidth = words.sumOf { it.width.toDouble() }.toFloat() +
            spaceWidth * max(0, words.size - 1)
        val maxAscent = words.maxOfOrNull { it.maxAscent } ?: 0f
        val maxDescent = words.maxOfOrNull { it.maxDescent } ?: 0f
        return MeasuredLine(
            words = words,
            totalWidth = totalWidth,
            maxAscent = maxAscent,
            maxDescent = maxDescent,
            spaceWidth = spaceWidth,
        )
    }

    private fun applyAlpha(colorArgb: Int, factor: Float): Int {
        val origAlpha = Color.alpha(colorArgb)
        val newAlpha = (origAlpha * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return (colorArgb and 0x00FFFFFF) or (newAlpha shl 24)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        /**
         * 1-Tap Per-Character Preset: First-Letter Serif.
         * Styles grapheme cluster 0 of every word with italic Playfair Display, elevated scale,
         * warm champagne gold, and a subtle editorial tilt — keeping Devanagari matras intact.
         */
        fun applyFirstLetterSerif(cue: CaptionCue): CaptionCue {
            val updatedWords = cue.words.map { word ->
                val clusters = GraphemeSplitter.split(word.text)
                if (clusters.isEmpty()) return@map word
                val firstClusterStyle = GraphemeStyle(
                    fontId = if (GraphemeSplitter.containsDevanagari(clusters.first().text)) {
                        CaptionFont.ID_NOTO_DEVANAGARI
                    } else {
                        CaptionFont.ID_PLAYFAIR
                    },
                    isBold = true,
                    isItalic = true,
                    sizeScale = 1.30f,
                    colorArgb = 0xFFE8C87E.toInt(),
                    glowColorArgb = 0x99F59E0B.toInt(),
                    glowRadius = 6f,
                    tiltDegrees = -4.5f,
                )
                word.copy(
                    graphemeStyles = word.graphemeStyles + (0 to firstClusterStyle),
                )
            }
            return cue.copy(words = updatedWords)
        }

        /**
         * 1-Tap Per-Character Preset: Kinetic Mix.
         * Assigns rhythmic mixed typography, cinema amber/ivory contrast, subtle scale cadence,
         * and editorial micro-tilts across individual grapheme clusters.
         */
        fun applyKineticMix(cue: CaptionCue): CaptionCue {
            val tilts = floatArrayOf(-5.5f, 3.5f, -2.5f, 5.0f, -4.0f, 2.0f)
            val scales = floatArrayOf(1.20f, 0.96f, 1.12f, 1.0f, 1.16f, 0.94f)
            val colors = intArrayOf(
                0xFFF5A623.toInt(),
                0xFFF5F2EB.toInt(),
                0xFFE8C87E.toInt(),
                0xFFF5F2EB.toInt(),
                0xFFD97757.toInt(),
                0xFFF5F2EB.toInt(),
            )

            var globalCharIdx = 0
            val updatedWords = cue.words.map { word ->
                val isHindi = GraphemeSplitter.containsDevanagari(word.text)
                val clusters = GraphemeSplitter.split(word.text)
                val newMap = mutableMapOf<Int, GraphemeStyle>()
                clusters.forEachIndexed { idx, _ ->
                    val slot = globalCharIdx % tilts.size
                    val chosenFont = when {
                        isHindi -> CaptionFont.ID_NOTO_DEVANAGARI
                        slot % 3 == 0 -> CaptionFont.ID_PLAYFAIR
                        slot % 3 == 1 -> CaptionFont.ID_SPACE_GROTESK
                        else -> CaptionFont.ID_JETBRAINS_MONO
                    }
                    newMap[idx] = GraphemeStyle(
                        fontId = chosenFont,
                        isBold = slot % 2 == 0,
                        isItalic = slot % 3 == 0,
                        sizeScale = scales[slot],
                        colorArgb = colors[slot],
                        highlightPillColorArgb = if (slot == 0) 0xCC1B202C.toInt() else null,
                        glowColorArgb = if (slot % 2 == 0) 0x99F59E0B.toInt() else null,
                        glowRadius = if (slot % 2 == 0) 5f else 0f,
                        tiltDegrees = tilts[slot],
                    )
                    globalCharIdx++
                }
                word.copy(graphemeStyles = newMap)
            }
            return cue.copy(words = updatedWords)
        }
    }
}
