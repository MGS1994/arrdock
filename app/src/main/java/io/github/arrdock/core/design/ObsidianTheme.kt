package io.github.arrdock.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.model.AccentTheme

val LocalOledPureBlack = compositionLocalOf { false }

private val ObsidianColorScheme = darkColorScheme(
    primary = ObsidianTokens.Cyan,
    onPrimary = ObsidianTokens.Background,
    secondary = ObsidianTokens.Emerald,
    onSecondary = ObsidianTokens.Background,
    tertiary = ObsidianTokens.Violet,
    background = ObsidianTokens.Background,
    onBackground = ObsidianTokens.TextPrimary,
    surface = ObsidianTokens.Surface,
    onSurface = ObsidianTokens.TextPrimary,
    surfaceVariant = ObsidianTokens.CardSurfaceSolid,
    onSurfaceVariant = ObsidianTokens.TextSecondary,
    error = ObsidianTokens.Rose,
    onError = ObsidianTokens.TextPrimary,
    outline = ObsidianTokens.CardBorder
)

private val ObsidianTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.7).sp,
        color = ObsidianTokens.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = ObsidianTokens.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = ObsidianTokens.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
        color = ObsidianTokens.TextSecondary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp,
        color = ObsidianTokens.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 15.sp,
        color = ObsidianTokens.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = ObsidianTokens.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = ObsidianTokens.TextMuted
    )
)

@Composable
fun ObsidianTheme(
    accent: AccentTheme = AccentTheme.CYAN,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = ObsidianColorScheme.copy(
        primary = Color(accent.colorHex),
        background = if (pureBlack) Color.Black else ObsidianTokens.Background,
        surface = if (pureBlack) Color(0xFF040406) else ObsidianTokens.Surface
    )
    CompositionLocalProvider(LocalOledPureBlack provides pureBlack) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ObsidianTypography,
            content = content
        )
    }
}
