package com.khetantechnologies.urja

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/**
 * The #121 orientation rule for the iOS host. `AppDelegate` asks it which orientations are
 * allowed, and sets [onChange] to ask iOS to turn when the full-screen stream opens or closes.
 */
object UrjaOrientation {
    var fullScreenStream: Boolean = false
        private set

    /** Set by the Swift host; asks the window scene to re-check the allowed orientations. */
    var onChange: (() -> Unit)? = null

    fun allowsPortrait(isPhone: Boolean): Boolean =
        screenOrientationFor(isPhone, fullScreenStream) != ScreenOrientation.Landscape

    fun allowsLandscape(isPhone: Boolean): Boolean =
        screenOrientationFor(isPhone, fullScreenStream) != ScreenOrientation.Portrait

    internal fun setFullScreenStream(active: Boolean) {
        if (fullScreenStream == active) return
        fullScreenStream = active
        onChange?.invoke()
    }
}

@Composable
actual fun FullScreenStreamEffect(active: Boolean) {
    // iPhone hides the status bar in landscape on its own, so only the orientation changes here.
    DisposableEffect(active) {
        UrjaOrientation.setFullScreenStream(active)
        onDispose { if (active) UrjaOrientation.setFullScreenStream(false) }
    }
}
