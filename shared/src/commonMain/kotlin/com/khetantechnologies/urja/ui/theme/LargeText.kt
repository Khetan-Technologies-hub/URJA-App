package com.khetantechnologies.urja.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * Large text support (#84). The system text size reaches Compose as [Density.fontScale]:
 * Android's Font size setting, and iOS Dynamic Type on Compose Multiplatform.
 *
 * Text everywhere grows with it. The rule for layout is that boxes holding text use
 * `heightIn(min = …)`, never a fixed `height`, so they grow too.
 */
object LargeText {
    /**
     * The bottom-nav labels stop growing here. Five tabs on a 360dp phone leave about 56dp a
     * label, and "Schedule" at 2x needs about 85dp. Past this size a long press on a tab shows
     * its name full size instead, the way iOS tab bars do (Large Content Viewer).
     */
    const val NAV_LABEL_MAX_SCALE = 1.5f

    /** At or above this scale the long-press large label is offered. */
    const val LARGE_THRESHOLD = 1.3f
}

/** True when the user has asked for noticeably larger text. */
val Density.isLargeText: Boolean get() = fontScale >= LargeText.LARGE_THRESHOLD

/**
 * A size that grows with the user's text size, for boxes that must stay a fixed size (a card
 * in a horizontal rail whose content is laid out with weights). At normal text it is unchanged.
 * [maxScale] limits how far it grows, for widths that would otherwise leave the screen.
 */
@Composable
@ReadOnlyComposable
fun Dp.forText(maxScale: Float = Float.MAX_VALUE): Dp =
    this * LocalDensity.current.fontScale.coerceIn(1f, maxScale)

/** Runs [content] with the font scale held at no more than [max]. Layout density is unchanged. */
@Composable
fun CapFontScale(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, max),
            content = content,
        )
    }
}
