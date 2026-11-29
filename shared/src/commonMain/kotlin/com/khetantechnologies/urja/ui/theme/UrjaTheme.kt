package com.khetantechnologies.urja.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.UrjaEra

/**
 * E0.3 — Era Design System tokens.
 * Shifts seamlessly from earthy traditional (AADI) -> royal heritage (VIRASAT)
 * -> broadcast stadium (UDAAN) -> dark futuristic cyber-gold (VIJAY).
 * All foreground/background pairs exceed WCAG AA contrast.
 */
@Immutable
data class EraTokens(
    val era: UrjaEra,
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val secondary: Color,
    val eraAnchorColor: Color,
    val onPrimary: Color,
    val onBackground: Color,
    val onSurfaceMuted: Color,
    val border: Color,
    val success: Color,
    val liveRed: Color,
    val warning: Color,
    val cardRadius: Dp,
    val displayFont: FontFamily,
)

private val AadiTokens = EraTokens(
    era = UrjaEra.AADI,
    background = Color(0xFF1A110C),
    backgroundAlt = Color(0xFF241710),
    surface = Color(0xFF2D1D14),
    surfaceElevated = Color(0xFF3A261B),
    primary = Color(0xFFEAB348),          // Sacred turmeric gold (high contrast on dark terracotta)
    secondary = Color(0xFFD96B32),        // Warm clay terracotta
    eraAnchorColor = Color(0xFFA4471F),   // Backlog era: aadi anchor
    onPrimary = Color(0xFF180F09),
    onBackground = Color(0xFFF8EEE0),
    onSurfaceMuted = Color(0xFFD4BEA7),
    border = Color(0xFF63422E),
    success = Color(0xFF6DD38C),
    liveRed = Color(0xFFFF5964),
    warning = Color(0xFFF5B041),
    cardRadius = 12.dp,
    displayFont = FontFamily.Serif,
)

private val VirasatTokens = EraTokens(
    era = UrjaEra.VIRASAT,
    background = Color(0xFF170D12),
    backgroundAlt = Color(0xFF22121A),
    surface = Color(0xFF2D1722),
    surfaceElevated = Color(0xFF3C1F2D),
    primary = Color(0xFFE0B052),          // Heritage antique brass
    secondary = Color(0xFFE05766),        // Royal sindoor crimson highlight
    eraAnchorColor = Color(0xFF7B1E2B),   // Backlog era: virasat anchor
    onPrimary = Color(0xFF1A0D12),
    onBackground = Color(0xFFFAF1E0),
    onSurfaceMuted = Color(0xFFD7BCC7),
    border = Color(0xFF6E3B4E),
    success = Color(0xFF64D8A0),
    liveRed = Color(0xFFFF5470),
    warning = Color(0xFFF4B942),
    cardRadius = 15.dp,
    displayFont = FontFamily.Serif,
)

private val UdaanTokens = EraTokens(
    era = UrjaEra.UDAAN,
    background = Color(0xFF081426),
    backgroundAlt = Color(0xFF0E1F3A),
    surface = Color(0xFF13284A),
    surfaceElevated = Color(0xFF1A3561),
    primary = Color(0xFF38BDF8),          // Stadium floodlight electric cyan
    secondary = Color(0xFFFF8833),        // Indian jersey energy saffron
    eraAnchorColor = Color(0xFF0F4C81),   // Backlog era: udaan anchor
    onPrimary = Color(0xFF061322),
    onBackground = Color(0xFFF3F8FF),
    onSurfaceMuted = Color(0xFFB4C8E4),
    border = Color(0xFF2B4E82),
    success = Color(0xFF34D399),
    liveRed = Color(0xFFFF385C),
    warning = Color(0xFFFFB020),
    cardRadius = 18.dp,
    displayFont = FontFamily.SansSerif,
)

private val VijayTokens = EraTokens(
    era = UrjaEra.VIJAY,
    background = Color(0xFF060711),
    backgroundAlt = Color(0xFF0D1024),
    surface = Color(0xFF121630),
    surfaceElevated = Color(0xFF1B2145),
    primary = Color(0xFFFF9B2E),          // Electric future saffron-gold
    secondary = Color(0xFF00F5A0),        // Cyber mint
    eraAnchorColor = Color(0xFFFF8A1F),   // Backlog era: vijay anchor
    onPrimary = Color(0xFF090A12),
    onBackground = Color(0xFFF5F8FF),
    onSurfaceMuted = Color(0xFFB3BDE0),
    border = Color(0xFF313B70),
    success = Color(0xFF00F5A0),
    liveRed = Color(0xFFFF3B6B),
    warning = Color(0xFFFFD60A),
    cardRadius = 22.dp,
    displayFont = FontFamily.SansSerif,
)

fun tokensForEra(era: UrjaEra): EraTokens = when (era) {
    UrjaEra.AADI -> AadiTokens
    UrjaEra.VIRASAT -> VirasatTokens
    UrjaEra.UDAAN -> UdaanTokens
    UrjaEra.VIJAY -> VijayTokens
}

val LocalEraTokens = staticCompositionLocalOf { AadiTokens }

@Composable
fun UrjaTheme(
    era: UrjaEra,
    content: @Composable () -> Unit,
) {
    val target = tokensForEra(era)
    val anim = tween<Color>(durationMillis = 420)

    val bg by animateColorAsState(target.background, anim, label = "urja_bg")
    val bgAlt by animateColorAsState(target.backgroundAlt, anim, label = "urja_bg_alt")
    val surface by animateColorAsState(target.surface, anim, label = "urja_surface")
    val surfaceEl by animateColorAsState(target.surfaceElevated, anim, label = "urja_surface_el")
    val primary by animateColorAsState(target.primary, anim, label = "urja_primary")
    val secondary by animateColorAsState(target.secondary, anim, label = "urja_secondary")
    val anchor by animateColorAsState(target.eraAnchorColor, anim, label = "urja_anchor")
    val onBg by animateColorAsState(target.onBackground, anim, label = "urja_on_bg")
    val onMuted by animateColorAsState(target.onSurfaceMuted, anim, label = "urja_on_muted")
    val border by animateColorAsState(target.border, anim, label = "urja_border")

    val resolved = target.copy(
        background = bg,
        backgroundAlt = bgAlt,
        surface = surface,
        surfaceElevated = surfaceEl,
        primary = primary,
        secondary = secondary,
        eraAnchorColor = anchor,
        onBackground = onBg,
        onSurfaceMuted = onMuted,
        border = border,
    )

    val colorScheme = darkColorScheme(
        primary = primary,
        onPrimary = target.onPrimary,
        secondary = secondary,
        onSecondary = target.onPrimary,
        tertiary = anchor,
        background = bg,
        onBackground = onBg,
        surface = surface,
        onSurface = onBg,
        surfaceVariant = surfaceEl,
        onSurfaceVariant = onMuted,
        outline = border,
        error = target.liveRed,
    )

    val display = target.displayFont
    val typography = Typography(
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.8.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 23.sp,
            lineHeight = 29.sp,
            letterSpacing = 0.4.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            lineHeight = 24.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.5.sp,
            lineHeight = 21.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 0.4.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
        ),
    )

    val shapes = Shapes(
        small = RoundedCornerShape(target.cardRadius * 0.6f),
        medium = RoundedCornerShape(target.cardRadius),
        large = RoundedCornerShape(target.cardRadius + 4.dp),
    )

    CompositionLocalProvider(LocalEraTokens provides resolved) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
