package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.khetantechnologies.urja.NativeSplashVideoPlayer
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import kotlinx.coroutines.delay

/**
 * Full-screen Video Splash Screen for URJA 2027 ("The Evolution of Indian Sports").
 *
 * - Plays bundled hardware-accelerated MP4 (`urja_intro.mp4`) edge-to-edge on Android & iOS
 *   featuring all 4 chapters (AADI -> VIRASAT -> UDAAN -> VIJAY -> URJA 2027).
 * - Automatically transitions into AADI Welcome when the video completes.
 * - Honors Reduced Motion accessibility setting with a calm 1.9s crest reveal.
 */
@Composable
fun CinematicIntroScreen(
    reducedMotion: Boolean,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var useCalmFallback by remember { mutableStateOf(reducedMotion) }
    var completed by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!completed) {
            completed = true
            onIntroFinished()
        }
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
                muted = false,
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
