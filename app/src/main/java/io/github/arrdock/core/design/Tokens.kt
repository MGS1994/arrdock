package io.github.arrdock.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ObsidianTokens {
    // B2 — Tonal Cinema Hybrid: calm matte slate surfaces, zero neon wireframes
    val Background = Color(0xFF0B0D11)
    val Surface = Color(0xFF14171E)
    val CardSurface = Color(0xF0161A22)
    val CardSurfaceSolid = Color(0xFF161A22)
    val CardSurfaceElevated = Color(0xFF1C212B)
    val TealSurface = Color(0xFF142024)
    val CardBorder = Color(0x12FFFFFF) // ultra-subtle 7% neutral hairline
    val CardBorderHighlight = Color(0x24FFFFFF)
    val TopEdgeSheen = Color(0x14FFFFFF)

    // Soft modern desaturated accents
    val Cyan = Color(0xFF7DD3FC)
    val CyanBright = Color(0xFF67E8F9)
    val CyanDim = Color(0x227DD3FC)
    val Emerald = Color(0xFF7EE2B8)
    val EmeraldDim = Color(0x227EE2B8)
    val Amber = Color(0xFFFCD34D)
    val AmberDim = Color(0x22FCD34D)
    val Rose = Color(0xFFFDA4AF)
    val RoseDim = Color(0x22FDA4AF)
    val Violet = Color(0xFFC4B5FD)
    val VioletDim = Color(0x22C4B5FD)

    // Active dock & pill contrast tokens
    val DockSurface = Color(0xD91A1E26)
    val ActivePillSurface = Color(0xFFE9EEF2)
    val ActivePillContent = Color(0xFF0B0D11)
    val MintPillBg = Color(0xFFD1FAE5)
    val MintPillFg = Color(0xFF0B2A20)

    // Text hierarchy
    val TextPrimary = Color(0xFFF4F6F9)
    val TextSecondary = Color(0xFF9EA6B3)
    val TextMuted = Color(0xFF6E7685)

    // Layout geometry
    val CardRadius = 24.dp
    val PillRadius = 16.dp
    val GridGap = 12.dp
    val ScreenPadding = 16.dp
}
