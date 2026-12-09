package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A strip that scrolls its [content] left forever at a constant [velocity], looping seamlessly
 * (copies follow each other [gap] apart). The position is time-based and lives outside the
 * content, so a score update changes the text without restarting or jumping the strip. With
 * [animate] false (reduced motion) it stands still and can be scrolled by hand.
 *
 * Only the first copy is read by screen readers.
 */
@Composable
fun ContinuousMarquee(
    animate: Boolean,
    modifier: Modifier = Modifier,
    velocity: Dp = 36.dp,
    gap: Dp = 32.dp,
    content: @Composable () -> Unit,
) {
    if (!animate) {
        Row(modifier.horizontalScroll(rememberScrollState())) { content() }
        return
    }
    val density = LocalDensity.current
    val speedPxPerSecond = with(density) { velocity.toPx() }
    val gapPx = with(density) { gap.roundToPx() }
    var offsetPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speedPxPerSecond) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                // Frames only run while the screen is shown, so the strip simply pauses off screen.
                offsetPx += speedPxPerSecond * ((now - last) / 1_000_000_000f)
                last = now
            }
        }
    }
    SubcomposeLayout(modifier.clipToBounds()) { constraints ->
        val unbounded = Constraints(maxHeight = constraints.maxHeight)
        val first = subcompose(0) { Row { content() } }.map { it.measure(unbounded) }
        val width = first.maxOfOrNull { it.width } ?: 0
        val height = first.maxOfOrNull { it.height } ?: 0
        val cycle = width + gapPx
        val copies = if (cycle <= 0) 1 else constraints.maxWidth / cycle + 2
        val all = listOf(first) + (1 until copies).map { index ->
            subcompose(index) { Box(Modifier.clearAndSetSemantics {}) { Row { content() } } }.map { it.measure(unbounded) }
        }
        // Reading the offset here only re-places the copies each frame; nothing recomposes.
        val shift = if (cycle > 0) (offsetPx % cycle) else 0f
        layout(constraints.maxWidth, height) {
            all.forEachIndexed { index, placeables ->
                val x = (index * cycle - shift).roundToInt()
                placeables.forEach { it.placeRelative(x, 0) }
            }
        }
    }
}
