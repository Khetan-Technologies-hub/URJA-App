package com.khetantechnologies.urja

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Applies the #121 orientation rule to this activity. `MainActivity` calls it before the first
 * frame, so a phone never draws a landscape layout.
 */
fun Activity.applyUrjaOrientation(fullScreenStream: Boolean = false) {
    val isPhone = isPhoneSize(resources.configuration.smallestScreenWidthDp)
    requestedOrientation = when (screenOrientationFor(isPhone, fullScreenStream)) {
        ScreenOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Either landscape side, whichever way the viewer turns the device.
        ScreenOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        // Follows the system setting, auto-rotate lock included.
        ScreenOrientation.Unlocked -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

@Composable
actual fun FullScreenStreamEffect(active: Boolean) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, active) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        activity.applyUrjaOrientation(fullScreenStream = active)
        if (active) {
            // A swipe from the edge shows the bars briefly, then they hide again.
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (active) {
                bars.show(WindowInsetsCompat.Type.systemBars())
                activity.applyUrjaOrientation(fullScreenStream = false)
            }
        }
    }
}
