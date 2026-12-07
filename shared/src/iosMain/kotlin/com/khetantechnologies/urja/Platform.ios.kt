package com.khetantechnologies.urja

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIDevice

class IOSPlatform : Platform {
    override val name: String =
        UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS uses in-app back navigation bars / edge swipe; no hardware back button.
}

actual fun isSystemReduceMotionEnabled(): Boolean = UIAccessibilityIsReduceMotionEnabled()
