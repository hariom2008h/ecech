package com.esech.app.ui.theme

import androidx.compose.ui.graphics.Color

// 60% Obsidian Studio Surfaces
val ObsidianVoid = Color(0xFF090B0F)
val ObsidianSurface = Color(0xFF10131A)
val ObsidianElevated = Color(0xFF161B24)
val ObsidianCard = Color(0xFF1D2330)
val ObsidianOutline = Color(0xFF2B3345)
val ObsidianSubtle = Color(0xFF232A38)

// 30% Warm Parchment & Studio Neutrals
val StudioIvory = Color(0xFFF4F1EA)
val StudioMist = Color(0xFFA8B0C2)
val StudioMuted = Color(0xFF6B7489)

// 10% Cinema Amber Gold Accents
val AmberGold = Color(0xFFF59E0B)
val AmberWarm = Color(0xFFFBBF24)
val AmberDeep = Color(0xFFB45309)
val AmberContainer = Color(0xFF2E220D)
val AmberOnContainer = Color(0xFFFDE68A)

// Semantic Studio Feedback
val CinemaEmerald = Color(0xFF10B981)
val CinemaCoral = Color(0xFFEF4444)
val CinemaTerracotta = Color(0xFFC86D3B)

// Curated Cinema-Graded Caption Swatches (60-30-10 balanced, no harsh neon)
object CinemaSwatches {
    val textColors: List<Pair<String, Int>> = listOf(
        "Ivory" to 0xFFF5F2EB.toInt(),
        "Pure White" to 0xFFFFFFFF.toInt(),
        "Amber Gold" to 0xFFF5A623.toInt(),
        "Champagne" to 0xFFE8C87E.toInt(),
        "Terracotta" to 0xFFD97757.toInt(),
        "Warm Sand" to 0xFFD6C7AE.toInt(),
        "Sage Mist" to 0xFF9EC1A3.toInt(),
        "Steel Blue" to 0xFF8EAEC9.toInt(),
        "Cinema Rose" to 0xFFD4838F.toInt(),
        "Obsidian" to 0xFF10131A.toInt(),
    )

    val pillColors: List<Pair<String, Int>> = listOf(
        "None" to 0x00000000,
        "Burnt Amber" to 0xFFD97706.toInt(),
        "Smoked Glass" to 0xB8141923.toInt(),
        "Obsidian Ink" to 0xE60B0E14.toInt(),
        "Terracotta" to 0xFF9A3412.toInt(),
        "Deep Espresso" to 0xDD2A1E17.toInt(),
        "Forest Slate" to 0xDD1B312B.toInt(),
        "Editorial Cream" to 0xEBF3EDE2.toInt(),
        "Crimson Film" to 0xDD88242B.toInt(),
    )

    val glowColors: List<Pair<String, Int>> = listOf(
        "None" to 0x00000000,
        "Warm Shadow" to 0xCC06080C.toInt(),
        "Amber Halo" to 0xCCF59E0B.toInt(),
        "Champagne Glow" to 0xB3E8C87E.toInt(),
        "Soft Ivory" to 0x99F5F2EB.toInt(),
        "Copper Ember" to 0xCCB45309.toInt(),
    )
}
