package com.khetantechnologies.urja.ui.components

import androidx.compose.runtime.Composable

/**
 * Sends the screen reader's focus back to the control that opened a sheet or popup (#83).
 *
 * [capture] runs as an overlay opens, while the screen under it is still in the accessibility
 * tree, and remembers the element the screen reader is on. [restore] runs after the overlay has
 * closed and moves the screen reader back to that element. Without it TalkBack lands on the
 * first element of the screen (the logo), and the user has to find their place again.
 */
interface AccessibilityFocusReturn {
    fun capture()
    fun restore()
}

/** Android drives TalkBack's focus directly; on iOS this does nothing yet (see the actual). */
@Composable
expect fun rememberAccessibilityFocusReturn(): AccessibilityFocusReturn
