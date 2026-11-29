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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun NativeSplashVideoPlayer(
    muted: Boolean,
    onCompleted: () -> Unit,
    onFallbackNeeded: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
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

    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }

    LaunchedEffect(muted, activePlayer) {
        val vol = if (muted) 0f else 1f
        runCatching { activePlayer?.setVolume(vol, vol) }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activePlayer?.stop()
                activePlayer?.release()
            }
            activePlayer = null
            runCatching { activeSurface?.release() }
            activeSurface = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = true

                fun applySmartAspectScale(viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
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
                    setTransform(matrix)
                }

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        val surface = Surface(st)
                        activeSurface = surface
                        try {
                            val afd = ctx.resources.openRawResourceFd(rawResId)
                            val mp = MediaPlayer()
                            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            afd.close()
                            mp.setSurface(surface)
                            mp.isLooping = false
                            val vol = if (currentMuted) 0f else 1f
                            mp.setVolume(vol, vol)
                            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                applySmartAspectScale(this@apply.width, this@apply.height, vw, vh)
                            }
                            mp.setOnPreparedListener { player ->
                                applySmartAspectScale(this@apply.width, this@apply.height, player.videoWidth, player.videoHeight)
                                player.start()
                            }
                            mp.setOnCompletionListener {
                                currentOnCompleted()
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                currentOnFallback()
                                true
                            }
                            mp.prepareAsync()
                            activePlayer = mp
                        } catch (_: Throwable) {
                            currentOnFallback()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        val mp = activePlayer ?: return
                        runCatching { applySmartAspectScale(width, height, mp.videoWidth, mp.videoHeight) }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching {
                            activePlayer?.stop()
                            activePlayer?.release()
                        }
                        activePlayer = null
                        runCatching { activeSurface?.release() }
                        activeSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
    )
}
