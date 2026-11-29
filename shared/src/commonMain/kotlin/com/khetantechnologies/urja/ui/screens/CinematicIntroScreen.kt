package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.khetantechnologies.urja.NativeSplashVideoPlayer
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import com.khetantechnologies.urja.ui.components.UrjaIcons
import kotlinx.coroutines.delay

/**
 * Full-screen Video Splash Screen for URJA 2027 ("The Evolution of Indian Sports").
 *
 * - Plays bundled hardware-accelerated MP4 (`urja_intro.mp4`) edge-to-edge on Android & iOS
 *   featuring all 4 chapters (AADI -> VIRASAT -> UDAAN -> VIJAY -> URJA 2027) with stadium audio.
 * - Sound On/Mute control & Skip Curtain button (appears after 1s).
 * - Automatically transitions into AADI Welcome when the video completes.
 * - Honors Reduced Motion accessibility setting with a calm 1.8s crest crossfade.
 */
@Composable
fun CinematicIntroScreen(
    reducedMotion: Boolean,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var muted by rememberSaveable { mutableStateOf(false) }
    var useCalmFallback by remember { mutableStateOf(reducedMotion) }
    var skipVisible by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!completed) {
            completed = true
            onIntroFinished()
        }
    }

    // Unlock Skip Curtain pill after 1 second (E1.2)
    LaunchedEffect(Unit) {
        delay(1_000L)
        skipVisible = true
    }

    // Lifecycle-aware safety timer: only ticks while app is RESUMED in the foreground,
    // so backgrounding/closing pauses cleanly without burning or firing behind the scenes.
    LaunchedEffect(useCalmFallback, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (useCalmFallback) {
                delay(1_900L)
                finishOnce()
            } else {
                delay(12_000L)
                finishOnce()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07070B)),
    ) {
        if (!useCalmFallback) {
            NativeSplashVideoPlayer(
                muted = muted,
                onCompleted = { finishOnce() },
                onFallbackNeeded = { useCalmFallback = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Calm reduced-motion / fallback crest reveal
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF3E180B),
                                Color(0xFF170B12),
                                Color(0xFF07070B),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(28.dp),
                ) {
                    UrjaCrestEmblem(
                        modifier = Modifier.size(112.dp),
                        primaryColor = Color(0xFFFF8A1F),
                        secondaryColor = Color(0xFF00E5FF),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "ऊर्जा · TIET PATIALA",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF6C85F),
                        letterSpacing = 2.4.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "URJA 2027",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp),
                        color = Color(0xFFFFF8F0),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "The Evolution of Indian Sports\nAADI  •  VIRASAT  •  UDAAN  •  VIJAY",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFF00E5FF),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Top floating controls: Sound toggle + Skip Curtain (safe from camera notches & cutouts)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!useCalmFallback) {
                Surface(
                    color = Color(0xCC0D0E14),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier.clickable { muted = !muted },
                ) {
                    Text(
                        text = if (muted) "MUTED" else "SOUND ON",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = if (muted) Color(0xFFB8B8C8) else Color(0xFFFFB74D),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = skipVisible,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(180)),
            ) {
                Surface(
                    color = Color(0xD9101118),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, Color(0xFFFF8A1F).copy(alpha = 0.85f)),
                    modifier = Modifier.clickable { finishOnce() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Skip Curtain",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                        )
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = UrjaIcons.Play,
                            contentDescription = "Skip intro video",
                            tint = Color(0xFFFF8A1F),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // Subtle bottom fest ribbon
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC07070B)),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "THE EVOLUTION OF INDIAN SPORTS  •  FOUR ERAS. ONE ARENA.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
