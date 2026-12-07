package com.khetantechnologies.urja.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/**
 * True when the phone's reduce-motion setting is on (Android "Remove animations", iOS "Reduce
 * Motion"), ticket #81. `UrjaTheme` provides it from `UrjaAppStore.reducedMotionEnabled`.
 *
 * When true, nothing may move, scale, rotate or loop: transitions become a fade of at most
 * [ReducedMotion.FADE_MILLIS], and meaningful feedback changes by fading or instantly.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Motion values to use when [LocalReducedMotion] is on. */
object ReducedMotion {
    /** The longest fade allowed under reduced motion. */
    const val FADE_MILLIS = 150

    /** [millis] normally; 0 (an instant change) under reduced motion. */
    fun duration(millis: Int, reduced: Boolean): Int = if (reduced) 0 else millis

    val fadeIn: EnterTransition = fadeIn(tween(FADE_MILLIS))
    val fadeOut: ExitTransition = fadeOut(tween(FADE_MILLIS))

    /** Screen, tab and sheet changes under reduced motion: a short cross-fade, no size change. */
    fun crossFade(): ContentTransform = ContentTransform(fadeIn, fadeOut, sizeTransform = null)
}

/**
 * Tap feedback under reduced motion: a quick tint over the pressed element instead of Material's
 * ripple, which grows outward from the finger.
 */
internal object FadeTintIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FadeTintNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = 0x5EED
}

private class FadeTintNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val tint = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var presses = 0
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses++
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses = (presses - 1).coerceAtLeast(0)
                    else -> return@collect
                }
                val target = if (presses > 0) 1f else 0f
                launch { tint.animateTo(target, tween(Motion.press)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val amount = tint.value
        if (amount > 0f) drawRect(Paper.ink.copy(alpha = 0.12f * amount))
    }
}
