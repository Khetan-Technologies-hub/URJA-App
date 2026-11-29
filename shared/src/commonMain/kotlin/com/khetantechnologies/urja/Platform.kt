package com.khetantechnologies.urja

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * Native hardware-accelerated MP4 splash video player:
 * - Android: TextureView + MediaPlayer reading `res/raw/urja_intro.mp4` with center-crop scaling.
 * - iOS: UIKitView + AVPlayer / AVPlayerLayer reading bundled `urja_intro.mp4`.
 *
 * Fires [onCuePointReached] once playback crosses [cuePointMs] (synced to the splash's 5.45s boom)
 * so Compose UI can pop up the Login Card right on impact while the boom audio rings out cleanly.
 */
@Composable
expect fun NativeSplashVideoPlayer(
    muted: Boolean,
    cuePointMs: Int = 5_450,
    onCuePointReached: () -> Unit = {},
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier = Modifier,
)

/**
 * Returns a lifecycle-safe callback that plays the bundled cinematic boom sound (`urja_boom.m4a`)
 * once and automatically stops/releases resources when backgrounded or disposed.
 */
@Composable
expect fun rememberUrjaBoomSoundPlayer(): () -> Unit
