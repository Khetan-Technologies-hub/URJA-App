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
 * Fires [onCuePointReached] once playback crosses [cuePointMs] (synced right behind the 5.45s
 * ground-impact BOOM & emblem rise) so the floating Login Card springs straight out of the crater
 * while the seismic boom & triumphant URJA chord ring out cleanly.
 */
@Composable
expect fun NativeSplashVideoPlayer(
    muted: Boolean,
    alpha: Float = 1f,
    cuePointMs: Int = 5_780,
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
