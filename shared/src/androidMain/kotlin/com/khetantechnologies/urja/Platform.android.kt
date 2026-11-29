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
    var savedPositionMs: Int = 0
}

private fun applySmartAspectScale(view: TextureView, viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
    val viewRatio = viewW.toFloat() / viewH.toFloat()
    val videoRatio = videoW.toFloat() / videoH.toFloat()
    val isLandscapeContainer = viewW > viewH
    val scaleX: Float
    val scaleY: Float
    if (isLandscapeContainer) {
        // Fit full 9:16 portrait video on tablets / landscape without cropping titles
        if (videoRatio > viewRatio) {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        } else {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        }
    } else {
        // Edge-to-edge center-crop on portrait phones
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
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentMuted by rememberUpdatedState(muted)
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
            mp.setOnCompletionListener {
                if (!holder.isDisposed && holder.isForeground) {
                    holder.hasCompleted = true
                    releasePlayerSafely(preservePosition = false)
                    currentOnCompleted()
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                releasePlayerSafely(preservePosition = false)
                if (!holder.isDisposed) {
                    currentOnFallback()
                }
                true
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
                isOpaque = true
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
    )
}
