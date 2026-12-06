package com.khetantechnologies.urja.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.khetantechnologies.urja.model.UrjaEra
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * WCAG 2.2 AA contrast for every foreground-on-background pair the paper theme uses (#82).
 *
 * The catalogue below is the source of truth: add a row whenever a new token pair reaches the
 * screen. Thresholds follow SC 1.4.3 / 1.4.11:
 * - [Use.Text] — normal text (under 24 sp regular / 18.66 sp bold): 4.5:1
 * - [Use.NonText] — icons that carry meaning, input and checkbox borders: 3:1 (large text
 *   would also use 3:1; add a LargeText use if a pair ever needs it)
 * - [Use.Exempt] — disabled text or purely decorative marks; kept for the record, never asserted.
 */
class ThemeContrastTest {

    private enum class Use(val minRatio: Double) {
        Text(4.5),
        NonText(3.0),
        Exempt(1.0),
    }

    private data class ContrastPair(
        val name: String,
        val foreground: Color,
        val background: Color,
        val use: Use,
    )

    /** Paper backgrounds that text sits on directly. The white input fill is checked separately. */
    private val paperBackgrounds = listOf(
        "page" to Paper.page,
        "nav" to Paper.nav,
        "card" to Paper.card,
    )

    private fun onPaper(name: String, fg: Color, use: Use) =
        paperBackgrounds.map { (bgName, bg) -> ContrastPair("$name on $bgName", fg, bg, use) }

    private val pairs: List<ContrastPair> = buildList {
        // Text tokens on paper.
        addAll(onPaper("ink", Paper.ink, Use.Text))
        addAll(onPaper("body", Paper.body, Use.Text))
        addAll(onPaper("bodyDeep", Paper.bodyDeep, Use.Text))
        addAll(onPaper("goldInk", Paper.goldInk, Use.Text))
        addAll(onPaper("mutedInk", Paper.mutedInk, Use.Text))
        addAll(onPaper("successInk", Paper.successInk, Use.Text))
        // Error messages (sign-in, profile setup) and the "LIVE" status eyebrow.
        addAll(onPaper("live", Paper.live, Use.Text))
        // "FEST IS LIVE" (Home countdown) sits on liveTint over the page gradient; check both
        // ends of the gradient (page at the top, nav-coloured at the bottom).
        add(ContrastPair("live on liveTint over page", Paper.live, Paper.liveTint.compositeOver(Paper.page), Use.Text))
        add(ContrastPair("live on liveTint over nav", Paper.live, Paper.liveTint.compositeOver(Paper.nav), Use.Text))

        // Labels on filled plates and badges.
        add(ContrastPair("white on live (LIVE badge)", Paper.white, Paper.live, Use.Text))
        add(ContrastPair("white on success (pills)", Paper.white, Paper.success, Use.Text))
        add(ContrastPair("page on dark (hero plates)", Paper.page, Paper.dark, Use.Text))
        add(ContrastPair("muted on dark (hero meta)", Paper.muted, Paper.dark, Use.Text))
        add(ContrastPair("muted on darkRaised (trailing team, ticker)", Paper.muted, Paper.darkRaised, Use.Text))
        add(ContrastPair("page on darkRaised", Paper.page, Paper.darkRaised, Use.Text))
        add(ContrastPair("ink on gold (leading team chip)", Paper.ink, Paper.gold, Use.Text))

        // Non-text UI that identifies a control or state.
        add(ContrastPair("ruleStrong on white (input border)", Paper.ruleStrong, Paper.white, Use.NonText))
        // Text fields: typed value and placeholder hint sit on a white fill (profile setup).
        add(ContrastPair("ink on white (input value)", Paper.ink, Paper.white, Use.Text))
        add(ContrastPair("mutedInk on white (input hint)", Paper.mutedInk, Paper.white, Use.Text))
        addAll(onPaper("ruleStrong (checkbox, outline control border)", Paper.ruleStrong, Use.NonText))
        addAll(onPaper("goldInk (loading spinner)", Paper.goldInk, Use.NonText))

        // Exempt: kept so a reviewer sees they were considered.
        addAll(onPaper("disabledText (WCAG exempts inactive UI)", Paper.disabledText, Use.Exempt))
        addAll(onPaper("gold (decorative hairlines, corner brackets)", Paper.gold, Use.Exempt))
        addAll(onPaper("border (decorative divider)", Paper.border, Use.Exempt))
        add(ContrastPair("gold on dark (decorative trophy, no description)", Paper.gold, Paper.dark, Use.Exempt))

        // Every era: accent ink on paper, label on its own fill, fill as a badge on paper.
        UrjaEra.entries.forEach { era ->
            val accent = accentFor(era)
            addAll(onPaper("${era.name} ink", accent.ink, Use.Text))
            add(ContrastPair("${era.name} onFill on fill", accent.onFill, accent.fill, Use.Text))
            addAll(onPaper("${era.name} fill (badge shape)", accent.fill, Use.NonText))
        }
    }

    @Test
    fun ratioMatchesKnownWcagValues() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Paper.card, Paper.card), 0.0001)
        // Symmetric: order of the two colours doesn't matter.
        assertEquals(contrastRatio(Paper.ink, Paper.page), contrastRatio(Paper.page, Paper.ink), 0.0001)
        // #767676 on white is the classic "just passes AA" grey (4.54:1).
        assertEquals(4.54, contrastRatio(Color(0xFF767676), Color.White), 0.01)
    }

    @Test
    fun everyThemePairMeetsWcagAa() {
        val failures = pairs
            .filter { it.use != Use.Exempt }
            .map { it to contrastRatio(it.foreground, it.background) }
            .filter { (pair, ratio) -> ratio < pair.use.minRatio }
        if (failures.isNotEmpty()) {
            fail(
                "Pairs below WCAG AA:\n" + failures.joinToString("\n") { (pair, ratio) ->
                    "  ${pair.name}: ${ratio.format()}:1 (needs ${pair.use.minRatio}:1 for ${pair.use})"
                },
            )
        }
    }

    @Test
    fun catalogueCoversEveryEra() {
        UrjaEra.entries.forEach { era ->
            assertTrue(pairs.any { it.name.startsWith(era.name) }, "No contrast pair for $era")
        }
    }

    private fun Double.format(): String = ((this * 100).toInt() / 100.0).toString()
}

/** WCAG 2.x relative luminance of an opaque sRGB colour. */
private fun relativeLuminance(color: Color): Double {
    fun channel(c: Float): Double {
        val v = c.toDouble()
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

/** WCAG contrast ratio, 1.0 (identical) to 21.0 (black on white). */
private fun contrastRatio(a: Color, b: Color): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}
