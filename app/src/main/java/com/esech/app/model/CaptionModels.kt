package com.esech.app.model

import androidx.annotation.FontRes
import com.esech.app.R

/**
 * Bundled or user-imported font descriptor usable in both Compose UI and Android Canvas export.
 */
data class CaptionFont(
    val id: String,
    val displayName: String,
    val category: String,
    @FontRes val resId: Int? = null,
    val filePath: String? = null,
    val isDevanagariOptimized: Boolean = false,
) {
    companion object {
        const val ID_SPACE_GROTESK = "space_grotesk"
        const val ID_INTER = "inter"
        const val ID_PLAYFAIR = "playfair_display"
        const val ID_JETBRAINS_MONO = "jetbrains_mono"
        const val ID_BEBAS_NEUE = "bebas_neue"
        const val ID_NOTO_DEVANAGARI = "noto_sans_devanagari"
        const val ID_PLUS_JAKARTA = "plus_jakarta_sans"
        const val ID_CINZEL = "cinzel"

        val bundledFonts: List<CaptionFont> = listOf(
            CaptionFont(ID_SPACE_GROTESK, "Space Grotesk", "Modern Sans", R.font.space_grotesk),
            CaptionFont(ID_PLAYFAIR, "Playfair Serif", "Editorial", R.font.playfair_display),
            CaptionFont(ID_BEBAS_NEUE, "Bebas Display", "Viral Bold", R.font.bebas_neue),
            CaptionFont(
                ID_NOTO_DEVANAGARI,
                "Noto Devanagari",
                "Hindi / Script",
                R.font.noto_sans_devanagari,
                isDevanagariOptimized = true,
            ),
            CaptionFont(ID_JETBRAINS_MONO, "JetBrains Mono", "Typewriter", R.font.jetbrains_mono),
            CaptionFont(ID_PLUS_JAKARTA, "Plus Jakarta", "Clean Sans", R.font.plus_jakarta_sans),
            CaptionFont(ID_CINZEL, "Cinzel Cinema", "Film Title", R.font.cinzel),
            CaptionFont(ID_INTER, "Inter Studio", "Neutral", R.font.inter),
        )
    }
}

/**
 * Per-grapheme-cluster or per-word style override. Null properties inherit from parent/preset.
 */
data class GraphemeStyle(
    val fontId: String? = null,
    val isBold: Boolean? = null,
    val isItalic: Boolean? = null,
    val sizeScale: Float? = null,
    val colorArgb: Int? = null,
    val highlightPillColorArgb: Int? = null,
    val glowColorArgb: Int? = null,
    val glowRadius: Float? = null,
    val tiltDegrees: Float? = null,
) {
    fun isEmpty(): Boolean =
        fontId == null &&
            isBold == null &&
            isItalic == null &&
            sizeScale == null &&
            colorArgb == null &&
            highlightPillColorArgb == null &&
            glowColorArgb == null &&
            glowRadius == null &&
            tiltDegrees == null
}

/**
 * Resolved concrete style ready for Android Canvas drawing.
 */
data class ResolvedGraphemeStyle(
    val fontId: String,
    val isBold: Boolean,
    val isItalic: Boolean,
    val sizeScale: Float,
    val colorArgb: Int,
    val highlightPillColorArgb: Int,
    val glowColorArgb: Int,
    val glowRadius: Float,
    val tiltDegrees: Float,
)

data class CaptionWord(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val wordStyle: GraphemeStyle = GraphemeStyle(),
    val graphemeStyles: Map<Int, GraphemeStyle> = emptyMap(),
)

data class CaptionCue(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<CaptionWord>,
) {
    val fullText: String
        get() = words.joinToString(" ") { it.text }
}

enum class AnimationStyle(val label: String) {
    POP_BOUNCE("Pop Bounce"),
    KARAOKE_SLIDE("Karaoke Slide"),
    TYPEWRITER("Typewriter"),
    FADE_RISE("Fade Rise"),
    NONE("Static"),
}

enum class CaptionPresetId {
    VIRAL_STACKED_POP,
    EDITORIAL_MIXED_SERIF,
    SLIDING_KARAOKE_PILL,
    INVESTIGATIVE_TYPEWRITER,
    FROSTED_GLASS_HINDI,
    CINEMA_LOWER_THIRD,
}

/**
 * 6 Cinema-Graded Presets built on 60-30-10 color theory with zero harsh neon defaults.
 */
data class CaptionPreset(
    val id: CaptionPresetId,
    val name: String,
    val subtitle: String,
    val primaryFontId: String,
    val secondaryFontId: String,
    val baseTextColorArgb: Int,
    val activeWordColorArgb: Int,
    val plateColorArgb: Int,
    val accentPillColorArgb: Int,
    val borderColorArgb: Int,
    val shadowColorArgb: Int,
    val defaultAnimation: AnimationStyle,
    val defaultVerticalPosition: Float,
    val defaultBaseFontSizeSp: Float,
    val uppercase: Boolean = false,
    val isBoldDefault: Boolean = true,
    val maxWordsPerLine: Int = 4,
    val devanagariExtraPadding: Boolean = false,
    val previewSwatches: List<Int>,
) {
    companion object {
        val all: List<CaptionPreset> = listOf(
            CaptionPreset(
                id = CaptionPresetId.VIRAL_STACKED_POP,
                name = "Viral Stacked Pop",
                subtitle = "Bold stacked impact · Warm Amber",
                primaryFontId = CaptionFont.ID_BEBAS_NEUE,
                secondaryFontId = CaptionFont.ID_SPACE_GROTESK,
                baseTextColorArgb = 0xFFF5F2EB.toInt(),
                activeWordColorArgb = 0xFFF5A623.toInt(),
                plateColorArgb = 0x00000000,
                accentPillColorArgb = 0x00000000,
                borderColorArgb = 0x00000000,
                shadowColorArgb = 0xE6080A0E.toInt(),
                defaultAnimation = AnimationStyle.POP_BOUNCE,
                defaultVerticalPosition = 0.72f,
                defaultBaseFontSizeSp = 36f,
                uppercase = true,
                isBoldDefault = true,
                maxWordsPerLine = 3,
                previewSwatches = listOf(0xFF10131A.toInt(), 0xFFF5F2EB.toInt(), 0xFFF5A623.toInt()),
            ),
            CaptionPreset(
                id = CaptionPresetId.EDITORIAL_MIXED_SERIF,
                name = "Mixed Serif Editorial",
                subtitle = "Clean Sans + Italic Serif contrast",
                primaryFontId = CaptionFont.ID_PLUS_JAKARTA,
                secondaryFontId = CaptionFont.ID_PLAYFAIR,
                baseTextColorArgb = 0xFFF3EFE6.toInt(),
                activeWordColorArgb = 0xFFE8C87E.toInt(),
                plateColorArgb = 0x660D1017.toInt(),
                accentPillColorArgb = 0x00000000,
                borderColorArgb = 0x33E8C87E.toInt(),
                shadowColorArgb = 0xCC06080C.toInt(),
                defaultAnimation = AnimationStyle.FADE_RISE,
                defaultVerticalPosition = 0.74f,
                defaultBaseFontSizeSp = 29f,
                uppercase = false,
                isBoldDefault = false,
                maxWordsPerLine = 4,
                previewSwatches = listOf(0xFF141821.toInt(), 0xFFF3EFE6.toInt(), 0xFFE8C87E.toInt()),
            ),
            CaptionPreset(
                id = CaptionPresetId.SLIDING_KARAOKE_PILL,
                name = "Sliding Karaoke Pill",
                subtitle = "Gliding burnt-amber active pill",
                primaryFontId = CaptionFont.ID_SPACE_GROTESK,
                secondaryFontId = CaptionFont.ID_SPACE_GROTESK,
                baseTextColorArgb = 0xFFDAD5CB.toInt(),
                activeWordColorArgb = 0xFF0B0D11.toInt(),
                plateColorArgb = 0xB30F131B.toInt(),
                accentPillColorArgb = 0xFFF59E0B.toInt(),
                borderColorArgb = 0x26FFFFFF.toInt(),
                shadowColorArgb = 0x9905070A.toInt(),
                defaultAnimation = AnimationStyle.KARAOKE_SLIDE,
                defaultVerticalPosition = 0.73f,
                defaultBaseFontSizeSp = 28f,
                uppercase = false,
                isBoldDefault = true,
                maxWordsPerLine = 4,
                previewSwatches = listOf(0xFF0F131B.toInt(), 0xFFDAD5CB.toInt(), 0xFFF59E0B.toInt()),
            ),
            CaptionPreset(
                id = CaptionPresetId.INVESTIGATIVE_TYPEWRITER,
                name = "Investigative Ribbon",
                subtitle = "Documentary mono tape + cursor",
                primaryFontId = CaptionFont.ID_JETBRAINS_MONO,
                secondaryFontId = CaptionFont.ID_JETBRAINS_MONO,
                baseTextColorArgb = 0xFFF5EFE4.toInt(),
                activeWordColorArgb = 0xFFFBBF24.toInt(),
                plateColorArgb = 0xE611141C.toInt(),
                accentPillColorArgb = 0xFFD97706.toInt(),
                borderColorArgb = 0x66F59E0B.toInt(),
                shadowColorArgb = 0xAA000000.toInt(),
                defaultAnimation = AnimationStyle.TYPEWRITER,
                defaultVerticalPosition = 0.76f,
                defaultBaseFontSizeSp = 22f,
                uppercase = false,
                isBoldDefault = false,
                maxWordsPerLine = 5,
                previewSwatches = listOf(0xFF11141C.toInt(), 0xFFF5EFE4.toInt(), 0xFFD97706.toInt()),
            ),
            CaptionPreset(
                id = CaptionPresetId.FROSTED_GLASS_HINDI,
                name = "Frosted Glass Hindi",
                subtitle = "Devanagari matra-safe frosted pill",
                primaryFontId = CaptionFont.ID_NOTO_DEVANAGARI,
                secondaryFontId = CaptionFont.ID_NOTO_DEVANAGARI,
                baseTextColorArgb = 0xFFF7F4EE.toInt(),
                activeWordColorArgb = 0xFFFBBF24.toInt(),
                plateColorArgb = 0xB8181E2B.toInt(),
                accentPillColorArgb = 0x4DF59E0B.toInt(),
                borderColorArgb = 0x4DF5F2EB.toInt(),
                shadowColorArgb = 0xA607090D.toInt(),
                defaultAnimation = AnimationStyle.KARAOKE_SLIDE,
                defaultVerticalPosition = 0.74f,
                defaultBaseFontSizeSp = 27f,
                uppercase = false,
                isBoldDefault = true,
                maxWordsPerLine = 4,
                devanagariExtraPadding = true,
                previewSwatches = listOf(0xFF181E2B.toInt(), 0xFFF7F4EE.toInt(), 0xFFFBBF24.toInt()),
            ),
            CaptionPreset(
                id = CaptionPresetId.CINEMA_LOWER_THIRD,
                name = "Cinema Lower-Third",
                subtitle = "Film subtitle bar + amber rule",
                primaryFontId = CaptionFont.ID_CINZEL,
                secondaryFontId = CaptionFont.ID_INTER,
                baseTextColorArgb = 0xFFF0ECE3.toInt(),
                activeWordColorArgb = 0xFFE8C87E.toInt(),
                plateColorArgb = 0xCC0A0D12.toInt(),
                accentPillColorArgb = 0xFFF59E0B.toInt(),
                borderColorArgb = 0x33F5F2EB.toInt(),
                shadowColorArgb = 0xCC000000.toInt(),
                defaultAnimation = AnimationStyle.FADE_RISE,
                defaultVerticalPosition = 0.83f,
                defaultBaseFontSizeSp = 23f,
                uppercase = false,
                isBoldDefault = false,
                maxWordsPerLine = 6,
                previewSwatches = listOf(0xFF0A0D12.toInt(), 0xFFF0ECE3.toInt(), 0xFFE8C87E.toInt()),
            ),
        )

        fun byId(id: CaptionPresetId): CaptionPreset =
            all.firstOrNull { it.id == id } ?: all.first()
    }
}

enum class SafeZoneMode(val label: String) {
    NONE("Off"),
    INSTAGRAM_REELS("Reels"),
    YOUTUBE_SHORTS("Shorts"),
}

enum class StageAspectMode(val label: String, val ratio: Float) {
    REELS_9_16("9:16", 9f / 16f),
    WIDE_16_9("16:9", 16f / 9f),
}

data class CaptionLayoutConfig(
    val presetId: CaptionPresetId = CaptionPresetId.FROSTED_GLASS_HINDI,
    val animationStyle: AnimationStyle = AnimationStyle.KARAOKE_SLIDE,
    val verticalPosition: Float = 0.74f,
    val baseFontSizeSp: Float = 27f,
    val maxWordsPerLine: Int = 4,
)
