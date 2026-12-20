package io.github.arrdock.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ObsidianTokens {
    // Core Obsidian surfaces
    val Background = Color(0xFF07090F)
    val Surface = Color(0xFF0D111A)
    val CardSurface = Color(0xCC101521) // ~80% frosted obsidian
    val CardSurfaceSolid = Color(0xFF101521)
    val CardSurfaceElevated = Color(0xE0151C2C)
    val CardBorder = Color(0xFF1E2638)
    val CardBorderHighlight = Color(0xFF2B3752)

    // Accents (NodeVigil-inspired)
    val Cyan = Color(0xFF22D3EE)
    val CyanDim = Color(0x2622D3EE)
    val Emerald = Color(0xFF10B981)
    val EmeraldDim = Color(0x2610B981)
    val Amber = Color(0xFFF59E0B)
    val AmberDim = Color(0x26F59E0B)
    val Rose = Color(0xFFF43F5E)
    val RoseDim = Color(0x26F43F5E)
    val Violet = Color(0xFFA78BFA)
    val VioletDim = Color(0x26A78BFA)

    // Text hierarchy
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    // Layout
    val CardRadius = 20.dp
    val PillRadius = 12.dp
    val GridGap = 12.dp
    val ScreenPadding = 16.dp
}
