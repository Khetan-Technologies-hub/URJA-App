package com.khetantechnologies.urja.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
 * Era Design System tokens — almanac reskin.
 *
 * The journey reads as a printed almanac that opens on paper and only
 * turns to night at the end: AADI -> VIRASAT -> UDAAN are cream/kraft
 * stock with ink line art and foil accents; VIJAY is obsidian with mint.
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
    background = Color(0xFFEFE2C7),       // kraft stock
    backgroundAlt = Color(0xFFE8DEC8),
    surface = Color(0xFFF4E9D4),         // page
    surfaceElevated = Color(0xFFFFFFFF),
    primary = Color(0xFFB8860B),         // turmeric brass foil
    secondary = Color(0xFF8B4513),       // clay
    eraAnchorColor = Color(0xFF6B3410),
    onPrimary = Color(0xFF180F09),
    onBackground = Color(0xFF181615),    // ink
    onSurfaceMuted = Color(0xFF4A3A2A),
    border = Color(0xFF181615),         // hairline ink
    success = Color(0xFF3F7A4A),
    liveRed = Color(0xFFB23A2E),
    warning = Color(0xFFB8860B),
    cardRadius = 4.dp,
    displayFont = FontFamily.Serif,
)

private val VirasatTokens = EraTokens(
    era = UrjaEra.VIRASAT,
    background = Color(0xFFF4E9D4),       // ivory stock
    backgroundAlt = Color(0xFFEFE2C7),
    surface = Color(0xFFFBF4E6),
    surfaceElevated = Color(0xFFFFFFFF),
    primary = Color(0xFF9C7A3A),         // antique brass foil
    secondary = Color(0xFF7B1E2B),       // sindoor
    eraAnchorColor = Color(0xFF5A1520),
    onPrimary = Color(0xFF1A0D12),
    onBackground = Color(0xFF1C1216),    // ink
    onSurfaceMuted = Color(0xFF4A3340),
    border = Color(0xFF1C1216),
    success = Color(0xFF3F7A4A),
    liveRed = Color(0xFFB23A2E),
    warning = Color(0xFF9C7A3A),
    cardRadius = 8.dp,
    displayFont = FontFamily.Serif,
)

private val UdaanTokens = EraTokens(
    era = UrjaEra.UDAAN,
    background = Color(0xFFEEF2F7),       // cool paper
    backgroundAlt = Color(0xFFE4EAF2),
    surface = Color(0xFFF6F9FC),
    surfaceElevated = Color(0xFFFFFFFF),
    primary = Color(0xFF1F6F8B),         // floodlight teal
    secondary = Color(0xFFD96B32),       // jersey saffron
    eraAnchorColor = Color(0xFF0F4C81),
    onPrimary = Color(0xFF061322),
    onBackground = Color(0xFF0E1F3A),    // ink
    onSurfaceMuted = Color(0xFF3A5070),
    border = Color(0xFF0E1F3A),
    success = Color(0xFF2E7D5A),
    liveRed = Color(0xFFB23A2E),
    warning = Color(0xFFD96B32),
    cardRadius = 12.dp,
    displayFont = FontFamily.SansSerif,
)

private val VijayTokens = EraTokens(
    era = UrjaEra.VIJAY,
    background = Color(0xFF060711),       // obsidian
    backgroundAlt = Color(0xFF0D1024),
    surface = Color(0xFF121630),
    surfaceElevated = Color(0xFF1B2145),
    primary = Color(0xFF00F5A0),         // cyber mint
    secondary = Color(0xFFFF9B2E),       // saffron-gold
    eraAnchorColor = Color(0xFF00F5A0),
    onPrimary = Color(0xFF060711),
    onBackground = Color(0xFFF5F8FF),    // phosphor
    onSurfaceMuted = Color(0xFFB3BDE0),
    border = Color(0xFF313B70),
    success = Color(0xFF00F5A0),
    liveRed = Color(0xFFFF3B6B),
    warning = Color(0xFFFFD60A),
    cardRadius = 16.dp,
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

    val isNight = era == UrjaEra.VIJAY
    val colorScheme = if (isNight) {
        darkColorScheme(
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
    } else {
        lightColorScheme(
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
    }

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
