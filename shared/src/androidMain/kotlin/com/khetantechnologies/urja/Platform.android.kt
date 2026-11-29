package com.khetantechnologies.urja

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

private class SplashPlayerHolder {
    var player: MediaPlayer? = null
    var surface: Surface? = null
    var textureView: TextureView? = null
    var isPrepared: Boolean = false
    var isForeground: Boolean = false
    var isDisposed: Boolean = false
    var hasCompleted: Boolean = false
    var cueFired: Boolean = false
    var savedPositionMs: Int = 0
}

private class BoomSoundHolder {
    var player: MediaPlayer? = null
    var isDisposed: Boolean = false
}

private fun applySmartAspectScale(view: TextureView, viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
    val viewRatio = viewW.toFloat() / viewH.toFloat()
    val videoRatio = videoW.toFloat() / videoH.toFloat()
    // Use AspectFit on landscape phones/tablets AND wide portrait tablets/foldables (e.g. 3:4, 4:5)
    // so 9:16 vertical cinema never chops off the batsman, era captions, crater, or URJA'27 emblem.
    val useAspectFit = viewRatio > 0.62f
    val scaleX: Float
    val scaleY: Float
    if (useAspectFit) {
        if (videoRatio > viewRatio) {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        } else {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        }
    } else {
        // Edge-to-edge center-crop on portrait phones (9:16 .. 9:21) with zero vertical crop
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    view.setTransform(matrix)
}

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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentMuted by rememberUpdatedState(muted)
    val currentCuePointMs by rememberUpdatedState(cuePointMs)
    val currentOnCuePointReached by rememberUpdatedState(onCuePointReached)
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnFallback by rememberUpdatedState(onFallbackNeeded)

    val rawResId = remember(context) {
        context.resources.getIdentifier("urja_intro", "raw", context.packageName)
    }

    if (rawResId == 0) {
        LaunchedEffect(Unit) { currentOnFallback() }
        return
    }

    val holder = remember { SplashPlayerHolder() }

    fun fireCueOnce() {
        if (!holder.cueFired && !holder.isDisposed) {
            holder.cueFired = true
            currentOnCuePointReached()
        }
    }

    fun releasePlayerSafely(preservePosition: Boolean) {
        val mp = holder.player
        holder.player = null
        val wasPrepared = holder.isPrepared
        holder.isPrepared = false
        if (mp != null) {
            if (preservePosition && wasPrepared) {
                runCatching {
                    val pos = mp.currentPosition
                    if (pos > 0) holder.savedPositionMs = pos
                }
            }
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { mp.setOnVideoSizeChangedListener(null) }
            runCatching { mp.setVolume(0f, 0f) }
            runCatching { if (mp.isPlaying) mp.pause() }
            runCatching { mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        val surf = holder.surface
        holder.surface = null
        if (surf != null) {
            runCatching { surf.release() }
        }
    }

    fun startOrPreparePlayer(view: TextureView, st: SurfaceTexture) {
        if (holder.isDisposed || holder.hasCompleted || !holder.isForeground) return
        releasePlayerSafely(preservePosition = false)

        val surface = Surface(st)
        holder.surface = surface
        var createdPlayer: MediaPlayer? = null
        try {
            val mp = MediaPlayer()
            createdPlayer = mp
            context.resources.openRawResourceFd(rawResId).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setSurface(surface)
            mp.isLooping = false
            val vol = if (currentMuted) 0f else 1f
            mp.setVolume(vol, vol)
            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                applySmartAspectScale(view, view.width, view.height, vw, vh)
            }
            mp.setOnPreparedListener { player ->
                if (holder.isDisposed || holder.player !== player) {
                    runCatching { player.reset() }
                    runCatching { player.release() }
                    return@setOnPreparedListener
                }
                holder.isPrepared = true
                applySmartAspectScale(view, view.width, view.height, player.videoWidth, player.videoHeight)
                if (holder.savedPositionMs > 0) {
                    val duration = runCatching { player.duration }.getOrDefault(0)
                    if (duration > 0 && holder.savedPositionMs < duration - 250) {
                        runCatching { player.seekTo(holder.savedPositionMs) }
                    }
                }
                if (holder.isForeground && !holder.hasCompleted) {
                    val v = if (currentMuted) 0f else 1f
                    runCatching { player.setVolume(v, v) }
                    runCatching { player.start() }
                }
            }
            mp.setOnCompletionListener { player ->
                if (!holder.isDisposed && holder.isForeground) {
                    holder.hasCompleted = true
                    // MediaPlayer is already parked on its final decoded frame in PlaybackCompleted state.
                    // Keeping the Surface alive until Compose disposes the view after videoAlpha -> 0f
                    // eliminates any black frame flash during the handoff to the live crater backdrop.
                    runCatching { player.setVolume(0f, 0f) }
                    fireCueOnce()
                    currentOnCompleted()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (holder.hasCompleted) {
                    true
                } else {
                    releasePlayerSafely(preservePosition = false)
                    if (!holder.isDisposed) {
                        currentOnFallback()
                    }
                    true
                }
            }
            holder.player = mp
            mp.prepareAsync()
        } catch (_: Throwable) {
            runCatching { createdPlayer?.reset() }
            runCatching { createdPlayer?.release() }
            releasePlayerSafely(preservePosition = false)
            if (!holder.isDisposed) {
                currentOnFallback()
            }
        }
    }

    // Precision cue-point watcher (~20ms resolution) so the Login Card pops right on the 5.45s BOOM
    LaunchedEffect(holder) {
        while (!holder.isDisposed && !holder.cueFired && !holder.hasCompleted) {
            val mp = holder.player
            if (mp != null && holder.isPrepared && holder.isForeground) {
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                if (pos >= currentCuePointMs) {
                    fireCueOnce()
                    break
                }
            }
            delay(20L)
        }
    }

    LaunchedEffect(muted) {
        val mp = holder.player ?: return@LaunchedEffect
        if (holder.isForeground) {
            val vol = if (muted) 0f else 1f
            runCatching { mp.setVolume(vol, vol) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        holder.isDisposed = false
        holder.isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    holder.isForeground = true
                    if (!holder.isDisposed && !holder.hasCompleted) {
                        val mp = holder.player
                        if (mp != null && holder.isPrepared) {
                            val vol = if (currentMuted) 0f else 1f
                            runCatching { mp.setVolume(vol, vol) }
                            runCatching { if (!mp.isPlaying) mp.start() }
                        } else if (mp == null) {
                            val tv = holder.textureView
                            val st = tv?.surfaceTexture
                            if (tv != null && tv.isAvailable && st != null) {
                                startOrPreparePlayer(tv, st)
                            }
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    holder.isForeground = false
                    val mp = holder.player
                    if (mp != null) {
                        if (holder.isPrepared) {
                            runCatching {
                                val pos = mp.currentPosition
                                if (pos > 0) holder.savedPositionMs = pos
                            }
                        }
                        runCatching { mp.setVolume(0f, 0f) }
                        runCatching { if (mp.isPlaying) mp.pause() }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    holder.isForeground = false
                    releasePlayerSafely(preservePosition = true)
                }
                Lifecycle.Event.ON_DESTROY -> {
                    holder.isForeground = false
                    holder.isDisposed = true
                    releasePlayerSafely(preservePosition = false)
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            holder.isForeground = false
            holder.isDisposed = true
            releasePlayerSafely(preservePosition = false)
            holder.textureView = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                // Non-opaque TextureView enables silky hardware alpha blending during the
                // post-splash handoff without ever flashing an opaque black surface!
                isOpaque = false
                this.alpha = alpha
                holder.textureView = this

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        holder.textureView = this@apply
                        if (!holder.isDisposed) {
                            holder.isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                            startOrPreparePlayer(this@apply, st)
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        val mp = holder.player ?: return
                        if (holder.isPrepared) {
                            runCatching { applySmartAspectScale(this@apply, width, height, mp.videoWidth, mp.videoHeight) }
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releasePlayerSafely(preservePosition = true)
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        update = { tv ->
            tv.alpha = alpha
        },
    )
}

@Composable
actual fun rememberUrjaBoomSoundPlayer(): () -> Unit {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val holder = remember { BoomSoundHolder() }
    val rawResId = remember(context) {
        context.resources.getIdentifier("urja_boom", "raw", context.packageName)
    }

    fun releaseBoom() {
        val mp = holder.player
        holder.player = null
        if (mp != null) {
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { mp.setVolume(0f, 0f) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    DisposableEffect(lifecycleOwner) {
        holder.isDisposed = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
                releaseBoom()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            holder.isDisposed = true
            releaseBoom()
        }
    }

    return remember(context, rawResId) {
        {
            if (rawResId != 0 && !holder.isDisposed) {
                releaseBoom()
                var created: MediaPlayer? = null
                try {
                    val mp = MediaPlayer()
                    created = mp
                    context.resources.openRawResourceFd(rawResId).use { afd ->
                        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    }
                    mp.setVolume(1f, 1f)
                    mp.setOnCompletionListener { releaseBoom() }
                    mp.setOnErrorListener { _, _, _ ->
                        releaseBoom()
                        true
                    }
                    holder.player = mp
                    mp.prepare()
                    mp.start()
                } catch (_: Throwable) {
                    runCatching { created?.reset() }
                    runCatching { created?.release() }
                    releaseBoom()
                }
            }
        }
    }
}
