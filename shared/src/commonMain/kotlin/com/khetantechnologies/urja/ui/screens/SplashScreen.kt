package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

/** Obsidian plate the mark sits on — identical to the welcome stage behind it, so the handover never flashes. */
private val SplashInk = Color(0xFF06070B)

/** Artwork ratio of the bundled URJA'27 wordmark. */
private const val LOGO_ASPECT = 1032f / 633f

private const val SPLASH_HOLD_MS = 1_500L
private const val SPLASH_HOLD_REDUCED_MS = 850L

/**
 * URJA 2027 opening screen — the mark, and nothing else.
 *
 * A single ink plate with the URJA'27 crest settling into place, held just long enough to register,
 * then handing straight over to the welcome/login stage. No footage, no shockwaves, no audio: the
 * fest's first impression is its own identity instead of a movie playing before it.
 */
@Composable
fun UrjaSplashScreen(
    reducedMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        delay(if (reducedMotion) SPLASH_HOLD_REDUCED_MS else SPLASH_HOLD_MS)
        onFinished()
    }

    val entrance by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 200 else 520,
            easing = FastOutSlowInEasing,
        ),
        label = "splash_logo_entrance",
    )
    val scale = if (reducedMotion) 1f else 0.94f + 0.06f * entrance

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SplashInk),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(Res.drawable.urja_logo_2027),
            contentDescription = "URJA '27 — Ignite The Spirit",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .widthIn(max = 380.dp)
                .aspectRatio(LOGO_ASPECT)
                .graphicsLayer {
                    alpha = entrance
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}
