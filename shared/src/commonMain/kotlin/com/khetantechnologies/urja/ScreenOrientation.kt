package com.khetantechnologies.urja

import androidx.compose.runtime.Composable

/**
 * Which way the app may face (#121).
 *
 * Phones stay in portrait: nobody uses the app sideways on a phone, and the phone layout isn't
 * built for landscape. Tablets turn freely (#120). The one exception is the full-screen live
 * stream, which is filmed in landscape and so opens in landscape on every device.
 */
enum class ScreenOrientation { Portrait, Landscape, Unlocked }

/** Below this smallest screen width (dp) a device counts as a phone; same 600 dp line as #120. */
const val PHONE_MAX_SMALLEST_WIDTH_DP = 600

/** The smallest width doesn't change on rotation, so a phone held sideways is still a phone. */
fun isPhoneSize(smallestWidthDp: Int): Boolean = smallestWidthDp < PHONE_MAX_SMALLEST_WIDTH_DP

fun screenOrientationFor(isPhone: Boolean, fullScreenStream: Boolean): ScreenOrientation = when {
    fullScreenStream -> ScreenOrientation.Landscape
    isPhone -> ScreenOrientation.Portrait
    else -> ScreenOrientation.Unlocked
}

/**
 * Turns the app to landscape and hides the system bars while [active]; on leaving, puts the
 * device's normal orientation back (portrait on a phone, free on a tablet).
 */
@Composable
expect fun FullScreenStreamEffect(active: Boolean)
