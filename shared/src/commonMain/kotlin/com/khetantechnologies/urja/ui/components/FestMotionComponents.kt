package com.khetantechnologies.urja.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.AdaptiveCenteredBox
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import org.jetbrains.compose.resources.DrawableResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.era_aadi
import urjaapp.shared.generated.resources.era_udaan
import urjaapp.shared.generated.resources.era_vijay
import urjaapp.shared.generated.resources.era_virasat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun eraArtworkResource(era: UrjaEra): DrawableResource = when (era) {
    UrjaEra.AADI -> Res.drawable.era_aadi
    UrjaEra.VIRASAT -> Res.drawable.era_virasat
    UrjaEra.UDAAN -> Res.drawable.era_udaan
    UrjaEra.VIJAY -> Res.drawable.era_vijay
}

fun eraDevanagari(era: UrjaEra): String = when (era) {
    UrjaEra.AADI -> "01 आदि"
    UrjaEra.VIRASAT -> "02 विरासत"
    UrjaEra.UDAAN -> "03 उड़ान"
    UrjaEra.VIJAY -> "04 विजय"
}

/**
 * Living animated era backdrop sitting subtly behind each Hub screen so the app feels
 * alive, festive, and unmistakably distinct across AADI -> VIRASAT -> UDAAN -> VIJAY.
 */
@Composable
fun EraAmbientBackdrop(
    era: UrjaEra,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val infinite = rememberInfiniteTransition(label = "era_ambient")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "ambient_phase",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (era) {
            UrjaEra.AADI -> {
                // Warm Vedic sun-rays + rising clay fire embers
                val sunCenter = Offset(w * 0.85f, h * 0.14f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(tokens.primary.copy(alpha = 0.20f), Color.Transparent),
                        center = sunCenter,
                        radius = w * 0.65f,
                    ),
                    radius = w * 0.65f,
                    center = sunCenter,
                )
                for (i in 0 until 18) {
                    val x = ((i * 73.1f + sin(phase * 2f * PI.toFloat() + i) * 28f) % w + w) % w
                    val y = h - (((phase * h + i * 119f) % h + h) % h)
                    val r = 2.5f + (i % 4) * 1.4f
                    drawCircle(
                        color = if (i % 2 == 0) tokens.primary.copy(alpha = 0.28f) else tokens.secondary.copy(alpha = 0.24f),
                        radius = r,
                        center = Offset(x, y),
                    )
                }
            }

            UrjaEra.VIRASAT -> {
                // Saturnalia-inspired slowly rotating ceremonial heritage mandala watermark + golden dust
                val center = Offset(w * 0.88f, h * 0.22f)
                val rot = phase * 2f * PI.toFloat()
                val ringR = w * 0.36f
                drawCircle(
                    color = tokens.primary.copy(alpha = 0.10f),
                    radius = ringR,
                    center = center,
                    style = Stroke(width = 2f),
                )
                drawCircle(
                    color = tokens.secondary.copy(alpha = 0.08f),
                    radius = ringR * 0.72f,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
                for (p in 0 until 12) {
                    val a = rot + p * (PI.toFloat() / 6f)
                    val tip = Offset(center.x + cos(a) * ringR * 1.08f, center.y + sin(a) * ringR * 1.08f)
                    drawLine(
                        color = tokens.primary.copy(alpha = 0.10f),
                        start = center,
                        end = tip,
                        strokeWidth = 1.6f,
                    )
                    drawCircle(
                        color = tokens.primary.copy(alpha = 0.18f),
                        radius = 4f,
                        center = tip,
                    )
                }
                for (i in 0 until 14) {
                    val x = ((i * 89.7f) % w)
                    val y = ((phase * h * 0.6f + i * 137f) % h)
                    drawCircle(tokens.primary.copy(alpha = 0.18f), radius = 3f, center = Offset(x, y))
                }
            }

            UrjaEra.UDAAN -> {
                // Sweeping stadium floodlight cones across night sky
                val sweep = sin(phase * 2f * PI.toFloat()) * w * 0.14f
                val beamLeft = Path().apply {
                    moveTo(w * 0.15f, 0f)
                    lineTo(w * 0.45f + sweep, h * 0.62f)
                    lineTo(w * 0.05f + sweep, h * 0.62f)
                    close()
                }
                val beamRight = Path().apply {
                    moveTo(w * 0.85f, 0f)
                    lineTo(w * 0.95f - sweep, h * 0.58f)
                    lineTo(w * 0.55f - sweep, h * 0.58f)
                    close()
                }
                drawPath(
                    path = beamLeft,
                    brush = Brush.verticalGradient(listOf(tokens.primary.copy(alpha = 0.14f), Color.Transparent)),
                )
                drawPath(
                    path = beamRight,
                    brush = Brush.verticalGradient(listOf(tokens.secondary.copy(alpha = 0.10f), Color.Transparent)),
                )
            }

            UrjaEra.VIJAY -> {
                // Futuristic neon cyber perspective grid + solar-saffron & cyan streaks
                val gridColor = tokens.secondary.copy(alpha = 0.08f)
                val horizonY = h * 0.72f
                for (row in 0..5) {
                    val y = horizonY + ((row / 5f + phase * 0.2f) % 1f) * (h - horizonY)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                }
                for (col in -3..3) {
                    drawLine(
                        gridColor,
                        Offset(w * 0.5f + col * w * 0.08f, horizonY),
                        Offset(w * 0.5f + col * w * 0.34f, h),
                        strokeWidth = 1.2f,
                    )
                }
                for (i in 0 until 12) {
                    val px = ((i * 97f + phase * w * 1.4f) % w)
                    val py = (i * 88f) % (h * 0.7f)
                    drawLine(
                        color = if (i % 2 == 0) tokens.primary.copy(alpha = 0.25f) else tokens.secondary.copy(alpha = 0.22f),
                        start = Offset(px, py),
                        end = Offset(px - 26f, py + 12f),
                        strokeWidth = 2.4f,
                    )
                }
            }
        }
    }
}

/**
 * Playful kinetic festival marquee strip inspired by URJA v1 & Saturnalia fest headers.
 */
@Composable
fun KineticEraMarquee(
    era: UrjaEra,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val tickerText = remember(era) {
        when (era) {
            UrjaEra.AADI -> "01 आदि · AADI  ✦  MALLA-YUDDHA  ✦  DHANURVIDYA  ✦  KALARIPAYATTU  ✦  CHATURANGA  ✦  URJA '27 TIET PATIALA   "
            UrjaEra.VIRASAT -> "02 विरासत · VIRASAT  ✦  KABADDI  ✦  KHO-KHO  ✦  MALLAKHAMB  ✦  HOCKEY GOLDEN ERA  ✦  8 SPORTING LEGENDS   "
            UrjaEra.UDAAN -> "03 उड़ान · UDAAN  ✦  LIVE STADIUM TELEMETRY  ✦  1983 WORLD CUP  ✦  2008 OLYMPIC GOLD  ✦  IPL & PKL ERA   "
            UrjaEra.VIJAY -> "04 विजय · VIJAY  ✦  PREDICT & WIN +550 PTS  ✦  VENUE CHECK-IN +150 PTS  ✦  LEADERBOARDS  ✦  GOODIES VAULT   "
        }
    }
    val infinite = rememberInfiniteTransition(label = "marquee")
    val shift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "marquee_shift",
    )

    Surface(
        modifier = modifier.fillMaxWidth().clipToBounds(),
        color = tokens.eraAnchorColor.copy(alpha = 0.22f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.38f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp)
                .graphicsLayer {
                    translationX = -shift * 420f
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tickerText + tickerText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                ),
                color = tokens.primary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Priority #1 (Ease of Navigation):
 * Persistent 1-tap Fest Command Dock so finding Events, Schedule, Registrations,
 * Live Scores, Predictions, Venues & Goodies is completely effortless from ANY era!
 */
@Composable
fun FestQuickJumpBar(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val liveCount = store.matches.count { it.status == MatchStatus.LIVE }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Instant Global Search button
        BouncyPillChip(
            label = "Find Anything",
            badge = "SEARCH",
            accent = tokens.secondary,
            highlighted = true,
            onClick = { store.openGlobalSearch() },
        )

        BouncyPillChip(
            label = "Drone Tour",
            badge = "FLY",
            accent = Color(0xFF00E5FF),
            highlighted = false,
            onClick = { store.replayIntro() },
        )

        BouncyPillChip(
            label = "Live Now",
            badge = if (liveCount > 0) "$liveCount LIVE" else null,
            accent = tokens.liveRed,
            highlighted = liveCount > 0,
            onClick = { store.jumpToLive() },
        )

        BouncyPillChip(
            label = "Events & Register",
            badge = null,
            accent = Color(0xFFE07A3C),
            highlighted = store.activeEra == UrjaEra.AADI,
            onClick = { store.jumpToEvents() },
        )

        BouncyPillChip(
            label = "Schedule",
            badge = null,
            accent = Color(0xFF38B6FF),
            highlighted = store.activeEra == UrjaEra.UDAAN && store.udaanSubTabIndex == 0,
            onClick = { store.jumpToSchedule() },
        )

        BouncyPillChip(
            label = "Predict & Win",
            badge = "+550",
            accent = Color(0xFFFF8A1F),
            highlighted = store.activeEra == UrjaEra.VIJAY && store.vijaySubTabIndex == 0,
            onClick = { store.jumpToPredict() },
        )

        BouncyPillChip(
            label = "Venues",
            badge = null,
            accent = Color(0xFF4ADE80),
            highlighted = store.activeEra == UrjaEra.UDAAN && store.udaanSubTabIndex == 2,
            onClick = { store.jumpToVenues() },
        )

        BouncyPillChip(
            label = "Goodies",
            badge = null,
            accent = Color(0xFFF6C85F),
            highlighted = store.activeEra == UrjaEra.VIJAY && store.vijaySubTabIndex == 3,
            onClick = { store.jumpToGoodies() },
        )
    }
}

@Composable
private fun BouncyPillChip(
    label: String,
    badge: String?,
    accent: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "chip_bounce",
    )

    Surface(
        modifier = Modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        color = if (highlighted) accent.copy(alpha = 0.20f) else tokens.surfaceElevated,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = if (highlighted) 1.3.dp else 1.dp,
            color = if (highlighted) accent else tokens.border,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = tokens.onBackground,
            )
            if (badge != null) {
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFF0A0A0E),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * Playful Holographic Shimmer Athlete Pass with interactive Campus Hype Flame button!
 */
@Composable
fun HoloAthletePassCard(
    user: UserProfile,
    registrationsCount: Int,
    rank: Int,
    hypeCount: Int,
    onTapHype: () -> Unit,
    onOpenProfile: () -> Unit,
    onFlipQr: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val infinite = rememberInfiniteTransition(label = "holo_shimmer")
    val shimmerX by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer_x",
    )
    val hypeInteraction = remember { MutableInteractionSource() }
    val hypePressed by hypeInteraction.collectIsPressedAsState()
    val hypeScale by animateFloatAsState(
        targetValue = if (hypePressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "hype_scale",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenProfile() },
        color = tokens.surface,
        shape = RoundedCornerShape(tokens.cardRadius),
        border = BorderStroke(1.5.dp, tokens.primary.copy(alpha = 0.82f)),
    ) {
        Box {
            // Sweeping diagonal holographic shimmer beam
            Canvas(modifier = Modifier.matchParentSize()) {
                val xCenter = size.width * shimmerX
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            tokens.primary.copy(alpha = 0.14f),
                            tokens.secondary.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        start = Offset(xCenter - 120f, 0f),
                        end = Offset(xCenter + 120f, size.height),
                    ),
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ऊर्जा '27  •  OFFICIAL ATHLETE PASS",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = tokens.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${user.college}  •  ID ${user.rollNumber}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PillTag(text = user.passCode, color = tokens.primary)
                        if (onFlipQr != null) {
                            Surface(
                                color = tokens.background.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, tokens.secondary.copy(alpha = 0.85f)),
                                modifier = Modifier.clickable { onFlipQr() },
                            ) {
                                Text(
                                    text = "Flip QR ↻",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = tokens.secondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = tokens.border.copy(alpha = 0.55f))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Events: $registrationsCount  •  Rank #$rank",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Tap card for Profile & Replay Video →",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = tokens.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Playful interactive Campus Hype button!
                    Surface(
                        modifier = Modifier
                            .scale(hypeScale)
                            .clickable(interactionSource = hypeInteraction, indication = null) { onTapHype() },
                        color = tokens.primary,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "ROAR! ${formatPoints(hypeCount)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = tokens.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inspired by URJA v1 Vestaboard Arena Telemetry:
 * Crisp split-flap style horizontal live scoreboard across all campus venues!
 */
@Composable
fun VestaboardLiveTicker(
    matches: List<FestMatch>,
    onMatchClick: (FestMatch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "VESTABOARD TELEMETRY  •  TIET CAMPUS",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.secondary,
            )
            Text(
                text = "${matches.size} FIXTURES",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.onSurfaceMuted,
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(matches, key = { "vb_${it.id}" }) { match ->
                val isLive = match.status == MatchStatus.LIVE
                Surface(
                    modifier = Modifier
                        .width(156.dp)
                        .clickable { onMatchClick(match) },
                    color = Color(0xFF0A0E18),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isLive) tokens.liveRed.copy(alpha = 0.85f) else tokens.border,
                    ),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = match.sport.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = tokens.secondary,
                            )
                            Text(
                                text = if (isLive) "● LIVE" else match.startTimeLabel.take(8),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (isLive) tokens.liveRed else tokens.onSurfaceMuted,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(match.teamAShort, style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Text(match.scoreA, style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(match.teamBShort, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                            Text(match.scoreB, style = MaterialTheme.typography.labelLarge, color = tokens.secondary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Celebration confetti & spark burst fired across the top of the app whenever the user
 * registers, claims a pass, locks a prediction, checks in, redeems a goodie, or taps Roar!
 */
@Composable
fun FestConfettiBurst(
    triggerTick: Int,
    era: UrjaEra,
    modifier: Modifier = Modifier,
) {
    if (triggerTick <= 0) return
    val tokens = LocalEraTokens.current
    val progress = remember(triggerTick) { Animatable(0f) }

    LaunchedEffect(triggerTick) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(1150, easing = LinearEasing))
    }

    val p = progress.value
    if (p >= 0.99f) return

    val palette = listOf(
        tokens.primary,
        tokens.secondary,
        Color(0xFFFFD60A),
        Color(0xFF4ADE80),
        Color(0xFFFF4D6D),
        Color.White,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val startY = size.height * 0.16f
        val count = 34
        for (i in 0 until count) {
            val angle = -PI.toFloat() * (0.1f + (i.toFloat() / count) * 0.8f) + ((i % 3) - 1) * 0.18f
            val speed = 220f + (i * 47 % 360)
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed - 120f
            val gravity = 980f
            val x = cx + vx * p
            val y = startY + vy * p + 0.5f * gravity * p * p
            val alpha = (1f - p).coerceIn(0f, 1f)
            val col = palette[i % palette.size].copy(alpha = alpha)
            val pieceW = 8f + (i % 4) * 3f
            val pieceH = 5f + (i % 3) * 2.5f
            drawRect(
                color = col,
                topLeft = Offset(x, y),
                size = Size(pieceW, pieceH),
            )
        }
    }
}

/**
 * Effortless 1-Tap Global Search Overlay:
 * Instantly finds any Match, Event, Sport, Legend, Venue, or Goodie across all 4 chapters!
 */
@Composable
fun GlobalFestSearchOverlay(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val events = remember { store.catalogRepo.getEvents() }
    val sports = remember { store.catalogRepo.getAadiOriginSports() + store.catalogRepo.getVirasatTraditionalSports() }
    val legends = remember { store.catalogRepo.getLegends() }
    val venues = remember { store.catalogRepo.getVenues() }

    val matchingMatches = store.matches.filter {
        q.isEmpty() || it.teamA.lowercase().contains(q) || it.teamB.lowercase().contains(q) || it.sport.lowercase().contains(q)
    }.take(5)
    val matchingEvents = events.filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.sport.lowercase().contains(q)
    }.take(5)
    val matchingSports = sports.filter {
        q.isNotEmpty() && (it.name.lowercase().contains(q) || it.traditionalTitle.lowercase().contains(q))
    }.take(4)
    val matchingLegends = legends.filter {
        q.isNotEmpty() && (it.name.lowercase().contains(q) || it.sport.lowercase().contains(q))
    }.take(4)
    val matchingVenues = venues.filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.sportsHosted.any { s -> s.lowercase().contains(q) }
    }.take(4)
    val matchingGoodies = store.goodies.filter {
        q.isNotEmpty() && (it.name.lowercase().contains(q) || it.tag.lowercase().contains(q))
    }.take(4)

    val layout = LocalUrjaLayoutInfo.current
    Surface(
        modifier = modifier.fillMaxSize(),
        color = tokens.background.copy(alpha = 0.97f),
    ) {
        AdaptiveCenteredBox(
            maxWidth = 760.dp,
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("QUICK FINDER", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    Text("Explore URJA 2027", style = MaterialTheme.typography.titleLarge, color = tokens.onBackground)
                }
                Surface(
                    color = tokens.surfaceElevated,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, tokens.border),
                    modifier = Modifier.clickable { store.closeGlobalSearch() },
                ) {
                    Text(
                        text = "Close ✕",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.onBackground,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Kabaddi, TIET, Cricket, Neeraj, Venues, Hoodie...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.primary,
                    unfocusedBorderColor = tokens.border,
                    focusedTextColor = tokens.onBackground,
                    unfocusedTextColor = tokens.onBackground,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))

            // Instant jump pills inside search too
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Kabaddi", "Cricket", "TIET", "Chess", "Hockey", "Hoodie").forEach { tag ->
                    Surface(
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier.clickable { query = tag },
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.primary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (matchingMatches.isNotEmpty()) {
                    item {
                        Text("MATCHES & LIVE SCORES", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingMatches, key = { "sm_${it.id}" }) { match ->
                        SearchResultRow(
                            badge = match.status.label.uppercase(),
                            title = "${match.teamA} vs ${match.teamB}",
                            subtitle = "${match.sport}  •  ${match.venueName}  •  ${match.clockOrDetail}",
                            onClick = {
                                store.closeGlobalSearch()
                                store.navigate(UrjaRoute.MatchDetail(match.id))
                            },
                        )
                    }
                }

                if (matchingEvents.isNotEmpty()) {
                    item {
                        Text("EVENTS & REGISTRATION", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingEvents, key = { "se_${it.id}" }) { ev ->
                        SearchResultRow(
                            badge = "REGISTER",
                            title = ev.name,
                            subtitle = "${ev.sport}  •  ${ev.scheduleLabel}  •  ${ev.prizePool}",
                            onClick = { store.jumpToEvents() },
                        )
                    }
                }

                if (matchingSports.isNotEmpty()) {
                    item {
                        Text("HERITAGE SPORTS", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingSports, key = { "ss_${it.id}" }) { sp ->
                        SearchResultRow(
                            badge = sp.era.title,
                            title = "${sp.name} · ${sp.traditionalTitle}",
                            subtitle = sp.summary,
                            onClick = {
                                store.closeGlobalSearch()
                                store.navigate(UrjaRoute.SportDetail(sp.id))
                            },
                        )
                    }
                }

                if (matchingLegends.isNotEmpty()) {
                    item {
                        Text("LEGENDS WALL", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingLegends, key = { "sl_${it.id}" }) { leg ->
                        SearchResultRow(
                            badge = "LEGEND",
                            title = leg.name,
                            subtitle = "${leg.sport}  •  ${leg.headline}",
                            onClick = {
                                store.closeGlobalSearch()
                                store.navigate(UrjaRoute.LegendDetail(leg.id))
                            },
                        )
                    }
                }

                if (matchingVenues.isNotEmpty()) {
                    item {
                        Text("CAMPUS VENUES", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingVenues, key = { "sv_${it.id}" }) { venue ->
                        SearchResultRow(
                            badge = "VENUE",
                            title = venue.name,
                            subtitle = "${venue.campusZone}  •  ${venue.sportsHosted.joinToString(", ")}",
                            onClick = {
                                store.closeGlobalSearch()
                                store.navigate(UrjaRoute.VenueDetail(venue.id))
                            },
                        )
                    }
                }

                if (matchingGoodies.isNotEmpty()) {
                    item {
                        Text("GOODIES VAULT", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                    }
                    items(matchingGoodies, key = { "sg_${it.id}" }) { g ->
                        SearchResultRow(
                            badge = "${g.pointsCost} PTS",
                            title = g.name,
                            subtitle = "${g.description} (${g.stock} left)",
                            onClick = { store.jumpToGoodies() },
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SearchResultRow(
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    EraCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillTag(text = badge, color = tokens.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tokens.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text("→", color = tokens.primary, fontWeight = FontWeight.Bold)
        }
    }
}
