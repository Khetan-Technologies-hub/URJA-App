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
import kotlinx.coroutines.delay
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.muted
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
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

private class IosSplashPlaybackState {
    var hasCompleted: Boolean = false
    var cueFired: Boolean = false
    var pausedForBackground: Boolean = false
}

private class IosBoomSoundHolder {
    var player: AVPlayer? = null
}

@OptIn(ExperimentalForeignApi::class)
private class UrjaVideoContainerView(
    private val playerLayer: AVPlayerLayer,
) : UIView(frame = CGRectZero.readValue()) {
    init {
        backgroundColor = UIColor.clearColor
        opaque = false
        playerLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(playerLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        playerLayer.frame = bounds
        val useAspectFit = bounds.useContents {
            size.height > 0.0 && (size.width / size.height) > 0.62
        }
        playerLayer.videoGravity = if (useAspectFit) {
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
    alpha: Float,
    cuePointMs: Int,
    onCuePointReached: () -> Unit,
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier,
) {
    val currentMuted by rememberUpdatedState(muted)
    val currentCuePointMs by rememberUpdatedState(cuePointMs)
    val currentOnCuePointReached by rememberUpdatedState(onCuePointReached)
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnFallback by rememberUpdatedState(onFallbackNeeded)

    val videoUrl = remember {
        NSBundle.mainBundle.URLForResource("urja_intro", withExtension = "mp4")
    }

    if (videoUrl == null) {
        LaunchedEffect(Unit) { currentOnFallback() }
        return
    }

    val state = remember(videoUrl) { IosSplashPlaybackState() }
    val player = remember(videoUrl) {
        AVPlayer(uRL = videoUrl).apply {
            this.muted = muted
        }
    }
    val playerLayer = remember(player) {
        AVPlayerLayer.playerLayerWithPlayer(player)
    }

    // Precision cue-point watcher (~20ms) synced to the 5.45s BOOM
    LaunchedEffect(player) {
        while (!state.cueFired && !state.hasCompleted) {
            if (!state.pausedForBackground) {
                val posMs = player.currentTime().useContents {
                    if (timescale > 0) (value.toDouble() / timescale.toDouble()) * 1000.0 else 0.0
                }
                if (posMs >= currentCuePointMs) {
                    state.cueFired = true
                    currentOnCuePointReached()
                    break
                }
            }
            delay(20L)
        }
    }

    DisposableEffect(player) {
        val observers = mutableListOf<NSObjectProtocol>()
        val nc = NSNotificationCenter.defaultCenter
        val item = player.currentItem
        if (item != null) {
            observers += nc.addObserverForName(
                name = AVPlayerItemDidPlayToEndTimeNotification,
                `object` = item,
                queue = NSOperationQueue.mainQueue,
            ) { _ ->
                state.hasCompleted = true
                if (!state.cueFired) {
                    state.cueFired = true
                    currentOnCuePointReached()
                }
                player.pause()
                currentOnCompleted()
            }
            observers += nc.addObserverForName(
                name = AVPlayerItemFailedToPlayToEndTimeNotification,
                `object` = item,
                queue = NSOperationQueue.mainQueue,
            ) { _ ->
                player.pause()
                currentOnFallback()
            }
        }
        observers += nc.addObserverForName(
            name = UIApplicationWillResignActiveNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            state.pausedForBackground = true
            player.pause()
        }
        observers += nc.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            state.pausedForBackground = true
            player.pause()
        }
        observers += nc.addObserverForName(
            name = UIApplicationDidBecomeActiveNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            if (state.pausedForBackground && !state.hasCompleted) {
                state.pausedForBackground = false
                player.muted = currentMuted
                player.play()
            }
        }
        player.play()

        onDispose {
            state.hasCompleted = true
            player.pause()
            player.replaceCurrentItemWithPlayerItem(null)
            observers.forEach { nc.removeObserver(it) }
        }
    }

    UIKitView(
        modifier = modifier,
        factory = {
            UrjaVideoContainerView(playerLayer).apply {
                this.alpha = alpha.toDouble()
            }
        },
        update = { container ->
            player.muted = muted
            container.alpha = alpha.toDouble()
        },
    )
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberUrjaBoomSoundPlayer(): () -> Unit {
    val boomUrl = remember {
        NSBundle.mainBundle.URLForResource("urja_boom", withExtension = "m4a")
    }
    val holder = remember { IosBoomSoundHolder() }

    fun stopAndRelease() {
        holder.player?.let { p ->
            p.pause()
            p.replaceCurrentItemWithPlayerItem(null)
        }
        holder.player = null
    }

    DisposableEffect(Unit) {
        val nc = NSNotificationCenter.defaultCenter
        val observers = listOf(
            nc.addObserverForName(
                name = UIApplicationWillResignActiveNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) { _ -> stopAndRelease() },
            nc.addObserverForName(
                name = UIApplicationDidEnterBackgroundNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) { _ -> stopAndRelease() },
        )
        onDispose {
            stopAndRelease()
            observers.forEach { nc.removeObserver(it) }
        }
    }

    return remember(boomUrl) {
        {
            if (boomUrl != null) {
                stopAndRelease()
                val p = AVPlayer(uRL = boomUrl)
                holder.player = p
                p.play()
            }
        }
    }
}
