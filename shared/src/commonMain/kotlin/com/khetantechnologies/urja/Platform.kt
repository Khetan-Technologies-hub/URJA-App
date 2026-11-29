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
 */
@Composable
expect fun NativeSplashVideoPlayer(
    muted: Boolean,
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier = Modifier,
)
