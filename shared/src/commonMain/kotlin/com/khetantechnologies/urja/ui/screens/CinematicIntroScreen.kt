package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.NativeSplashVideoPlayer
import com.khetantechnologies.urja.model.DRONE_SCOUT_BONUS_POINTS
import com.khetantechnologies.urja.model.DroneJourneyCatalog
import com.khetantechnologies.urja.model.DroneMilestone
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import com.khetantechnologies.urja.ui.components.UrjaIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.drone_world_01
import urjaapp.shared.generated.resources.drone_world_02
import urjaapp.shared.generated.resources.drone_world_03
import urjaapp.shared.generated.resources.drone_world_04
import urjaapp.shared.generated.resources.drone_world_05
import urjaapp.shared.generated.resources.drone_world_06
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Real-World Travelling Drone Experience for URJA 2027 ("From Villages to Smart Arenas").
 *
 * - Flies continuously at 60fps over a seamless 6-tile photorealistic Indian sports corridor:
 *   Village Akhada (Kushti & Kabaddi) -> Town Maidans (Hockey & Cricket) ->
 *   City Rooftops & Gullys (Futsal, Hoops, Street Cricket) ->
 *   Olympic Stadium (8-Lane Track, 4K Spider-Cam & Hawk-Eye AR) ->
 *   2027 Smart Arena (Smart-Glass Courts, Drone Cams & AI Biometrics) ->
 *   TIET Patiala Night Campus Finale.
 * - Full live interactivity: drag horizontally to steer & bank the flying drone, drag vertically
 *   or tap any stop on the Flight Radar to fly to any era, toggle FPV 3D vs Top-Down gimbal pitch,
 *   engage 2x Turbo boost, pause mid-air to inspect, or tap AR Sport-Tech Beacons / REC shutter
 *   to record sports-tech evolution cards and earn +40 URJA points.
 * - Includes 1-tap switch to Full Cinema Film mode (`urja_intro.mp4` with stereo drone audio)
 *   and honors Reduced Motion accessibility with a calm crest reveal.
 */
@Composable
fun CinematicIntroScreen(
    reducedMotion: Boolean,
    isReplayTour: Boolean = false,
    aerialBonusClaimed: Boolean = false,
    onClaimAerialBonus: () -> Unit = {},
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var cinemaFilmMode by rememberSaveable { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var useCalmFallback by remember { mutableStateOf(reducedMotion) }
    var skipVisible by remember { mutableStateOf(isReplayTour) }
    var completed by remember { mutableStateOf(false) }

    // Interactive drone flight state
    var flightProgress by remember { mutableFloatStateOf(0f) } // 0f = Village Akhada, 1f = Patiala Night Campus
    var targetJumpProgress by remember { mutableStateOf<Float?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var turboBoost by remember { mutableStateOf(false) }
    var topDownView by remember { mutableStateOf(false) }
    var isUserDragging by remember { mutableStateOf(false) }
    var userInteracted by remember { mutableStateOf(isReplayTour) }
    var userSteer by remember { mutableFloatStateOf(0f) } // -1f..1f live left/right bank steering
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var shutterFlash by remember { mutableFloatStateOf(0f) }
    var hintVisible by remember { mutableStateOf(true) }

    // Interactive sports-tech recording & scanning state
    var recordedIds by remember { mutableStateOf(setOf<String>()) }
    var inspectedMilestone by remember { mutableStateOf<DroneMilestone?>(null) }
    var finaleHoldSec by remember { mutableFloatStateOf(0f) }

    fun finishOnce() {
        if (!completed) {
            completed = true
            onIntroFinished()
        }
    }

    fun recordMilestone(milestone: DroneMilestone) {
        userInteracted = true
        hintVisible = false
        shutterFlash = 1f
        inspectedMilestone = milestone
        val next = recordedIds + milestone.id
        recordedIds = next
        if (next.size >= 3 && !aerialBonusClaimed) {
            onClaimAerialBonus()
        }
    }

    // Unlock Skip/Enter button after 1s on cold launch
    LaunchedEffect(Unit) {
        if (!isReplayTour) {
            delay(1_000L)
            skipVisible = true
        }
        delay(4_200L)
        hintVisible = false
    }

    // Calm reduced-motion fallback auto-exit
    LaunchedEffect(useCalmFallback) {
        if (useCalmFallback) {
            delay(2_000L)
            finishOnce()
        }
    }

    // Auto-dismiss inspected card after 3.4s while flying (stays open while paused!)
    LaunchedEffect(inspectedMilestone, isPaused) {
        if (inspectedMilestone != null && !isPaused) {
            delay(3_400L)
            inspectedMilestone = null
        }
    }

    // 60FPS VSync-driven continuous drone flight engine
    LaunchedEffect(cinemaFilmMode, useCalmFallback) {
        if (useCalmFallback || cinemaFilmMode) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = nowNanos
                elapsedSec += dt

                // Decay camera shutter flash smoothly
                if (shutterFlash > 0f) {
                    shutterFlash = (shutterFlash - dt * 3.8f).coerceAtLeast(0f)
                }

                // Spring user steering stick smoothly back to center on release
                if (!isUserDragging && abs(userSteer) > 0.002f) {
                    userSteer *= (1f - (dt * 6.5f).coerceAtMost(0.9f))
                    if (abs(userSteer) < 0.005f) userSteer = 0f
                }

                // Handle smooth animated waypoint jump if user tapped a radar era stop
                val jumpTarget = targetJumpProgress
                if (jumpTarget != null) {
                    val diff = jumpTarget - flightProgress
                    if (abs(diff) < 0.006f) {
                        flightProgress = jumpTarget
                        targetJumpProgress = null
                    } else {
                        flightProgress = (flightProgress + diff * (dt * 7.5f).coerceAtMost(0.45f)).coerceIn(0f, 1f)
                    }
                } else if (!isPaused && !isUserDragging) {
                    val baseRate = if (turboBoost) 0.145f else 0.080f
                    if (flightProgress < 1f) {
                        flightProgress = (flightProgress + baseRate * dt).coerceAtMost(1f)
                        finaleHoldSec = 0f
                    } else {
                        finaleHoldSec += dt
                        // Hands-free cold launch gently transitions into AADI Welcome after admiring the finale
                        if (!userInteracted && !isReplayTour && finaleHoldSec >= 2.8f) {
                            finishOnce()
                        }
                    }
                }
            }
        }
    }

    val activeMilestone = remember(flightProgress) {
        DroneJourneyCatalog.resolveActiveMilestone(flightProgress)
    }
    val accentColor = Color(activeMilestone.accentHex)
    val inFinale = flightProgress >= 0.94f

    // Smooth camera gimbal tilt & zoom springs
    val targetPitchX = when {
        topDownView -> 2f
        inFinale -> 0f
        else -> 18f * (1f - ((flightProgress - 0.86f) / 0.10f).coerceIn(0f, 1f))
    }
    val animatedPitchX by animateFloatAsState(
        targetValue = targetPitchX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "drone_pitch_x",
    )
    val animatedTurboScale by animateFloatAsState(
        targetValue = if (turboBoost) 1.07f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "drone_turbo_scale",
    )

    val autoBankDeg = if (inFinale || isPaused) 0f else (sin(flightProgress * 15.5f) * 3.4f)
    val effectiveRollDeg = autoBankDeg + userSteer * 10.5f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07070B)),
    ) {
        when {
            useCalmFallback -> {
                CalmCrestFallbackView()
            }

            cinemaFilmMode -> {
                NativeSplashVideoPlayer(
                    muted = muted,
                    onCompleted = {
                        if (isReplayTour) {
                            cinemaFilmMode = false
                        } else {
                            finishOnce()
                        }
                    },
                    onFallbackNeeded = { cinemaFilmMode = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            else -> {
                // =========================================================================
                // LIVE 60FPS INTERACTIVE CONTINUOUS TRAVELLING REAL-WORLD DRONE CORRIDOR
                // =========================================================================
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val density = LocalDensity.current
                    val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    // Generous overscan width so 3D pitch + ±11° roll + steering pan NEVER exposes dark edges!
                    val worldWidthPx = maxOf(viewportW * 1.28f, viewportH * 0.78f)
                    val tileHeightPx = worldWidthPx * (1024f / 720f)
                    val totalWorldHeightPx = tileHeightPx * 6f
                    val scrollableSpanPx = (totalWorldHeightPx - viewportH).coerceAtLeast(1f)
                    // 0f = bottom (Village Akhada), 1f = top (TIET Patiala Night Campus)
                    val worldScrollY = -(1f - flightProgress) * scrollableSpanPx
                    val lateralPanPx = -userSteer * viewportW * 0.085f
                    val baseTiltScale = if (topDownView) 1.02f else 1.12f

                    // 1) Seamless 6-Tile Real-World Indian Sports Aerial Corridor with 3D Gimbal Camera
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(scrollableSpanPx, viewportW) {
                                detectDragGestures(
                                    onDragStart = {
                                        isUserDragging = true
                                        userInteracted = true
                                        hintVisible = false
                                        targetJumpProgress = null
                                    },
                                    onDragEnd = { isUserDragging = false },
                                    onDragCancel = { isUserDragging = false },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        // Drag left/right banks & steers the drone live
                                        userSteer = (userSteer + dragAmount.x / (viewportW * 0.42f)).coerceIn(-1f, 1f)
                                        // Drag down pulls terrain down (flies forward North!), drag up rewinds South
                                        val deltaProgress = dragAmount.y / (scrollableSpanPx * 0.58f)
                                        flightProgress = (flightProgress + deltaProgress).coerceIn(0f, 1f)
                                    },
                                )
                            },
                    ) {
                        val worldWidthDp = with(density) { worldWidthPx.toDp() }
                        val tileHeightDp = with(density) { tileHeightPx.toDp() }
                        val centerOffsetX = ((viewportW - worldWidthPx) * 0.5f).roundToInt()

                        Column(
                            modifier = Modifier
                                .width(worldWidthDp)
                                .offset { IntOffset(centerOffsetX, 0) }
                                .graphicsLayer {
                                    translationX = lateralPanPx
                                    translationY = worldScrollY
                                    rotationX = animatedPitchX
                                    rotationZ = effectiveRollDeg
                                    scaleX = baseTiltScale * animatedTurboScale
                                    scaleY = baseTiltScale * animatedTurboScale
                                    cameraDistance = 14f * density.density
                                },
                        ) {
                            // Top (destination) -> Bottom (start), exact 0px stitched pixel continuity!
                            val tiles = remember {
                                listOf(
                                    Res.drawable.drone_world_01,
                                    Res.drawable.drone_world_02,
                                    Res.drawable.drone_world_03,
                                    Res.drawable.drone_world_04,
                                    Res.drawable.drone_world_05,
                                    Res.drawable.drone_world_06,
                                )
                            }
                            tiles.forEachIndexed { idx, res ->
                                Image(
                                    painter = painterResource(res),
                                    contentDescription = "Real-world aerial terrain segment ${idx + 1}",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .width(worldWidthDp)
                                        .height(tileHeightDp),
                                )
                            }
                        }

                        // 2) Multi-Layer 60FPS Living Atmospheric Parallax, AR Hawk-Eye, Biometrics & Reticle
                        DroneAtmosphereAndArCanvas(
                            flightProgress = flightProgress,
                            elapsedSec = elapsedSec,
                            rollDeg = effectiveRollDeg,
                            turboBoost = turboBoost,
                            accentColor = accentColor,
                            shutterFlash = shutterFlash,
                            inFinale = inFinale,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // 3) Interactive 3D-Tracked AR Sport-Tech Target Beacons flying over real arenas!
                        if (!inFinale) {
                            DroneJourneyCatalog.scannableMilestones.forEach { milestone ->
                                // Compute milestone screen Y as it travels smoothly through the camera viewport
                                val distFromCamera = milestone.flightProgress - flightProgress
                                val normScreenY = 0.48f - distFromCamera * 3.1f
                                if (normScreenY in 0.20f..0.70f) {
                                    val isRecorded = milestone.id in recordedIds
                                    val isFocused = inspectedMilestone?.id == milestone.id
                                    val alphaFactor = (1f - abs(normScreenY - 0.45f) / 0.28f).coerceIn(0.25f, 1f)
                                    val bx = (viewportW * milestone.beaconAnchorX + lateralPanPx * 0.65f)
                                        .coerceIn(viewportW * 0.16f, viewportW * 0.84f)
                                    val by = viewportH * normScreenY

                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = (bx - 96f * density.density).roundToInt(),
                                                    y = (by - 24f * density.density).roundToInt(),
                                                )
                                            }
                                            .graphicsLayer { alpha = alphaFactor },
                                    ) {
                                        InteractiveArBeaconPill(
                                            milestone = milestone,
                                            isRecorded = isRecorded,
                                            isFocused = isFocused,
                                            pulsePhase = elapsedSec,
                                            onTap = { recordMilestone(milestone) },
                                        )
                                    }
                                }
                            }
                        }

                        // 4) High-Altitude TIET Patiala Night Campus Grand Finale Overlay
                        AnimatedVisibility(
                            visible = inFinale,
                            enter = fadeIn(tween(420)),
                            exit = fadeOut(tween(220)),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            DroneFinaleOverlay(
                                recordedCount = recordedIds.size,
                                totalScannable = DroneJourneyCatalog.scannableMilestones.size,
                                aerialBonusClaimed = aerialBonusClaimed || recordedIds.size >= 3,
                                elapsedSec = elapsedSec,
                                onFlyAgain = {
                                    userInteracted = true
                                    flightProgress = 0f
                                    finaleHoldSec = 0f
                                    isPaused = false
                                    inspectedMilestone = null
                                },
                                onEnterFest = { finishOnce() },
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // TOP SAFE-MARGIN DRONE RECORDING HUD + FILM MODE / SKIP CONTROLS
        // =========================================================================
        if (!useCalmFallback) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Live Recording Status & Telemetry Pill
                    if (!cinemaFilmMode) {
                        val altM = DroneJourneyCatalog.computeAltitudeMeters(flightProgress, topDownView)
                        val spdKmh = DroneJourneyCatalog.computeSpeedKmh(flightProgress, isPaused, turboBoost)
                        val heading = DroneJourneyCatalog.computeCompassHeading(userSteer)
                        val recBlink = ((elapsedSec * 2.6f).toInt() % 2) == 0

                        Surface(
                            color = Color(0xCC090C14),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (recBlink && !isPaused) Color(0xFFFF3B3B) else Color(0xFF7A2222)),
                                    )
                                    Text(
                                        text = "REC ${formatRecClock(elapsedSec)}  •  ${recordedIds.size}/${DroneJourneyCatalog.scannableMilestones.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                        ),
                                        color = Color(0xFFF6F9FF),
                                    )
                                }
                                Text(
                                    text = "ALT ${altM}m  |  ${spdKmh}km/h  |  HDG ${heading.toString().padStart(3, '0')}°",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                    ),
                                    color = accentColor,
                                )
                            }
                        }
                    } else {
                        // Cinema Film Mode Sound Toggle
                        Surface(
                            color = Color(0xCC0D0E14),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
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

                    // Right Controls: Mode Switch (LIVE PILOT <-> FILM) + Skip / Enter
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = Color(0xCC0D101B),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.55f)),
                            modifier = Modifier.clickable {
                                userInteracted = true
                                cinemaFilmMode = !cinemaFilmMode
                            },
                        ) {
                            Text(
                                text = if (!cinemaFilmMode) "FILM REEL" else "LIVE PILOT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color(0xFF7BE8FF),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            )
                        }

                        AnimatedVisibility(
                            visible = skipVisible,
                            enter = fadeIn(tween(240)),
                            exit = fadeOut(tween(180)),
                        ) {
                            Surface(
                                color = Color(0xE010121B),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.2.dp, Color(0xFFFF8A1F).copy(alpha = 0.88f)),
                                modifier = Modifier.clickable { finishOnce() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isReplayTour) "Back" else "Skip",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = Color.White,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = UrjaIcons.Play,
                                        contentDescription = "Continue to URJA",
                                        tint = Color(0xFFFF8A1F),
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle interactive steering hint during first 4 seconds
                AnimatedVisibility(
                    visible = !cinemaFilmMode && hintVisible && !inFinale,
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(400)),
                ) {
                    Surface(
                        color = Color(0xB8090C14),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text(
                            text = "DRAG TO STEER DRONE  •  TAP AR BEACONS TO RECORD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                            ),
                            color = Color(0xFFEAF4FF),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        // =========================================================================
        // BOTTOM SAFE-MARGIN INTERACTIVE PILOT COCKPIT & EVOLUTION TELEMETRY CARD
        // =========================================================================
        if (!useCalmFallback && !cinemaFilmMode && !inFinale) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xC006080F), Color(0xEB05070D)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Interactive Recorded Evolution Telemetry Pop-up Card (when user scans/records an era!)
                AnimatedVisibility(
                    visible = inspectedMilestone != null,
                    enter = fadeIn(tween(200)) + slideInVertically { it / 3 },
                    exit = fadeOut(tween(200)) + slideOutVertically { it / 3 },
                ) {
                    inspectedMilestone?.let { ms ->
                        RecordedEvolutionCard(
                            milestone = ms,
                            recordedCount = recordedIds.size,
                            totalCount = DroneJourneyCatalog.scannableMilestones.size,
                            bonusUnlocked = aerialBonusClaimed || recordedIds.size >= 3,
                            onDismiss = { inspectedMilestone = null },
                        )
                    }
                }

                // Live Location & Sports-Tech Evolution Strip (always tells you what the drone is recording!)
                Surface(
                    color = Color(0xCC0A0E18),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = activeMilestone.eraTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeMilestone.yearRange,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                ),
                                color = Color(0xFFD7E6F5),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${activeMilestone.locationTitle}  ·  ${activeMilestone.sportsLabel}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = activeMilestone.techEvolution,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = Color(0xFFB9CCE0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 5-Stop Interactive Evolution Flight Radar (tap any location to fly directly there!)
                Row(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    DroneJourneyCatalog.scannableMilestones.forEach { stop ->
                        val isCurrent = activeMilestone.id == stop.id
                        val isDone = stop.id in recordedIds
                        val stopAccent = Color(stop.accentHex)
                        Surface(
                            color = when {
                                isCurrent -> stopAccent.copy(alpha = 0.28f)
                                isDone -> Color(0xFF132A20)
                                else -> Color(0xAA0C101A)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isCurrent) 1.3.dp else 1.dp,
                                color = when {
                                    isCurrent -> stopAccent
                                    isDone -> Color(0xFF4ADE80).copy(alpha = 0.65f)
                                    else -> Color.White.copy(alpha = 0.16f)
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    userInteracted = true
                                    hintVisible = false
                                    targetJumpProgress = stop.flightProgress
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isDone) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80)),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
                                Text(
                                    text = stop.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    ),
                                    color = if (isCurrent) Color.White else Color(0xFFCBD8E6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Compact Tactile Drone Pilot Deck: FPV/TOP • PAUSE/FLY • 1x/2x TURBO • ● RECORD
                Row(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PilotToggleChip(
                        label = if (topDownView) "TOP MAP" else "FPV 3D",
                        highlighted = !topDownView,
                        accent = Color(0xFF38D4FF),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            topDownView = !topDownView
                        },
                    )
                    PilotToggleChip(
                        label = if (isPaused) "RESUME" else "HOVER",
                        highlighted = isPaused,
                        accent = Color(0xFFF6C85F),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            isPaused = !isPaused
                        },
                    )
                    PilotToggleChip(
                        label = if (turboBoost) "2× TURBO" else "1× FLY",
                        highlighted = turboBoost,
                        accent = Color(0xFFFF8A1F),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            turboBoost = !turboBoost
                            if (turboBoost) isPaused = false
                        },
                    )
                    // Red Glowing Drone REC Shutter Button
                    Surface(
                        color = Color(0xFFE52E3D),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.3.dp, Color(0xFFFFB5BD)),
                        modifier = Modifier
                            .weight(1.25f)
                            .clickable {
                                val target = if (activeMilestone.scannable) {
                                    activeMilestone
                                } else {
                                    DroneJourneyCatalog.scannableMilestones.last()
                                }
                                recordMilestone(target)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "CAPTURE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PilotToggleChip(
    label: String,
    highlighted: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (highlighted) accent.copy(alpha = 0.24f) else Color(0xB80B0F1A),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (highlighted) 1.3.dp else 1.dp,
            color = if (highlighted) accent else Color.White.copy(alpha = 0.22f),
        ),
        modifier = modifier.clickable { onClick() },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlighted) Color.White else Color(0xFFD1DDEA),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun InteractiveArBeaconPill(
    milestone: DroneMilestone,
    isRecorded: Boolean,
    isFocused: Boolean,
    pulsePhase: Float,
    onTap: () -> Unit,
) {
    val accent = if (isRecorded) Color(0xFF4ADE80) else Color(milestone.accentHex)
    val pulse = 0.94f + 0.08f * sin(pulsePhase * 5.2f)
    Surface(
        color = Color(0xD9070B14),
        shape = RoundedCornerShape(50),
        border = BorderStroke(if (isFocused) 2.dp else 1.4.dp, accent),
        modifier = Modifier
            .widthIn(min = 165.dp, max = 210.dp)
            .graphicsLayer {
                scaleX = if (isRecorded) 1f else pulse
                scaleY = if (isRecorded) 1f else pulse
            }
            .clickable { onTap() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Column {
                Text(
                    text = if (isRecorded) "RECORDED ✓" else "TAP TO SCAN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accent,
                    maxLines = 1,
                )
                Text(
                    text = milestone.locationTitle,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RecordedEvolutionCard(
    milestone: DroneMilestone,
    recordedCount: Int,
    totalCount: Int,
    bonusUnlocked: Boolean,
    onDismiss: () -> Unit,
) {
    val accent = Color(milestone.accentHex)
    Surface(
        color = Color(0xE8080D18),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, accent),
        modifier = Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .clickable { onDismiss() },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CLIP CAPTURED ✓  •  ${milestone.gpsLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color(0xFF4ADE80),
                )
                Text(
                    text = if (bonusUnlocked) "+$DRONE_SCOUT_BONUS_POINTS PTS ✓" else "$recordedCount/$totalCount SCANNED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (bonusUnlocked) Color(0xFFF6C85F) else accent,
                )
            }
            Text(
                text = "${milestone.locationTitle} (${milestone.yearRange})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )
            Text(
                text = milestone.telemetryMetric,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                ),
                color = accent,
            )
        }
    }
}

@Composable
private fun DroneAtmosphereAndArCanvas(
    flightProgress: Float,
    elapsedSec: Float,
    rollDeg: Float,
    turboBoost: Boolean,
    accentColor: Color,
    shutterFlash: Float,
    inFinale: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.46f

        // 1) Faster-parallax drifting aerial mist / cloud wisps for genuine 3D altitude sensation
        val mistTint = when {
            flightProgress < 0.35f -> Color(0xFFFFD892)
            flightProgress < 0.55f -> Color(0xFFFFB27A)
            flightProgress < 0.85f -> Color(0xFF72D8FF)
            else -> Color(0xFF4EA8FF)
        }
        for (i in 0 until 5) {
            val seed = i * 1.37f
            val py = ((flightProgress * 3.8f + i * 0.21f + elapsedSec * 0.03f) % 1.2f) * h - h * 0.1f
            val px = w * (0.18f + 0.64f * (0.5f + 0.5f * sin(seed + elapsedSec * 0.18f)))
            val rx = w * (0.28f + (i % 3) * 0.08f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(mistTint.copy(alpha = 0.11f), Color.Transparent),
                    center = Offset(px, py),
                    radius = rx,
                ),
                topLeft = Offset(px - rx, py - rx * 0.42f),
                size = Size(rx * 2f, rx * 0.84f),
            )
        }

        // 2) Kinetic airflow speed streaks during 2x Turbo boost
        if (turboBoost && !inFinale) {
            for (i in 0 until 18) {
                val angle = (i / 18f) * 2f * PI.toFloat()
                val phase = (elapsedSec * 2.4f + i * 0.27f) % 1f
                val r0 = w * (0.26f + phase * 0.34f)
                val r1 = r0 + w * 0.14f
                drawLine(
                    color = accentColor.copy(alpha = (1f - phase) * 0.36f),
                    start = Offset(cx + cos(angle) * r0, cy + sin(angle) * r0 * 1.25f),
                    end = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1 * 1.25f),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // 3) Live Olympic Stadium Broadcast AR: Crowd Camera Flashes + Animated Hawk-Eye Cyan Arc!
        if (flightProgress in 0.54f..0.77f) {
            val env = (1f - abs(flightProgress - 0.66f) / 0.12f).coerceIn(0f, 1f)
            // Sparkling crowd camera flashes
            for (i in 0 until 14) {
                val ph = sin(elapsedSec * 14f + i * 2.9f)
                if (ph > 0.78f) {
                    val fx = w * (0.08f + ((i * 73) % 84) / 100f)
                    val fy = h * (0.26f + ((i * 41) % 38) / 100f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f * env),
                        radius = 4.5f,
                        center = Offset(fx, fy),
                    )
                }
            }
            // Parabolic Hawk-Eye laser arc sweeping across the floodlit stadium pitch
            val sweep = (elapsedSec * 0.65f) % 1f
            val path = Path()
            val steps = 24
            var tip = Offset(w * 0.18f, h * 0.56f)
            for (k in 0..steps) {
                val s = (k / steps.toFloat()) * sweep.coerceAtLeast(0.08f)
                val px = w * (0.16f + 0.68f * s)
                val py = h * (0.56f - 0.15f * sin(s * PI.toFloat()))
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                tip = Offset(px, py)
            }
            drawPath(path, color = Color(0xFF00E5FF).copy(alpha = 0.72f * env), style = Stroke(width = 7f, cap = StrokeCap.Round))
            drawPath(path, color = Color.White.copy(alpha = 0.88f * env), style = Stroke(width = 2.5f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.32f * env), radius = 18f, center = tip)
            drawCircle(Color(0xFFFFD54F).copy(alpha = 0.95f * env), radius = 6f, center = tip)
        }

        // 4) Live 2027 Smart Arena AR: Pulsing Biometric Radar Rings & Autonomous Drone Blips!
        if (flightProgress in 0.76f..0.93f) {
            val env = (1f - abs(flightProgress - 0.85f) / 0.10f).coerceIn(0f, 1f)
            val pulse = (elapsedSec * 0.9f) % 1f
            val ringCenter = Offset(w * 0.62f, h * 0.56f)
            drawOval(
                color = Color(0xFF00E5FF).copy(alpha = (1f - pulse) * 0.75f * env),
                topLeft = Offset(ringCenter.x - (34f + pulse * 66f), ringCenter.y - (16f + pulse * 30f)),
                size = Size((34f + pulse * 66f) * 2f, (16f + pulse * 30f) * 2f),
                style = Stroke(width = 2.6f),
            )
            drawOval(
                color = Color(0xFFFF9A2A).copy(alpha = 0.65f * env),
                topLeft = Offset(ringCenter.x - 28f, ringCenter.y - 13f),
                size = Size(56f, 26f),
                style = Stroke(width = 2f),
            )
        }

        // 5) Banking Artificial Horizon Crosshair & Viewfinder Framing Brackets
        if (!inFinale) {
            val rad = rollDeg * PI.toFloat() / 180f
            val rc = cos(rad)
            val rs = sin(rad)
            val innerR = 36f
            val outerR = 62f
            for (side in listOf(-1f, 1f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(cx + side * innerR * rc, cy + side * innerR * rs),
                    end = Offset(cx + side * outerR * rc, cy + side * outerR * rs),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(
                color = accentColor.copy(alpha = 0.58f),
                radius = 4.5f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f),
            )
        }

        // 6) Crisp Camera Shutter Flash on Milestone Capture
        if (shutterFlash > 0.01f) {
            drawRect(color = Color.White.copy(alpha = shutterFlash * 0.45f))
        }
    }
}

@Composable
private fun DroneFinaleOverlay(
    recordedCount: Int,
    totalScannable: Int,
    aerialBonusClaimed: Boolean,
    elapsedSec: Float,
    onFlyAgain: () -> Unit,
    onEnterFest: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xB8060812),
                    0.46f to Color(0x55060812),
                    0.75f to Color(0x22060812),
                    1f to Color(0xD905070E),
                ),
            ),
    ) {
        // Upper starry-sky crest + title (leaves the glowing TIET Patiala stadium cleanly visible below!)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UrjaCrestEmblem(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer { rotationZ = sin(elapsedSec * 1.4f) * 6f },
                primaryColor = Color(0xFFFF8A1F),
                secondaryColor = Color(0xFF00E5FF),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "URJA 2027",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                ),
                color = Color(0xFFFFF8EE),
                textAlign = TextAlign.Center,
            )
            Text(
                text = "FROM VILLAGES TO SMART ARENAS",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp,
                    fontSize = 11.5.sp,
                ),
                color = Color(0xFFFFB74D),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "AADI  •  VIRASAT  •  UDAAN  •  VIJAY   |   TIET PATIALA",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color(0xFF7BE8FF),
                textAlign = TextAlign.Center,
            )
        }

        // Bottom Finale Launch Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = Color(0xCC0A101C),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)),
            ) {
                Text(
                    text = if (aerialBonusClaimed) {
                        "AERIAL SCOUT UNLOCKED  •  +$DRONE_SCOUT_BONUS_POINTS URJA PTS ✓"
                    } else {
                        "RECORDED $recordedCount/$totalScannable ERAS  •  FLY AGAIN TO SCAN ALL 5"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (aerialBonusClaimed) Color(0xFFF6C85F) else Color(0xFF9BEBFF),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = Color(0xCC0D121E),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .weight(0.9f)
                        .clickable { onFlyAgain() },
                ) {
                    Text(
                        text = "Fly Again ↺",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 13.dp),
                    )
                }

                Button(
                    onClick = onEnterFest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF8A1F),
                        contentColor = Color(0xFF0B0A10),
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f),
                ) {
                    Text(
                        text = "Enter URJA 2027 →",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CalmCrestFallbackView() {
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
                text = "From Villages to Smart Arenas\nAADI  •  VIRASAT  •  UDAAN  •  VIJAY",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF00E5FF),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatRecClock(seconds: Float): String {
    val tenths = (seconds.coerceAtLeast(0f) * 10f).roundToInt()
    val mins = (tenths / 600) % 60
    val secs = (tenths / 10) % 60
    val dec = tenths % 10
    val mm = mins.toString().padStart(2, '0')
    val ss = secs.toString().padStart(2, '0')
    return "$mm:$ss.$dec"
}
