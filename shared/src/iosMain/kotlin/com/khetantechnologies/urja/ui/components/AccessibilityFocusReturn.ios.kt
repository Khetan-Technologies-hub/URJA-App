package com.khetantechnologies.urja.ui.components

import androidx.compose.runtime.Composable

/**
 * Not built for iOS yet: Compose Multiplatform doesn't let shared code move VoiceOver's focus to
 * a given element. VoiceOver still lands inside the sheet on open and on the screen on close.
 */
@Composable
actual fun rememberAccessibilityFocusReturn(): AccessibilityFocusReturn = NoFocusReturn

private object NoFocusReturn : AccessibilityFocusReturn {
    override fun capture() = Unit
    override fun restore() = Unit
}
