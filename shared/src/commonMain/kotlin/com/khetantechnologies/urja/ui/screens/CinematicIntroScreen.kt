package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import com.khetantechnologies.urja.ui.theme.tokensForEra
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TOTAL_INTRO_MS = 9200L
private const val REDUCED_MOTION_MS = 1600L

/**
 * E1.1 & E1.2 — 60fps Code-Animated Sporty Opening Movie Trailer.
 * Plays smoothly on both Android & iOS with zero video assets required:
 * Black frame -> Cinema letterbox bars -> 4 sporty era cuts (AADI, VIRASAT, UDAAN, VIJAY)
 * -> URJA 2027 crest & title reveal -> smooth handoff to AADI Welcome/Login.
 */
@Composable
fun CinematicIntroScreen(
    reducedMotion: Boolean,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // rememberSaveable ensures rotating the device mid-intro does NOT restart from 0 (E1.2)
    var elapsedMs by rememberSaveable { mutableLongStateOf(0L) }
    var completed by remember { mutableStateOf(false) }

    val durationMs = if (reducedMotion) REDUCED_MOTION_MS else TOTAL_INTRO_MS

    fun finishOnce() {
        if (!completed) {
            completed = true
            onIntroFinished()
        }
    }

    LaunchedEffect(reducedMotion) {
        var lastFrameMs = withFrameMillis { it }
        while (elapsedMs < durationMs && !completed) {
            val nowMs = withFrameMillis { it }
            val delta = (nowMs - lastFrameMs).coerceIn(0L, 64L)
            lastFrameMs = nowMs
            elapsedMs = (elapsedMs + delta).coerceAtMost(durationMs)
        }
        finishOnce()
    }

    val progress = (elapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val tSec = elapsedMs / 1000f

    if (reducedMotion) {
        ReducedMotionIntro(
            progress = progress,
            onSkip = ::finishOnce,
            modifier = modifier,
        )
        return
    }

    // Scene timeline (0.0s .. 9.2s)
    // 0.0 - 0.35s: Black frame fade-in
    // 0.35 - 2.25s: AADI (Archery ember arrow)
    // 2.25 - 4.15s: VIRASAT (Kabaddi court + Hockey arc)
    // 4.15 - 6.05s: UDAAN (Stadium floodlights + Cricket smash)
    // 6.05 - 7.75s: VIJAY (Futuristic Javelin + cyber rings)
    // 7.75 - 9.20s: URJA 2027 Finale crest reveal
    val activeEra = when {
        tSec < 2.25f -> UrjaEra.AADI
        tSec < 4.15f -> UrjaEra.VIRASAT
        tSec < 6.05f -> UrjaEra.UDAAN
        else -> UrjaEra.VIJAY
    }
    val isFinale = tSec >= 7.75f
    val tokens = tokensForEra(activeEra)

    // Cinema letterbox bars open cleanly on finale reveal
    val barFraction = when {
        tSec < 0.30f -> (tSec / 0.30f) * 0.11f
        tSec < 7.75f -> 0.11f
        tSec < 8.45f -> 0.11f * (1f - (tSec - 7.75f) / 0.70f)
        else -> 0f
    }

    // Brief white/gold flash right on chapter cuts
    val cutFlashAlpha = listOf(2.25f, 4.15f, 6.05f, 7.75f).maxOf { cut ->
        val dt = tSec - cut
        if (dt in 0f..0.18f) (1f - dt / 0.18f) * 0.42f else 0f
    }

    // Smooth dissolve to AADI terracotta night at the very end so Login pops up seamlessly
    val outroFade = if (tSec > 8.75f) ((tSec - 8.75f) / 0.45f).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060506)),
    ) {
        // 1. Era-coloured atmospheric wash + custom 60fps sports animation canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Background colour wash
            val washAlpha = if (tSec < 0.35f) (tSec / 0.35f) else 1f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (isFinale) {
                        listOf(Color(0xFF0A0D1A), Color(0xFF1A120D), Color(0xFF09070B))
                    } else {
                        listOf(
                            tokens.background,
                            tokens.eraAnchorColor.copy(alpha = 0.45f * washAlpha),
                            tokens.backgroundAlt,
                        )
                    },
                ),
            )

            when {
                tSec < 2.25f -> {
                    val lt = ((tSec - 0.35f) / 1.90f).coerceIn(0f, 1f)
                    drawAadiArcheryScene(w, h, lt, tokens.primary, tokens.secondary)
                }
                tSec < 4.15f -> {
                    val lt = ((tSec - 2.25f) / 1.90f).coerceIn(0f, 1f)
                    drawVirasatLegacyScene(w, h, lt, tokens.primary, tokens.secondary)
                }
                tSec < 6.05f -> {
                    val lt = ((tSec - 4.15f) / 1.90f).coerceIn(0f, 1f)
                    drawUdaanStadiumScene(w, h, lt, tokens.primary, tokens.secondary)
                }
                tSec < 7.75f -> {
                    val lt = ((tSec - 6.05f) / 1.70f).coerceIn(0f, 1f)
                    drawVijayJavelinScene(w, h, lt, tokens.primary, tokens.secondary)
                }
                else -> {
                    val lt = ((tSec - 7.75f) / 1.45f).coerceIn(0f, 1f)
                    drawFinaleShockwave(w, h, lt)
                }
            }

            // Cinema letterbox bars
            if (barFraction > 0.001f) {
                val barH = h * barFraction
                drawRect(Color.Black, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(w, barH))
                drawRect(Color.Black, topLeft = Offset(0f, h - barH), size = androidx.compose.ui.geometry.Size(w, barH))
            }

            // Chapter cut flash
            if (cutFlashAlpha > 0f) {
                drawRect(tokens.primary.copy(alpha = cutFlashAlpha))
            }
        }

        // 2. Center kinetic typography / Finale URJA 2027 crest
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!isFinale && tSec >= 0.30f) {
                val sceneStart = when (activeEra) {
                    UrjaEra.AADI -> 0.35f
                    UrjaEra.VIRASAT -> 2.25f
                    UrjaEra.UDAAN -> 4.15f
                    UrjaEra.VIJAY -> 6.05f
                }
                val enter = ((tSec - sceneStart) / 0.32f).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 132.dp)
                        .alpha(enter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width((72 * enter).dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(tokens.primary),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = activeEra.chapterLabel,
                        color = tokens.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = activeEra.title,
                        color = Color.White,
                        fontSize = 46.sp,
                        fontFamily = tokens.displayFont,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 6.sp,
                    )
                    Text(
                        text = activeEra.subtitle.uppercase(),
                        color = tokens.secondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when (activeEra) {
                            UrjaEra.AADI -> "ARCHERY  •  WRESTLING  •  KALARIPAYATTU  •  CHATURANGA"
                            UrjaEra.VIRASAT -> "KABADDI  •  KHO-KHO  •  MALLAKHAMB  •  HOCKEY GOLDEN ERA"
                            UrjaEra.UDAAN -> "1983 WORLD CUP  •  OLYMPIC GOLD  •  IPL  •  PRO KABADDI"
                            UrjaEra.VIJAY -> "NEERAJ  •  GUKESH  •  CHESS OLYMPIAD  •  URJA CHAMPIONS"
                        },
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (isFinale) {
                val fEnter = ((tSec - 7.75f) / 0.45f).coerceIn(0f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .scale(0.84f + 0.16f * fEnter)
                        .alpha(fEnter),
                ) {
                    UrjaCrestEmblem(
                        modifier = Modifier.size(126.dp),
                        primaryColor = Color(0xFFFFD60A),
                        secondaryColor = Color(0xFFFF8A1F),
                    )
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = "URJA 2027",
                        color = Color.White,
                        fontSize = 42.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 7.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "THE EVOLUTION OF INDIAN SPORTS",
                        color = Color(0xFFFFD60A),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.6.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "AADI  •  VIRASAT  •  UDAAN  •  VIJAY",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                    )
                }
            }
        }

        // 3. Top bar: Live chapter pill + Skip button appearing cleanly after 1 second (E1.2)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.65f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(tokens.primary),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFinale) "URJA 2027" else "${activeEra.title}  •  ${activeEra.subtitle.uppercase()}",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                }
            }

            AnimatedVisibility(
                visible = elapsedMs >= 1000L,
                enter = fadeIn(tween(300)),
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable { finishOnce() },
                ) {
                    Text(
                        text = "Skip →",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // 4. Bottom 4-Era Segmented Timeline Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val segments = listOf(
                    UrjaEra.AADI to (0.04f to 0.245f),
                    UrjaEra.VIRASAT to (0.245f to 0.45f),
                    UrjaEra.UDAAN to (0.45f to 0.658f),
                    UrjaEra.VIJAY to (0.658f to 1.0f),
                )
                segments.forEach { (era, range) ->
                    val segFill = ((progress - range.first) / (range.second - range.first)).coerceIn(0f, 1f)
                    val color = tokensForEra(era).primary
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(segFill)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(color),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = era.title,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = if (segFill > 0f) color else Color.White.copy(alpha = 0.5f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Entering AADI Login Portal…",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 10.5.sp,
                letterSpacing = 0.6.sp,
            )
        }

        // 5. Final smooth cross-dissolve into AADI terracotta background
        if (outroFade > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1A110C).copy(alpha = outroFade)),
            )
        }
    }
}

@Composable
private fun ReducedMotionIntro(
    progress: Float,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alpha = when {
        progress < 0.25f -> progress / 0.25f
        progress > 0.80f -> (1f - progress) / 0.20f
        else -> 1f
    }.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1A110C))
            .clickable { onSkip() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alpha)
                .padding(32.dp),
        ) {
            UrjaCrestEmblem(
                modifier = Modifier.size(104.dp),
                primaryColor = Color(0xFFEAB348),
                secondaryColor = Color(0xFFD96B32),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "URJA 2027",
                style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 5.sp),
                color = Color(0xFFF8EEE0),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "THE EVOLUTION OF INDIAN SPORTS",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFEAB348),
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// --- Custom 60fps Sporty Cut Canvas Renderers ---

private fun DrawScope.drawAadiArcheryScene(
    w: Float,
    h: Float,
    t: Float,
    primary: Color,
    secondary: Color,
) {
    val cx = w * 0.5f
    val cy = h * 0.39f

    // Warm golden sunset disc & concentric sandstone rings
    drawCircle(
        brush = Brush.radialGradient(
            listOf(primary.copy(alpha = 0.36f), secondary.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(cx, cy),
            radius = w * 0.52f,
        ),
        radius = w * 0.52f,
        center = Offset(cx, cy),
    )
    for (i in 1..3) {
        drawCircle(
            color = primary.copy(alpha = 0.16f),
            radius = w * (0.14f * i + t * 0.04f),
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )
    }

    // Animated classical bow pulling taut then releasing flaming arrow
    val drawPull = if (t < 0.48f) (t / 0.48f) else (1f - ((t - 0.48f) / 0.15f).coerceIn(0f, 1f))
    val bowX = w * 0.30f
    val bowTop = Offset(bowX, cy - 110f)
    val bowBot = Offset(bowX, cy + 110f)
    val bowPath = Path().apply {
        moveTo(bowTop.x, bowTop.y)
        quadraticTo(bowX + 95f + drawPull * 18f, cy, bowBot.x, bowBot.y)
    }
    drawPath(bowPath, color = primary, style = Stroke(width = 7f, cap = StrokeCap.Round))

    // Bowstring pulled back
    val notchX = bowX - drawPull * 52f
    drawLine(Color.White.copy(alpha = 0.7f), bowTop, Offset(notchX, cy), strokeWidth = 2.5f)
    drawLine(Color.White.copy(alpha = 0.7f), Offset(notchX, cy), bowBot, strokeWidth = 2.5f)

    // Streaking ember arrow
    val arrowFlight = ((t - 0.48f) / 0.52f).coerceIn(0f, 1f)
    val arrowTailX = notchX + arrowFlight * (w * 0.92f)
    val arrowHeadX = arrowTailX + 125f
    drawLine(
        brush = Brush.horizontalGradient(listOf(secondary, primary, Color.White)),
        start = Offset(arrowTailX, cy),
        end = Offset(arrowHeadX, cy),
        strokeWidth = 6f,
        cap = StrokeCap.Round,
    )
    // Arrowhead flame glow
    drawCircle(
        color = primary.copy(alpha = 0.85f),
        radius = 12f + 6f * arrowFlight,
        center = Offset(arrowHeadX, cy),
    )
    // Drifting amber dust embers
    for (i in 0..16) {
        val px = ((i * 83f + t * 140f) % w)
        val py = ((i * 119f - t * 90f + h) % h)
        drawCircle(primary.copy(alpha = 0.45f), radius = (i % 3 + 2).toFloat(), center = Offset(px, py))
    }
}

private fun DrawScope.drawVirasatLegacyScene(
    w: Float,
    h: Float,
    t: Float,
    primary: Color,
    secondary: Color,
) {
    val cx = w * 0.5f
    val cy = h * 0.39f

    // Kabaddi clay-court perspective lines
    val courtTopY = cy - 90f
    val courtBotY = cy + 125f
    for (i in 0..4) {
        val frac = i / 4f
        val y = courtTopY + (courtBotY - courtTopY) * frac
        drawLine(
            color = primary.copy(alpha = 0.25f + frac * 0.2f),
            start = Offset(w * 0.10f, y),
            end = Offset(w * 0.90f, y),
            strokeWidth = 2.5f,
        )
    }
    // Sweeping raider / hockey speed ribbons across the heritage arena
    for (i in 0..4) {
        val offset = ((t * 1.4f + i * 0.18f) % 1f)
        val xStart = -120f + offset * (w + 260f)
        val y = cy - 60f + i * 34f
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, secondary, primary)),
            start = Offset(xStart - 160f, y),
            end = Offset(xStart, y),
            strokeWidth = (10f - i * 1.2f),
            cap = StrokeCap.Round,
        )
    }
    // Iconic Hockey Golden Era curved stick & golden orb arc
    val ballAngle = (PI.toFloat() * (1.15f - t * 0.85f))
    val arcR = w * 0.34f
    val bx = cx + cos(ballAngle) * arcR
    val by = cy + sin(ballAngle) * arcR * 0.65f
    drawCircle(primary.copy(alpha = 0.22f), radius = 44f, center = Offset(bx, by))
    drawCircle(primary, radius = 14f, center = Offset(bx, by))

    // Heritage Brass Crown Halo
    drawCircle(
        color = primary.copy(alpha = 0.28f),
        radius = w * (0.24f + t * 0.08f),
        center = Offset(cx, cy),
        style = Stroke(width = 3f),
    )
}

private fun DrawScope.drawUdaanStadiumScene(
    w: Float,
    h: Float,
    t: Float,
    primary: Color,
    secondary: Color,
) {
    val cx = w * 0.5f
    val cy = h * 0.40f

    // Sweeping stadium floodlight cones from upper left & upper right
    val sweep = sin(t * PI.toFloat()) * w * 0.22f
    drawLine(
        brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.42f), Color.Transparent)),
        start = Offset(w * 0.12f, 0f),
        end = Offset(cx + sweep, h * 0.72f),
        strokeWidth = 96f,
    )
    drawLine(
        brush = Brush.verticalGradient(listOf(primary.copy(alpha = 0.38f), Color.Transparent)),
        start = Offset(w * 0.88f, 0f),
        end = Offset(cx - sweep, h * 0.72f),
        strokeWidth = 96f,
    )

    // Parabolic towering cricket six / stadium launch trail
    val ballT = t.coerceIn(0f, 1f)
    val path = Path().apply {
        moveTo(w * 0.16f, cy + 95f)
        quadraticTo(w * 0.52f, cy - 190f, w * 0.88f, cy - 25f)
    }
    drawPath(
        path = path,
        brush = Brush.horizontalGradient(listOf(secondary, primary)),
        style = Stroke(width = 6f, cap = StrokeCap.Round),
    )

    // Animated ball traveling along quadratic bezier
    val p0 = Offset(w * 0.16f, cy + 95f)
    val p1 = Offset(w * 0.52f, cy - 190f)
    val p2 = Offset(w * 0.88f, cy - 25f)
    val oneMinus = 1f - ballT
    val bx = oneMinus * oneMinus * p0.x + 2 * oneMinus * ballT * p1.x + ballT * ballT * p2.x
    val by = oneMinus * oneMinus * p0.y + 2 * oneMinus * ballT * p1.y + ballT * ballT * p2.y

    drawCircle(secondary.copy(alpha = 0.45f), radius = 34f, center = Offset(bx, by))
    drawCircle(Color.White, radius = 12f, center = Offset(bx, by))

    // Impact ring at launch point
    drawCircle(
        color = secondary.copy(alpha = (1f - t) * 0.7f),
        radius = 20f + t * 140f,
        center = p0,
        style = Stroke(width = 3.5f),
    )
}

private fun DrawScope.drawVijayJavelinScene(
    w: Float,
    h: Float,
    t: Float,
    primary: Color,
    secondary: Color,
) {
    val cx = w * 0.5f
    val cy = h * 0.38f

    // Futuristic holographic concentric stadium rings
    for (i in 1..4) {
        val r = w * (0.11f * i) + t * 48f
        drawCircle(
            color = (if (i % 2 == 0) secondary else primary).copy(alpha = 0.25f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )
    }

    // Soaring golden-mint luminous javelin piercing diagonally upward
    val startX = w * 0.10f + t * w * 0.38f
    val startY = h * 0.55f - t * h * 0.26f
    val tipX = startX + w * 0.42f
    val tipY = startY - h * 0.24f

    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, secondary, primary, Color.White),
            start = Offset(startX - 80f, startY + 46f),
            end = Offset(tipX, tipY),
        ),
        start = Offset(startX - 80f, startY + 46f),
        end = Offset(tipX, tipY),
        strokeWidth = 10f,
        cap = StrokeCap.Round,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White, primary, Color.Transparent),
            center = Offset(tipX, tipY),
            radius = 38f,
        ),
        radius = 38f,
        center = Offset(tipX, tipY),
    )

    // High-energy spark particles
    for (i in 0..18) {
        val ang = (i * 20f + t * 140f) * (PI.toFloat() / 180f)
        val dist = w * (0.14f + (i % 5) * 0.08f)
        drawCircle(
            color = if (i % 2 == 0) primary.copy(alpha = 0.6f) else secondary.copy(alpha = 0.6f),
            radius = 3.5f,
            center = Offset(cx + cos(ang) * dist, cy + sin(ang) * dist),
        )
    }
}

private fun DrawScope.drawFinaleShockwave(
    w: Float,
    h: Float,
    t: Float,
) {
    val cx = w * 0.5f
    val cy = h * 0.42f
    val gold = Color(0xFFFFD60A)
    val saffron = Color(0xFFFF8A1F)

    drawCircle(
        brush = Brush.radialGradient(
            listOf(gold.copy(alpha = 0.24f), saffron.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(cx, cy),
            radius = w * 0.65f,
        ),
        radius = w * 0.65f,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = gold.copy(alpha = (1f - t).coerceIn(0f, 1f) * 0.8f),
        radius = 65f + t * w * 0.65f,
        center = Offset(cx, cy),
        style = Stroke(width = 4f),
    )
    drawCircle(
        color = saffron.copy(alpha = (1f - t).coerceIn(0f, 1f) * 0.6f),
        radius = 35f + t * w * 0.45f,
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f),
    )
}
