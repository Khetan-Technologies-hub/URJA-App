package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.khetantechnologies.urja.NativeSplashVideoPlayer
import com.khetantechnologies.urja.rememberUrjaBoomSoundPlayer
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

private const val SPLASH_BOOM_CUE_MS = 5_780

/**
 * Full-screen Cinematic Splash Video for URJA 2027 ("The Evolution of Indian Sports").
 *
 * Choreography:
 * - Plays bundled hardware-accelerated MP4 (`urja_intro.mp4`, 7.20s @ 60fps) edge-to-edge with zero top chrome.
 * - Ball-Cam stays locked on the spinning stitched crimson cricket ball from the fast bowler's fingertips
 *   (0.24s) -> hurtling down the pitch into the batsman's golden willow bat sweet spot (1.38s CRACK!) ->
 *   hyper-speed flight across all four URJA eras (AADI -> VIRASAT -> UDAAN -> VIJAY) -> terminal-velocity
 *   plunge into the arena floor with a seismic BOOM at 5.45s, shattering the floor as URJA'27 rises.
 * - At 5.78s (right as the ground shockwaves bloom and the emblem locks into the upper crest), the floating
 *   [UrjaLoginPopupCard] springs straight out of the glowing crater instead of navigating to a login page.
 * - In Reduced Motion or video-fallback mode, reveals the sculpted emblem cleanly, fires the bundled
 *   `urja_boom.m4a` seismic boom sound, and pops up the Login Card seamlessly.
 */
@Composable
fun CinematicIntroScreen(
    store: UrjaAppStore,
    reducedMotion: Boolean,
    showLoginCardAfterBoom: Boolean,
    onIntroMarkedSeen: () -> Unit,
    onReplayFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val layout = LocalUrjaLayoutInfo.current
    val playStandaloneBoom = rememberUrjaBoomSoundPlayer()

    var replayNonce by remember { mutableIntStateOf(0) }
    var useCalmFallback by remember(replayNonce, reducedMotion) { mutableStateOf(reducedMotion) }
    var boomTriggered by remember(replayNonce) { mutableStateOf(false) }
    var cardPoppedUp by remember(replayNonce) { mutableStateOf(false) }
    var videoCompleted by remember(replayNonce) { mutableStateOf(false) }
    var crestHandedOff by remember(replayNonce) { mutableStateOf(false) }
    var videoFadingOut by remember(replayNonce) { mutableStateOf(false) }
    var videoMounted by remember(replayNonce) { mutableStateOf(!reducedMotion) }
    var replayCompleted by remember(replayNonce) { mutableStateOf(false) }

    fun finishReplayOnce() {
        if (!replayCompleted) {
            replayCompleted = true
            onReplayFinished()
        }
    }

    fun triggerBoomPopUp(playExtraBoomSfx: Boolean) {
        if (boomTriggered) return
        boomTriggered = true
        if (playExtraBoomSfx) {
            playStandaloneBoom()
        }
    }

    // Pop up the Login Card right out of the glowing impact crater as the emblem locks into crest
    LaunchedEffect(boomTriggered, showLoginCardAfterBoom, replayNonce) {
        if (boomTriggered && showLoginCardAfterBoom) {
            delay(20L)
            cardPoppedUp = true
            onIntroMarkedSeen()
        }
    }

    // Two-phase zero-blink handoff once the video finishes on its frozen final crater+logo frame:
    // 1) Fade in the exact pixel-matched transparent Compose URJA'27 emblem over the frozen video logo.
    // 2) Dissolve the frozen video layer onto the pixel-identical full-brightness crater backdrop.
    // 3) Unmount & release the native player only after videoAlpha reaches 0f (zero black flash!).
    LaunchedEffect(videoCompleted, replayNonce) {
        if (videoCompleted) {
            crestHandedOff = true
            delay(170L)
            videoFadingOut = true
            delay(380L)
            videoMounted = false
        }
    }

    // Lifecycle-aware fallback & safety watchdog (only ticks while app is RESUMED in foreground)
    LaunchedEffect(useCalmFallback, replayNonce, lifecycleOwner, showLoginCardAfterBoom) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (useCalmFallback) {
                // Show sculpted emblem cleanly for 1.55s, then BOOM sound + pop-up Login Card!
                delay(1_550L)
                if (showLoginCardAfterBoom) {
                    triggerBoomPopUp(playExtraBoomSfx = true)
                    videoCompleted = true
                } else {
                    playStandaloneBoom()
                    delay(750L)
                    finishReplayOnce()
                }
            } else {
                // Watchdog in case a device decoder stalls before reaching the 5.78s boom cue
                delay(10_500L)
                if (!boomTriggered) {
                    useCalmFallback = true
                    if (showLoginCardAfterBoom) {
                        triggerBoomPopUp(playExtraBoomSfx = true)
                        videoCompleted = true
                    } else {
                        finishReplayOnce()
                    }
                }
            }
        }
    }

    val useLandscapeSplit = layout.isLandscape && layout.screenWidth >= 560.dp

    val videoAlpha by animateFloatAsState(
        targetValue = when {
            videoFadingOut && showLoginCardAfterBoom -> 0f
            useLandscapeSplit && cardPoppedUp && showLoginCardAfterBoom -> 0.25f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "splash_video_fadeout",
    )

    val crestAlpha by animateFloatAsState(
        targetValue = when {
            useCalmFallback -> 1f
            crestHandedOff && showLoginCardAfterBoom -> 1f
            useLandscapeSplit && cardPoppedUp && showLoginCardAfterBoom -> 1f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "splash_crest_fadein",
    )

    // In fallback mode, emblem starts centered and glides smoothly to the upper crest on BOOM
    val fallbackEmblemShift by animateFloatAsState(
        targetValue = if (boomTriggered) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 220 else 440, easing = FastOutSlowInEasing),
        label = "fallback_emblem_glide",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06070B)),
    ) {
        // Layer 1: Matching Obsidian + Dual Warm/Sapphire Studio Backdrop (visible seamlessly as video ends)
        UrjaObsidianEmblemBackdrop(reducedMotion = reducedMotion)

        // Layer 2: Hardware-accelerated Full-Screen Splash Video (plays cleanly with boom audio at 5.45s)
        if (!useCalmFallback && videoMounted) {
            key(replayNonce) {
                NativeSplashVideoPlayer(
                    muted = false,
                    alpha = videoAlpha,
                    cuePointMs = SPLASH_BOOM_CUE_MS,
                    onCuePointReached = {
                        if (showLoginCardAfterBoom) {
                            triggerBoomPopUp(playExtraBoomSfx = false) // Boom audio is frame-synced in MP4!
                        }
                    },
                    onCompleted = {
                        if (showLoginCardAfterBoom) {
                            triggerBoomPopUp(playExtraBoomSfx = false)
                            videoCompleted = true
                        } else {
                            finishReplayOnce()
                        }
                    },
                    onFallbackNeeded = {
                        videoMounted = false
                        useCalmFallback = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Layer 3: Calm / Fallback centered emblem reveal before boom
        if (useCalmFallback && !boomTriggered) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - fallbackEmblemShift },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    Text(
                        text = "TIET PATIALA PRESENTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD8C49A),
                        letterSpacing = 3.2.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Image(
                        painter = painterResource(Res.drawable.urja_logo_2027),
                        contentDescription = "URJA '27 — Ignite The Spirit",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(0.90f)
                            .height(210.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "THE EVOLUTION OF INDIAN SPORTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE7C888),
                        letterSpacing = 2.4.sp,
                    )
                }
            }
        }

        // Layer 4: Synchronized Compose Boom Shockwave Layer right behind the popping Login Card
        if (showLoginCardAfterBoom) {
            UrjaBoomShockwaveLayer(
                boomTriggered = boomTriggered,
                reducedMotion = reducedMotion,
            )
        }

        // Layer 5: Adaptive Post-Boom Stage (Portrait stacked crest + card; Landscape split emblem + card)
        if (showLoginCardAfterBoom && (boomTriggered || videoCompleted)) {
            UrjaResponsiveAuthStageContent(
                store = store,
                cardVisible = cardPoppedUp,
                crestAlpha = crestAlpha,
                initialMode = UrjaAuthCardMode.SIGN_IN,
                reducedMotion = reducedMotion,
                showGuestOption = true,
                onDismiss = null,
                onReplayIntro = {
                    replayNonce += 1
                    videoMounted = !reducedMotion
                },
            )
        }
    }
}
