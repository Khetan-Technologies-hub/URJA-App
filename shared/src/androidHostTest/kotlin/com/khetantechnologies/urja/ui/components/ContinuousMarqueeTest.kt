package com.khetantechnologies.urja.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Home ticker (phone test): constant speed, no restart on updates, read once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContinuousMarqueeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun leftOf(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.x

    @Test
    fun scrollsAtAConstantSpeedAndAnUpdateDoesNotRestartIt() {
        var label by mutableStateOf("TIET 98-3 PEC")
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ContinuousMarquee(animate = true, modifier = Modifier.width(300.dp), velocity = 40.dp, gap = 400.dp) {
                Text(label)
            }
        }
        compose.mainClock.advanceTimeBy(100)
        val start = leftOf("TIET 98-3 PEC")
        compose.mainClock.advanceTimeBy(1_000)
        val afterOne = leftOf("TIET 98-3 PEC")
        compose.mainClock.advanceTimeBy(1_000)
        val afterTwo = leftOf("TIET 98-3 PEC")
        val density = compose.density.density
        // 40dp a second, the same in each second: constant speed, no easing.
        assertEquals(40f * density, start - afterOne, 2f * density)
        assertEquals(start - afterOne, afterOne - afterTwo, 1f * density)

        // A score update changes the text but keeps the position: no restart, no jump.
        label = "TIET 99-3 PEC"
        compose.mainClock.advanceTimeBy(16)
        val afterUpdate = leftOf("TIET 99-3 PEC")
        assertTrue("restarted after an update: $afterTwo -> $afterUpdate", afterUpdate <= afterTwo + 1f * density)
    }

    @Test
    fun screenReadersReadOneCopy() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ContinuousMarquee(animate = true, modifier = Modifier.width(600.dp), gap = 8.dp) { Text("Short") }
        }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(1, compose.onAllNodesWithText("Short").fetchSemanticsNodes().size)
    }

    @Test
    fun reducedMotionStandsStill() {
        compose.setContent {
            ContinuousMarquee(animate = false, modifier = Modifier.width(300.dp)) { Text("Still") }
        }
        val before = leftOf("Still")
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(before, leftOf("Still"), 0.5f)
    }
}
