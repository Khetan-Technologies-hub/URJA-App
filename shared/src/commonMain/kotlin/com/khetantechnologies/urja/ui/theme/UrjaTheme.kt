package com.khetantechnologies.urja.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.UrjaEra
import org.jetbrains.compose.resources.Font
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.cinzel_bold
import urjaapp.shared.generated.resources.jakarta_bold
import urjaapp.shared.generated.resources.jakarta_medium
import urjaapp.shared.generated.resources.jetbrains_bold
import urjaapp.shared.generated.resources.jetbrains_semibold

/**
 * URJA'27 paper skin (Figma: `1. Home — Arena Hub` … `5. Profile & 4-Era Passport`).
 *
 * One substrate for the whole app — warm paper, gold hairlines, no shadows — with the era
 * carried purely as an accent: badge fill, stamp colour and crest. Values are read straight
 * out of the design file, so nothing here is invented.
 */
object Paper {
    /** Page stock — warm cream paper (light theme). */
    val page = Color(0xFFF8F5EE)

    /** Subtle vertical gradient used for page backgrounds. */
    val pageGradient = Brush.verticalGradient(
        listOf(Color(0xFFF8F5EE), Color(0xFFF3EDE0)),
    )

    /** Parchment cards on the light canvas. */
    val card = Color(0xFFECE4D2)

    /** Bottom navigation / header tint. */
    val nav = Color(0xFFF3EDE0)

    val white = Color(0xFFFFFFFF)

    /** Titles on paper. */
    val ink = Color(0xFF3D3528)

    /** Body copy. */
    val body = Color(0xFF6A5E50)

    /** Secondary copy inside cards. */
    val bodyDeep = Color(0xFF544838)

    /** Long-play meta on a dark (brick) plate — light warm. */
    val muted = Color(0xFFF0DED2)

    /**
     * Hairline / accent — saffron, from the logo's flame. Fill and decoration only: never text on
     * paper (2.4:1) — use [goldInk]. [ink] on gold is AA (4.5:1), so a label may sit on a gold fill.
     * Lifted from `#D48838` for that (#82).
     */
    val gold = Color(0xFFD79044)

    /** Accent text on paper — brick red (text-safe). */
    val goldInk = Color(0xFF9A4520)

    /** Hero, stream and rank plates — brick red. */
    val dark = Color(0xFF7A4A35)

    /** Chips sitting on a dark (brick) plate. Darkened from `#8A5A45` so [muted] on it is AA (#82). */
    val darkRaised = Color(0xFF845540)

    /** Warm divider on paper. */
    val border = Color(0xFFE3D8C6)

    /**
     * Text-safe secondary ink on paper: ≥ 4.5:1 on [page], [nav] and [card] (WCAG AA).
     * Darkened from `#887C6C`, which failed on every paper background (#82).
     */
    val mutedInk = Color(0xFF6E6457)

    /**
     * Heavier rule — table rules, active underline, input, checkbox and outline-button borders.
     * Non-text, but it identifies controls, so it keeps ≥ 3:1 on paper and white (WCAG 1.4.11).
     * Darkened from `#A0927C` (#82).
     */
    val ruleStrong = Color(0xFF8E7F66)

    /** Divider inside a [dark] (brick) plate. */
    val scoreboardRule = Color(0xFF6A3A28)

    /** Pressed-state wash over any surface. */
    val press = ink.copy(alpha = 0.08f)

    /**
     * Disabled label. Deliberately below 4.5:1 (about 3.1–3.6:1 on paper): WCAG 1.4.3 exempts text
     * in inactive controls, and the low contrast is what signals "disabled". Never use for live text.
     */
    val disabledText = Color(0xFF8C7E6E)

    /**
     * Live dot, live plates, error messages. AA as text on paper (also on [liveTint]) and
     * under white labels. Darkened from `#DC4040`, which failed all of those (#82).
     */
    val live = Color(0xFFBE1E1E)

    /** Wash behind [live] text (the Home "FEST IS LIVE" strip). Light enough to keep that text AA. */
    val liveTint = live.copy(alpha = 0.08f)
    val success = Color(0xFF15803D)
    val successInk = Color(0xFF166534)
    val disabled = Color(0xFFEFEAE2)

    /**
     * @deprecated the selected state is a 2dp [ink] border from PR 2 on; kept so the screens
     * that still read it compile until then.
     */
    @Deprecated("Selection is an ink border from PR 2; do not use in new code.")
    val activeTint = Color(0xFFFFEED8)
}

/**
 * The era, as an accent only — the file never changes the substrate per era.
 *
 * Each accent carries three values so a fill, a label on that fill and a label on paper can
 * never be mixed up: [fill] for plates and badges, [onFill] for text sitting on [fill], and
 * [ink] for text sitting on the [Paper.page] substrate.
 *
 * Fills come from `docs/BACKLOG.md` so the four chapters stay distinguishable: VIRASAT is no
 * longer identical to [Paper.goldInk] and VIJAY is no longer identical to [Paper.successInk].
 */
@Immutable
data class EraAccent(
    val era: UrjaEra,
    val fill: Color,
    /** Text on [fill]: white for the three dark accents, ink once VIJAY becomes `#FF8A1F`. */
    val onFill: Color,
    /** Text on paper, e.g. a chapter heading. */
    val ink: Color,
)

val AadiAccent = EraAccent(UrjaEra.AADI, Color(0xFF8A3A18), Paper.white, Color(0xFF8A3A18))
val VirasatAccent = EraAccent(UrjaEra.VIRASAT, Color(0xFF7B1E2B), Paper.white, Color(0xFF7B1E2B))
val UdaanAccent = EraAccent(UrjaEra.UDAAN, Color(0xFF0F4C81), Paper.white, Color(0xFF0F4C81))

/**
 * VIJAY is the final chapter ("The Future"): the coolest, most modern accent of the four so the
 * era rail reads traditional -> modern left to right. Steel blue `#4A6FA5` (white on it = 5.1:1)
 * keeps AA on the fill; `ink` is the darker text variant for paper. Don't use `fill` as text on
 * [Paper.card] (4.0:1) — use `ink`.
 */
val VijayAccent = EraAccent(UrjaEra.VIJAY, Color(0xFF4A6FA5), Paper.white, Color(0xFF2E4A6B))

fun accentFor(era: UrjaEra): EraAccent = when (era) {
    UrjaEra.AADI -> AadiAccent
    UrjaEra.VIRASAT -> VirasatAccent
    UrjaEra.UDAAN -> UdaanAccent
    UrjaEra.VIJAY -> VijayAccent
}

/**
 * How "traditional" vs "modern" an era reads. Drives ornament, typography and border treatment so
 * the four chapters progress from ornate/traditional (AADI) to clean/modern (VIJAY).
 */
enum class EraStyle { Traditional, Heritage, Transitional, Modern }

fun eraStyle(era: UrjaEra): EraStyle = when (era) {
    UrjaEra.AADI -> EraStyle.Traditional
    UrjaEra.VIRASAT -> EraStyle.Heritage
    UrjaEra.UDAAN -> EraStyle.Transitional
    UrjaEra.VIJAY -> EraStyle.Modern
}

/** `Aadi`, `Virasat` — the spoken form used in hero copy. */
fun eraTitle(era: UrjaEra): String =
    era.title.lowercase().replaceFirstChar { it.uppercase() }

/** `ERA 2 • VIRASAT` — badge copy used on cards and stamps. */
fun eraBadge(era: UrjaEra): String = "ERA ${era.chapterNumber} • ${era.title}"

/** `ERA 2: VIRASAT` — the header chip abbreviates differently. */
fun eraChip(era: UrjaEra): String = "ERA ${era.chapterNumber}: ${era.title}"

/** `The Origin • 8 Matches` under each era card, counted from the loaded fixtures. */
fun eraSummary(era: UrjaEra, matchCount: Int): String {
    val tagline = when (era) {
        UrjaEra.AADI -> "The Origin"
        UrjaEra.VIRASAT -> "The Legacy"
        UrjaEra.UDAAN -> "Transformation"
        UrjaEra.VIJAY -> "The Future"
    }
    return "$tagline • $matchCount ${if (matchCount == 1) "Match" else "Matches"}"
}

@Immutable
data class PaperType(
    /** Cinzel 40/46 — monograms and the boot plate. */
    val display: TextStyle,
    val ui: FontFamily,
    val mono: FontFamily,
    /** Cinzel 24/30 — screen titles. */
    val h1: TextStyle,
    /** Cinzel 18/24 — section titles, match names in dark plates. */
    val h2: TextStyle,
    /** Cinzel 28/34 — the collectible ticket title. */
    val ticketTitle: TextStyle,
    /** Plus Jakarta 16/22 bold — card headlines. */
    val title: TextStyle,
    /** Plus Jakarta 14/20 medium — list rows. */
    val rowTitle: TextStyle,
    /** Plus Jakarta 14/20 medium — body copy inside notification cards. */
    val bodyText: TextStyle,
    /** Plus Jakarta 12/17 medium — venue, round, meta. */
    val meta: TextStyle,
    /** Plus Jakarta 11/14 bold +0.5 — the workhorse label. */
    val label: TextStyle,
    /** Plus Jakarta 13/18 bold +0.2 — button copy. */
    val button: TextStyle,
    /** JetBrains Mono 22/26 bold — coin totals and big scores. */
    val monoBig: TextStyle,
    /** JetBrains Mono 15/20 bold — prices and deltas. */
    val monoValue: TextStyle,
    /** JetBrains Mono 12/16 semibold — codes, times, telemetry. */
    val monoCode: TextStyle,
    /** Plus Jakarta 10/12 bold +1.2, uppercased at the call site — the programme eyebrow. */
    val eyebrow: TextStyle,
    /** JetBrains Mono 34/36 bold −0.8 — the scoreboard digit. */
    val score: TextStyle,
)

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    spacing: Float = 0f,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.sp,
)

@Composable
private fun rememberPaperType(): PaperType {
    val displayFamily = FontFamily(Font(Res.font.cinzel_bold, FontWeight.Bold))
    val ui = FontFamily(
        Font(Res.font.jakarta_medium, FontWeight.Medium),
        Font(Res.font.jakarta_bold, FontWeight.Bold),
    )
    val mono = FontFamily(
        Font(Res.font.jetbrains_semibold, FontWeight.SemiBold),
        Font(Res.font.jetbrains_bold, FontWeight.Bold),
    )
    return PaperType(
        display = style(displayFamily, FontWeight.Bold, 40, 44, 0.8f),
        ui = ui,
        mono = mono,
        h1 = style(displayFamily, FontWeight.Bold, 24, 28, 0.1f),
        h2 = style(displayFamily, FontWeight.Bold, 18, 22, 0.1f),
        ticketTitle = style(displayFamily, FontWeight.Bold, 28, 32, 0.5f),
        title = style(ui, FontWeight.Bold, 16, 21),
        rowTitle = style(ui, FontWeight.Medium, 14, 19),
        bodyText = style(ui, FontWeight.Medium, 14, 20),
        meta = style(ui, FontWeight.Medium, 12, 16),
        label = style(ui, FontWeight.Bold, 11, 14, 0.6f),
        button = style(ui, FontWeight.Bold, 13, 16, 0.2f),
        monoBig = style(mono, FontWeight.Bold, 22, 26, -0.5f),
        monoValue = style(mono, FontWeight.Bold, 15, 20),
        monoCode = style(mono, FontWeight.SemiBold, 12, 16),
        eyebrow = style(ui, FontWeight.Bold, 10, 12, 1.2f),
        score = style(mono, FontWeight.Bold, 34, 36, -0.8f),
    )
}

/** 4pt base, 8pt rhythm. Replace the ad-hoc 13/17/9/5 padding literals with these. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val card = md
    val row = sm
    val section = lg
}

/** Shape roles: editorial blocks square, controls 8, plates 12, status pills only. */
object Radius {
    val control = 8.dp
    val plate = 12.dp
    val sheet = 16.dp
    val pill = 9999.dp
}

/** One duration + easing set for the whole app. */
object Motion {
    const val press = 90
    const val state = 180
    const val enter = 260
    const val exit = 180

    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val leaving = CubicBezierEasing(0.4f, 0f, 1f, 1f)
}

val LocalPaperType = staticCompositionLocalOf<PaperType> {
    error("UrjaTheme must wrap the UI before PaperType is read")
}

val LocalEraAccent = staticCompositionLocalOf { AadiAccent }

/** Era for the current screen, used by badges that sit inside shared cards. */
val LocalEra = staticCompositionLocalOf { UrjaEra.AADI }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun UrjaTheme(
    era: UrjaEra,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val type = rememberPaperType()
    val accent = accentFor(era)
    val scheme = lightColorScheme(
        primary = Paper.gold,
        onPrimary = Paper.ink,
        secondary = Paper.goldInk,
        onSecondary = Paper.page,
        tertiary = accent.fill,
        background = Paper.page,
        onBackground = Paper.ink,
        surface = Paper.card,
        onSurface = Paper.ink,
        surfaceVariant = Paper.nav,
        onSurfaceVariant = Paper.body,
        outline = Paper.border,
        error = Paper.live,
    )
    CompositionLocalProvider(
        LocalPaperType provides type,
        LocalEraAccent provides accent,
        LocalEra provides era,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography.copy(
                titleLarge = type.h1,
                titleMedium = type.title,
                bodyLarge = type.bodyText,
                bodyMedium = type.meta,
                labelLarge = type.button,
                labelMedium = type.eyebrow,
                labelSmall = type.label,
            ),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(Radius.control),
                small = RoundedCornerShape(Radius.control),
                medium = RoundedCornerShape(Radius.plate),
                large = RoundedCornerShape(Radius.sheet),
                extraLarge = RoundedCornerShape(Radius.plate),
            ),
        ) {
            if (reducedMotion) {
                // The ripple grows outward from the finger; under reduced motion a tint fades in.
                CompositionLocalProvider(
                    LocalIndication provides FadeTintIndication,
                    LocalRippleConfiguration provides null,
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}
