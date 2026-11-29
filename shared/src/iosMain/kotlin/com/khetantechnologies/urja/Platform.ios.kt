package com.khetantechnologies.urja

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.currentItem
import platform.AVFoundation.muted
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIColor
import platform.UIKit.UIDevice
import platform.UIKit.UIView
import platform.darwin.NSObjectProtocol

class IOSPlatform : Platform {
    override val name: String =
        UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS uses in-app back navigation bars / edge swipe; no hardware back button.
}

@OptIn(ExperimentalForeignApi::class)
private class UrjaVideoContainerView(
    private val playerLayer: AVPlayerLayer,
) : UIView(frame = CGRectZero.readValue()) {
    init {
        backgroundColor = UIColor.blackColor
        playerLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(playerLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        playerLayer.frame = bounds
        val isWide = bounds.useContents { size.width > size.height }
        playerLayer.videoGravity = if (isWide) {
            AVLayerVideoGravityResizeAspect
        } else {
            AVLayerVideoGravityResizeAspectFill
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun NativeSplashVideoPlayer(
    muted: Boolean,
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier,
) {
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnFallback by rememberUpdatedState(onFallbackNeeded)

    val videoUrl = remember {
        NSBundle.mainBundle.URLForResource("urja_intro", withExtension = "mp4")
    }

    if (videoUrl == null) {
        LaunchedEffect(Unit) { currentOnFallback() }
        return
    }

    val player = remember(videoUrl) {
        AVPlayer(uRL = videoUrl).apply {
            this.muted = muted
        }
    }
    val playerLayer = remember(player) {
        AVPlayerLayer.playerLayerWithPlayer(player)
    }

    DisposableEffect(player) {
        var observer: NSObjectProtocol? = null
        val item = player.currentItem
        if (item != null) {
            observer = NSNotificationCenter.defaultCenter.addObserverForName(
                name = AVPlayerItemDidPlayToEndTimeNotification,
                `object` = item,
                queue = NSOperationQueue.mainQueue,
            ) { _ ->
                currentOnCompleted()
            }
        }
        player.play()

        onDispose {
            player.pause()
            if (observer != null) {
                NSNotificationCenter.defaultCenter.removeObserver(observer)
            }
        }
    }

    UIKitView(
        modifier = modifier,
        factory = {
            UrjaVideoContainerView(playerLayer)
        },
        update = { _ ->
            player.muted = muted
        },
    )
}
