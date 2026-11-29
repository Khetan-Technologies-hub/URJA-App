package com.khetantechnologies.urja.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 1. AADI — 3D Flippable Holographic Athlete Pass (Front <-> Gate QR Back)
// ---------------------------------------------------------------------------
@Composable
fun FlippableHoloPassCard(
    user: UserProfile,
    registrationsCount: Int,
    rank: Int,
    hypeCount: Int,
    onTapHype: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var flipped by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "pass_3d_flip",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        if (rotation <= 90f) {
            // FRONT: Shimmering Athlete Pass + Flip QR toggle + Interactive Roar button
            Box {
                HoloAthletePassCard(
                    user = user,
                    registrationsCount = registrationsCount,
                    rank = rank,
                    hypeCount = hypeCount,
                    onTapHype = onTapHype,
                    onOpenProfile = onOpenProfile,
                )
                Surface(
                    color = tokens.background.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, tokens.secondary.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 50.dp, end = 14.dp)
                        .clickable { flipped = true },
                ) {
                    Text(
                        text = "Flip QR ↻",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = tokens.secondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            // BACK: Scannable Campus Gate QR Pass (un-mirrored via rotationY = 180f)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { rotationY = 180f }
                    .clickable { flipped = false },
                color = tokens.surfaceElevated,
                shape = RoundedCornerShape(tokens.cardRadius),
                border = BorderStroke(1.6.dp, tokens.secondary),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Deterministic high-contrast Gate QR code
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(92.dp),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            val grid = 9
                            val cell = size.width / grid
                            val seed = user.passCode.hashCode()
                            for (r in 0 until grid) {
                                for (c in 0 until grid) {
                                    val finder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                                    val bit = ((seed shr ((r * grid + c) % 30)) and 1) == 1
                                    if (finder || bit) {
                                        drawRect(
                                            color = Color(0xFF0A0A10),
                                            topLeft = Offset(c * cell, r * cell),
                                            size = Size(cell - 0.5f, cell - 0.5f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PillTag(text = "CAMPUS GATE ENTRY QR", color = tokens.secondary)
                        Text(
                            text = user.passCode,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = tokens.primary,
                        )
                        Text(
                            text = "${user.name} • ${user.college}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onBackground,
                        )
                        Text(
                            text = "Verified Pass • Show at TIET Stadium & Arena gates",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = tokens.onSurfaceMuted,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Tap anywhere to flip front ↻",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondary,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. AADI — Playable "Dhanurvidya Focus Challenge" Mini-Game (+25 pts!)
// ---------------------------------------------------------------------------
@Composable
fun AadiArcheryMiniGameCard(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var cursorPos by remember { mutableFloatStateOf(0.5f) } // 0f..1f
    var running by remember { mutableStateOf(true) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var lastShotLabel by remember { mutableStateOf("Tap RELEASE ARROW when the ember enters the golden bullseye!") }
    var lastShotHit by remember { mutableStateOf<Boolean?>(null) }
    val bonusClaimed = "aadi_archery_bullseye" in store.claimedBonusIds

    // 60fps smooth harmonic glider
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var startMs = -1L
        while (running) {
            withFrameMillis { frameMs ->
                if (startMs < 0L) startMs = frameMs
                val sec = (frameMs - startMs) / 1000f
                // Speed gently increases with your streak!
                val speed = 2.3f + (streak.coerceAtMost(6) * 0.35f)
                cursorPos = (sin(sec * speed) * 0.5f + 0.5f).coerceIn(0f, 1f)
            }
        }
    }

    val btnInteraction = remember { MutableInteractionSource() }
    val btnPressed by btnInteraction.collectIsPressedAsState()
    val btnScale by animateFloatAsState(
        targetValue = if (btnPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "archery_btn",
    )

    EraCard(modifier = modifier, highlightBorder = lastShotHit == true) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("PLAYABLE MINI-CHALLENGE", style = MaterialTheme.typography.labelSmall, color = tokens.secondary)
                    Text("Dhanurvidya Bullseye", style = MaterialTheme.typography.titleLarge, color = tokens.onBackground)
                }
                PillTag(
                    text = if (bonusClaimed) "STREAK $streak (BEST $bestStreak)" else "+25 BONUS PTS",
                    color = if (lastShotHit == true) tokens.success else tokens.primary,
                )
            }

            // Interactive visual archery target track
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f

                // Outer track
                drawRoundRect(
                    color = Color(0xFF140D09),
                    topLeft = Offset(0f, midY - 12f),
                    size = Size(w, 24f),
                    cornerRadius = CornerRadius(12f, 12f),
                )
                // Inner warm orange zone (0.35..0.65)
                drawRoundRect(
                    color = tokens.primary.copy(alpha = 0.35f),
                    topLeft = Offset(w * 0.34f, midY - 12f),
                    size = Size(w * 0.32f, 24f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                // Golden bullseye sweet spot (0.43..0.57)
                drawRoundRect(
                    color = tokens.secondary,
                    topLeft = Offset(w * 0.43f, midY - 14f),
                    size = Size(w * 0.14f, 28f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                // Center hairline
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.5f, midY - 22f),
                    end = Offset(w * 0.5f, midY + 22f),
                    strokeWidth = 2.5f,
                )

                // Gliding flaming arrow reticle
                val x = cursorPos * w
                drawCircle(
                    color = (if (abs(cursorPos - 0.5f) <= 0.08f) tokens.success else tokens.primary).copy(alpha = 0.35f),
                    radius = 22f,
                    center = Offset(x, midY),
                )
                drawCircle(
                    color = Color.White,
                    radius = 9f,
                    center = Offset(x, midY),
                )
            }

            Text(
                text = lastShotLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = when (lastShotHit) {
                    true -> tokens.success
                    false -> tokens.warning
                    null -> tokens.onSurfaceMuted
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (running) {
                            running = false
                            val dist = abs(cursorPos - 0.5f)
                            if (dist <= 0.085f) {
                                streak += 1
                                if (streak > bestStreak) bestStreak = streak
                                lastShotHit = true
                                val awarded = store.claimInteractiveBonus(
                                    bonusId = "aadi_archery_bullseye",
                                    title = "Dhanurvidya Bullseye!",
                                    detail = "Hit center focus target in AADI Archery Challenge",
                                    points = 25,
                                )
                                lastShotLabel = if (awarded) {
                                    "BULLSEYE! Direct hit — +25 pts added! Tap Aim Again to push your streak!"
                                } else {
                                    "BULLSEYE! Streak x$streak — razor-sharp focus!"
                                }
                                if (!awarded) store.triggerCelebration()
                            } else {
                                streak = 0
                                lastShotHit = false
                                lastShotLabel = if (dist <= 0.17f) {
                                    "Close grazing hit! Tap Aim Again and strike the golden center."
                                } else {
                                    "Missed wide! Steady your breath and try again."
                                }
                            }
                        } else {
                            running = true
                            lastShotHit = null
                            lastShotLabel = "Arrow nocked — release at the golden bullseye!"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) tokens.primary else tokens.secondary,
                        contentColor = tokens.onPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    interactionSource = btnInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .scale(btnScale),
                ) {
                    Text(
                        text = if (running) "RELEASE ARROW!" else "Aim Again (Streak: $streak)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. VIRASAT — 3D Flippable Gold-Foil Legend Card
// ---------------------------------------------------------------------------
@Composable
fun FlippableLegendCard(
    legend: LegendProfile,
    onOpenFullProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var flipped by remember(legend.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "legend_flip_${legend.id}",
    )

    Box(
        modifier = modifier
            .width(276.dp)
            .height(214.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            },
    ) {
        if (rotation <= 90f) {
            // FRONT: Collector Emblem + Headline Stat + Quote
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { flipped = true },
                color = tokens.surface,
                shape = RoundedCornerShape(tokens.cardRadius),
                border = BorderStroke(1.4.dp, tokens.primary.copy(alpha = 0.78f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                        .padding(15.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(tokens.primary, tokens.secondary))),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initials = legend.name.split(" ").filter { it.isNotBlank() }.take(2)
                                .map { it.first().uppercaseChar() }.joinToString("")
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = tokens.onPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(legend.eraYears.uppercase(), style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                            Text(legend.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tokens.onBackground)
                            Text("${legend.sport} • ${legend.headline}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp), color = tokens.onSurfaceMuted, maxLines = 1)
                        }
                    }

                    Surface(
                        color = tokens.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = legend.keyStats.firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = tokens.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = "\"${legend.quote}\"",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic, fontSize = 12.5.sp),
                        color = tokens.onBackground.copy(alpha = 0.9f),
                        maxLines = 2,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tap card to flip stats ↻", style = MaterialTheme.typography.labelSmall, color = tokens.secondary)
                        Text("Bio →", style = MaterialTheme.typography.labelSmall, color = tokens.primary, modifier = Modifier.clickable { onOpenFullProfile() })
                    }
                }
            }
        } else {
            // BACK: Career Stats + Full Biography button
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .clickable { flipped = false },
                color = tokens.surfaceElevated,
                shape = RoundedCornerShape(tokens.cardRadius),
                border = BorderStroke(1.6.dp, tokens.secondary),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(15.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("CAREER HONOURS", style = MaterialTheme.typography.labelSmall, color = tokens.secondary)
                            Text("Flip ↻", style = MaterialTheme.typography.labelSmall, color = tokens.onSurfaceMuted)
                        }
                        Text(legend.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = tokens.onBackground)
                        Spacer(Modifier.height(2.dp))
                        legend.keyStats.take(3).forEach { st ->
                            Text("★  $st", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = tokens.onBackground, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = onOpenFullProfile,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Text("Read Full Story →", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. VIRASAT — Interactive Rapid-Fire Heritage Quiz (+30 pts per question!)
// ---------------------------------------------------------------------------
private data class VirasatQuizQ(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIdx: Int,
    val funFact: String,
)

@Composable
fun VirasatQuizChallengeCard(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val questions = remember {
        listOf(
            VirasatQuizQ(
                id = "vq_1",
                question = "How many consecutive Olympic Hockey gold medals did India win from 1928 to 1956?",
                options = listOf("4 Golds", "6 Golds", "8 Golds"),
                correctIdx = 1,
                funFact = "India won 6 straight Olympic golds (1928–1956) led by legends like Major Dhyan Chand & Balbir Singh Sr.!",
            ),
            VirasatQuizQ(
                id = "vq_2",
                question = "What is the continuous vocal chant a Kabaddi raider must hold during a raid?",
                options = listOf("Cant ('Kabaddi-Kabaddi')", "Haka Call", "Dhvani Bell"),
                correctIdx = 0,
                funFact = "Holding one unbroken breath while chanting tests lung power, speed & composure!",
            ),
            VirasatQuizQ(
                id = "vq_3",
                question = "Which ancient Indian 8×8 board game evolved into modern Chess?",
                options = listOf("Pachisi", "Chaturanga", "Pallanguzhi"),
                correctIdx = 1,
                funFact = "Chaturanga represented the four ancient army divisions — elephants, chariots, cavalry & infantry!",
            ),
            VirasatQuizQ(
                id = "vq_4",
                question = "Who won India's first-ever individual Olympic gold medal in 2008?",
                options = listOf("K.D. Jadhav", "Abhinav Bindra", "Neeraj Chopra"),
                correctIdx = 1,
                funFact = "Abhinav Bindra's Beijing 2008 10m Air Rifle gold sparked India's modern Olympic surge!",
            ),
        )
    }

    var qIdx by remember { mutableIntStateOf(0) }
    var pickedOption by remember { mutableStateOf<Int?>(null) }
    var scoreCount by remember { mutableIntStateOf(0) }
    val current = questions[qIdx]

    EraCard(modifier = modifier, highlightBorder = pickedOption == current.correctIdx) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("INTERACTIVE TRIVIA DUEL", style = MaterialTheme.typography.labelSmall, color = tokens.secondary)
                    Text("Virasat Heritage Quiz", style = MaterialTheme.typography.titleLarge, color = tokens.onBackground)
                }
                PillTag(text = "Q${qIdx + 1}/${questions.size} • +30 PTS", color = tokens.primary)
            }

            LinearProgressIndicator(
                progress = { (qIdx + 1).toFloat() / questions.size.toFloat() },
                color = tokens.primary,
                trackColor = tokens.background,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
            )

            AnimatedContent(
                targetState = current,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "quiz_q_switch",
            ) { q ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = q.question,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.onBackground,
                    )

                    q.options.forEachIndexed { idx, opt ->
                        val isPicked = pickedOption == idx
                        val isCorrect = idx == q.correctIdx
                        val borderColor = when {
                            pickedOption == null -> tokens.border
                            isCorrect -> tokens.success
                            isPicked -> tokens.liveRed
                            else -> tokens.border.copy(alpha = 0.4f)
                        }
                        val bgColor = when {
                            pickedOption == null -> tokens.surfaceElevated
                            isCorrect -> tokens.success.copy(alpha = 0.2f)
                            isPicked -> tokens.liveRed.copy(alpha = 0.2f)
                            else -> tokens.surfaceElevated.copy(alpha = 0.5f)
                        }

                        Surface(
                            color = bgColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = pickedOption == null) {
                                    pickedOption = idx
                                    if (idx == q.correctIdx) {
                                        scoreCount += 1
                                        val awarded = store.claimInteractiveBonus(
                                            bonusId = "virasat_quiz_${q.id}",
                                            title = "Virasat Quiz Correct!",
                                            detail = "Answered Indian sports heritage question #${qIdx + 1}",
                                            points = 30,
                                        )
                                        if (!awarded) store.triggerCelebration()
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(opt, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground)
                                if (pickedOption != null && isCorrect) {
                                    Icon(UrjaIcons.Check, contentDescription = "Correct", tint = tokens.success, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    if (pickedOption != null) {
                        Text(
                            text = q.funFact,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (pickedOption == q.correctIdx) tokens.success else tokens.secondary,
                        )
                        Button(
                            onClick = {
                                pickedOption = null
                                qIdx = (qIdx + 1) % questions.size
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (qIdx + 1 < questions.size) "Next Question → ($scoreCount right)" else "Play Again ($scoreCount/${questions.size} right)",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. UDAAN — Live Interactive Stadium Crowd Tug-of-War Cheer Meter!
// ---------------------------------------------------------------------------
@Composable
fun UdaanCrowdBattleWidget(
    teamA: String,
    teamAShort: String,
    teamB: String,
    teamBShort: String,
    votesA: Int,
    votesB: Int,
    onCheerA: () -> Unit,
    onCheerB: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val total = (votesA + votesB).coerceAtLeast(1)
    val targetFracA = votesA.toFloat() / total.toFloat()
    val animatedFracA by animateFloatAsState(
        targetValue = targetFracA,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "crowd_tug",
    )
    var pulseSide by remember { mutableIntStateOf(0) } // 1 = A, 2 = B
    var tapCountLocal by remember { mutableIntStateOf(0) }

    val interA = remember { MutableInteractionSource() }
    val pressedA by interA.collectIsPressedAsState()
    val scaleA by animateFloatAsState(if (pressedA) 0.91f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "scA")

    val interB = remember { MutableInteractionSource() }
    val pressedB by interB.collectIsPressedAsState()
    val scaleB by animateFloatAsState(if (pressedB) 0.91f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "scB")

    val pctA = (animatedFracA * 100).toInt()
    val pctB = 100 - pctA
    val decibels = (104 + (tapCountLocal % 15)).coerceAtMost(122)

    EraCard(modifier = modifier, highlightBorder = true) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("LIVE STADIUM NOISE BATTLE", style = MaterialTheme.typography.labelSmall, color = tokens.secondary)
                    Text("Tap Rapidly to Back Your Squad!", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = tokens.onBackground)
                }
                PillTag(text = "$decibels dB ROAR", color = tokens.liveRed)
            }

            // Tug-of-war neon split bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("$teamAShort $pctA% (${formatPoints(votesA)})", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                Text("(${formatPoints(votesB)}) $pctB% $teamBShort", style = MaterialTheme.typography.labelLarge, color = tokens.secondary)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(tokens.secondary),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFracA.coerceIn(0.08f, 0.92f))
                        .height(14.dp)
                        .background(Brush.horizontalGradient(listOf(tokens.eraAnchorColor, tokens.primary))),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        pulseSide = 1
                        tapCountLocal += 1
                        onCheerA()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    interactionSource = interA,
                    modifier = Modifier.weight(1f).height(46.dp).scale(scaleA),
                ) {
                    Text("CHEER $teamAShort!", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                }

                Button(
                    onClick = {
                        pulseSide = 2
                        tapCountLocal += 1
                        onCheerB()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.secondary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    interactionSource = interB,
                    modifier = Modifier.weight(1f).height(46.dp).scale(scaleB),
                ) {
                    Text("CHEER $teamBShort!", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                }
            }

            if (tapCountLocal > 0) {
                Text(
                    text = "You fired $tapCountLocal stadium cheer(s) for ${if (pulseSide == 1) teamA else teamB}!",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.success,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. VIJAY — Interactive Spinning "Daily Energy Drop" Reward Orb (+75 pts!)
// ---------------------------------------------------------------------------
@Composable
fun VijayDailyEnergyDropCard(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val scope = rememberCoroutineScope()
    val claimed = "vijay_daily_energy_drop" in store.claimedBonusIds
    val spinAngle = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "orb_idle")
    val idleGlow by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "orb_pulse",
    )

    EraCard(modifier = modifier, highlightBorder = !claimed) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Animated cyber spinning energy ring
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .scale(if (claimed) 1f else idleGlow),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rot = spinAngle.value
                    drawArc(
                        color = tokens.primary,
                        startAngle = rot,
                        sweepAngle = 220f,
                        useCenter = false,
                        style = Stroke(width = 7f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = tokens.secondary,
                        startAngle = -rot * 1.4f + 45f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(10f, 10f),
                        size = Size(size.width - 20f, size.height - 20f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = if (claimed) "✓" else "+75",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (claimed) tokens.success else tokens.primary,
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (claimed) "DAILY SURGE CLAIMED" else "DAILY URJA ENERGY DROP",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (claimed) tokens.success else tokens.secondary,
                )
                Text(
                    text = if (claimed) "Solar Surge (+75 pts) Unlocked!" else "Spin the Reactor for +75 Pts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = tokens.onBackground,
                )
                Text(
                    text = if (claimed) {
                        "Added to your Points Table & Leaderboard."
                    } else {
                        "Tap below to charge the VIJAY arena core and claim your daily bonus."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tokens.onSurfaceMuted,
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        if (!spinning && !claimed) {
                            spinning = true
                            scope.launch {
                                spinAngle.animateTo(
                                    targetValue = spinAngle.value + 1080f,
                                    animationSpec = tween(1050, easing = FastOutSlowInEasing),
                                )
                                store.claimInteractiveBonus(
                                    bonusId = "vijay_daily_energy_drop",
                                    title = "VIJAY Solar Energy Drop",
                                    detail = "Charged the Daily VIJAY Reactor Orb",
                                    points = 75,
                                )
                                spinning = false
                            }
                        }
                    },
                    enabled = !claimed && !spinning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.primary,
                        contentColor = tokens.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                ) {
                    Text(
                        text = when {
                            claimed -> "Claimed Today ✓"
                            spinning -> "Charging Core..."
                            else -> "SPIN & CLAIM +75 PTS"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    )
                }
            }
        }
    }
}
