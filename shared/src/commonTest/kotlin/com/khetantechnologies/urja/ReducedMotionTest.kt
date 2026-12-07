package com.khetantechnologies.urja

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.ReducedMotion
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ticket #81: the reduce-motion flag in the store and in the UI. */
class ReducedMotionTest {

    @Test
    fun storeFlagIsOffByDefaultAndFollowsTheSystemSetting() {
        val store = UrjaAppStore()
        assertFalse(store.reducedMotionEnabled)

        store.setReducedMotion(true)
        assertTrue(store.reducedMotionEnabled)

        store.setReducedMotion(false)
        assertFalse(store.reducedMotionEnabled)
    }

    @Test
    fun compositionLocalDefaultsToFullMotion() = runTest {
        assertEquals(false, readInComposition { LocalReducedMotion.current })
    }

    @Test
    fun compositionLocalCarriesTheProvidedValue() = runTest {
        val seen = readInComposition {
            var value = false
            CompositionLocalProvider(LocalReducedMotion provides true) {
                value = LocalReducedMotion.current
            }
            value
        }
        assertEquals(true, seen)
    }

    @Test
    fun durationsAreUnchangedWithFullMotionAndInstantWithReducedMotion() {
        listOf(Motion.press, Motion.state, Motion.enter, Motion.exit).forEach { millis ->
            assertEquals(millis, ReducedMotion.duration(millis, reduced = false))
            assertEquals(0, ReducedMotion.duration(millis, reduced = true))
        }
    }

    @Test
    fun reducedMotionFadesAreAtMost150Milliseconds() {
        assertTrue(ReducedMotion.FADE_MILLIS <= 150)
        val transform = ReducedMotion.crossFade()
        // Only a fade: transitions compare by content, so any slide, scale or other duration
        // would make these unequal. The size doesn't animate either.
        assertEquals(fadeIn(tween(ReducedMotion.FADE_MILLIS)), transform.targetContentEnter)
        assertEquals(fadeOut(tween(ReducedMotion.FADE_MILLIS)), transform.initialContentExit)
        assertEquals(null, transform.sizeTransform)
    }

    /** Composes [read] once, with no UI, and returns what it produced. */
    private suspend fun <T> readInComposition(read: @Composable () -> T): T {
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(0L)
        }
        return withContext(clock) {
            val recomposer = Recomposer(coroutineContext)
            val composition = Composition(NoOpApplier(), recomposer)
            var result: Result<T>? = null
            try {
                composition.setContent { result = Result.success(read()) }
            } finally {
                composition.dispose()
                recomposer.cancel()
            }
            result!!.getOrThrow()
        }
    }

    private class NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
