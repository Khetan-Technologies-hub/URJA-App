package com.khetantechnologies.urja

import androidx.compose.runtime.Composable

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * The phone's reduce-motion setting (#81): Android "Remove animations" (animator duration scale
 * 0), iOS "Reduce Motion". Read at launch and whenever the app returns to the foreground.
 */
expect fun isSystemReduceMotionEnabled(): Boolean
