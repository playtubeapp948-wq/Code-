package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand & Midnight Neon IDE Palette
val CyanNeon = Color(0xFF00E5FF)
val CyanSoft = Color(0xFF67E8F9)
val ElectricViolet = Color(0xFF9D4EDD)
val VioletGlow = Color(0xFFC084FC)
val EmeraldSuccess = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonError = Color(0xFFEF4444)

// Midnight Dark Surfaces
val ObsidianBg = Color(0xFF070A12)
val ObsidianSurface = Color(0xFF0E1322)
val ObsidianSurfaceHigh = Color(0xFF161D33)
val ObsidianBorder = Color(0xFF253052)
val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)

// Deep Purple IDE Surfaces
val DeepPurpleBg = Color(0xFF0C071A)
val DeepPurpleSurface = Color(0xFF160E2E)
val DeepPurpleSurfaceHigh = Color(0xFF211642)
val DeepPurpleBorder = Color(0xFF39286B)

// Clean Light Surfaces
val LightBg = Color(0xFFF4F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceHigh = Color(0xFFE9EEF7)
val LightBorder = Color(0xFFCBD5E1)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

data class SyntaxPalette(
    val background: Color,
    val gutterBackground: Color,
    val gutterText: Color,
    val defaultText: Color,
    val keyword: Color,
    val type: Color,
    val stringLiteral: Color,
    val comment: Color,
    val number: Color,
    val annotationOrTag: Color,
    val operator: Color,
    val currentLine: Color,
)

val MidnightNeonSyntax = SyntaxPalette(
    background = Color(0xFF090D18),
    gutterBackground = Color(0xFF0D1221),
    gutterText = Color(0xFF526082),
    defaultText = Color(0xFFE2E8F0),
    keyword = Color(0xFFC084FC),
    type = Color(0xFF38BDF8),
    stringLiteral = Color(0xFF34D399),
    comment = Color(0xFF64748B),
    number = Color(0xFFFBBF24),
    annotationOrTag = Color(0xFF00E5FF),
    operator = Color(0xFFF472B6),
    currentLine = Color(0xFF151E34),
)

val DraculaSyntax = SyntaxPalette(
    background = Color(0xFF1E1F29),
    gutterBackground = Color(0xFF232533),
    gutterText = Color(0xFF6272A4),
    defaultText = Color(0xFFF8F8F2),
    keyword = Color(0xFFFF79C6),
    type = Color(0xFF8BE9FD),
    stringLiteral = Color(0xFFF1FA8C),
    comment = Color(0xFF6272A4),
    number = Color(0xFFBD93F9),
    annotationOrTag = Color(0xFF50FA7B),
    operator = Color(0xFFFFB86C),
    currentLine = Color(0xFF2A2D3D),
)

val MonokaiSyntax = SyntaxPalette(
    background = Color(0xFF1A1B16),
    gutterBackground = Color(0xFF22231C),
    gutterText = Color(0xFF75715E),
    defaultText = Color(0xFFF8F8F2),
    keyword = Color(0xFFF92672),
    type = Color(0xFF66D9EF),
    stringLiteral = Color(0xFFE6DB74),
    comment = Color(0xFF75715E),
    number = Color(0xFFAE81FF),
    annotationOrTag = Color(0xFFA6E22E),
    operator = Color(0xFFFD971F),
    currentLine = Color(0xFF292A22),
)

val SolarizedLightSyntax = SyntaxPalette(
    background = Color(0xFFFDF6E3),
    gutterBackground = Color(0xFFF3EBD3),
    gutterText = Color(0xFF93A1A1),
    defaultText = Color(0xFF334155),
    keyword = Color(0xFF859900),
    type = Color(0xFF268BD2),
    stringLiteral = Color(0xFF2AA198),
    comment = Color(0xFF93A1A1),
    number = Color(0xFFD33682),
    annotationOrTag = Color(0xFFCB4B16),
    operator = Color(0xFF6C71C4),
    currentLine = Color(0xFFEEE8D5),
)
