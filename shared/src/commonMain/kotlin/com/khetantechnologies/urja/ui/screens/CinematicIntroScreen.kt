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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
import urjaapp.shared.generated.resources.city_fpv_01
import urjaapp.shared.generated.resources.city_fpv_01_b
import urjaapp.shared.generated.resources.city_fpv_01_c
import urjaapp.shared.generated.resources.city_fpv_02
import urjaapp.shared.generated.resources.city_fpv_02_b
import urjaapp.shared.generated.resources.city_fpv_02_c
import urjaapp.shared.generated.resources.city_fpv_03
import urjaapp.shared.generated.resources.city_fpv_03_b
import urjaapp.shared.generated.resources.city_fpv_03_c
import urjaapp.shared.generated.resources.city_fpv_04
import urjaapp.shared.generated.resources.city_fpv_04_b
import urjaapp.shared.generated.resources.city_fpv_04_c
import urjaapp.shared.generated.resources.city_fpv_05
import urjaapp.shared.generated.resources.city_fpv_05_b
import urjaapp.shared.generated.resources.city_fpv_05_c
import urjaapp.shared.generated.resources.city_fpv_06
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Real-World **City FPV Time-Evolution Experience** for URJA 2027.
 *
 * - Flies continuously FORWARD at 60fps straight down an aligned one-point-perspective Indian city
 *   avenue (`TransformOrigin(0.50f, 0.48f)`) as architecture, lighting, sports, and sports-tech
 *   transform across centuries in real time:
 *   `3000 BCE · Ancient City Akhada` -> `1950–1983 · Heritage Town Maidan` ->
 *   `2000–2015 · Metro City Streets` -> `2018–2024 · Olympic City Arena` ->
 *   `2027 · Smart City Boulevard` -> `TIET Patiala Night Skyline Finale`.
 * - Each next era physically erupts straight out of the avenue vanishing point while the current
 *   city walls rush past the camera edges with glowing time-warp wavefronts & AR telemetry.
 * - Full live interactivity:
 *   - Drag LEFT / RIGHT to bank, roll & weave down the avenue in real FPV.
 *   - Drag UP / DOWN to scrub TIME forward (`3000 BCE -> 2027`) or rewind through history.
 *   - Tap any of the 5 Era Time-Jump chips to hyper-warp directly to that century.
 *   - Toggle `WIDE` / `HYPER` FOV lens, `HOVER` / `FLY`, `1×` / `2× TURBO`, tap the AR Sports-Tech
 *     target or `CAPTURE` shutter to record evolution cards & earn +40 URJA points.
 *   - Switch 1-tap between `LIVE FPV` and full-audio `FILM REEL` (`urja_intro.mp4`), or enjoy
 *     calm crest reveal under Reduced Motion.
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
    var cinemaFilmMode by rememberSaveable { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var useCalmFallback by remember { mutableStateOf(reducedMotion) }
    var skipVisible by remember { mutableStateOf(isReplayTour) }
    var completed by remember { mutableStateOf(false) }

    // Interactive City FPV forward flight & time-evolution state
    var timeProgress by remember { mutableFloatStateOf(0f) } // 0f = 3000 BCE, 1f = TIET Patiala Skyline
    var targetJumpProgress by remember { mutableStateOf<Float?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var turboBoost by remember { mutableStateOf(false) }
    var hyperFov by remember { mutableStateOf(false) }
    var isUserDragging by remember { mutableStateOf(false) }
    var userInteracted by remember { mutableStateOf(isReplayTour) }
    var userSteer by remember { mutableFloatStateOf(0f) } // -1f..1f live left/right FPV bank & yaw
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

    // Unlock Skip/Back button quickly on cold launch & fade gesture hint cleanly
    LaunchedEffect(Unit) {
        if (!isReplayTour) {
            delay(1_000L)
            skipVisible = true
        }
        delay(4_500L)
        hintVisible = false
    }

    // Calm reduced-motion fallback auto-exit
    LaunchedEffect(useCalmFallback) {
        if (useCalmFallback) {
            delay(2_000L)
            finishOnce()
        }
    }

    // Auto-dismiss recorded telemetry card after 3.4s while flying (stays open while hovering!)
    LaunchedEffect(inspectedMilestone, isPaused) {
        if (inspectedMilestone != null && !isPaused) {
            delay(3_400L)
            inspectedMilestone = null
        }
    }

    // 60FPS VSync-driven continuous forward City FPV time-evolution engine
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

                if (shutterFlash > 0f) {
                    shutterFlash = (shutterFlash - dt * 3.8f).coerceAtLeast(0f)
                }

                // Spring FPV roll/steer stick smoothly back to level horizon on release
                if (!isUserDragging && abs(userSteer) > 0.002f) {
                    userSteer *= (1f - (dt * 6.5f).coerceAtMost(0.9f))
                    if (abs(userSteer) < 0.005f) userSteer = 0f
                }

                // Handle silky time-warp jump when user taps an era year button
                val jumpTarget = targetJumpProgress
                if (jumpTarget != null) {
                    val diff = jumpTarget - timeProgress
                    if (abs(diff) < 0.005f) {
                        timeProgress = jumpTarget
                        targetJumpProgress = null
                    } else {
                        timeProgress = (timeProgress + diff * (dt * 8.0f).coerceAtMost(0.45f)).coerceIn(0f, 1f)
                    }
                } else if (!isPaused && !isUserDragging) {
                    val baseRate = if (turboBoost) 0.150f else 0.082f
                    if (timeProgress < 1f) {
                        timeProgress = (timeProgress + baseRate * dt).coerceAtMost(1f)
                        finaleHoldSec = 0f
                    } else {
                        finaleHoldSec += dt
                        if (!userInteracted && !isReplayTour && finaleHoldSec >= 2.8f) {
                            finishOnce()
                        }
                    }
                }
            }
        }
    }

    val activeMilestone = remember(timeProgress) {
        DroneJourneyCatalog.resolveActiveMilestone(timeProgress)
    }
    val chronometerYear = remember(timeProgress) {
        DroneJourneyCatalog.formatChronometerYear(timeProgress)
    }
    val accentColor = Color(activeMilestone.accentHex)
    val inFinale = timeProgress >= DroneJourneyCatalog.CITY_EVOLUTION_END

    val animatedFovBoost by animateFloatAsState(
        targetValue = if (hyperFov) 1.16f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "city_fpv_fov",
    )
    val animatedTurboBoost by animateFloatAsState(
        targetValue = if (turboBoost) 1.06f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "city_fpv_turbo",
    )

    // Smooth forward City FPV banking weave + live user steering roll
    val autoBankDeg = if (inFinale || isPaused) 0f else (sin(elapsedSec * 1.95f) * 3.8f)
    val effectiveRollDeg = autoBankDeg + userSteer * (if (hyperFov) 13.5f else 10.5f)
    val effectiveYawDeg = -userSteer * (if (hyperFov) 8.5f else 5.5f)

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
                // LIVE 60FPS FORWARD-FLYING ONE-POINT-PERSPECTIVE CITY FPV TIME-EVOLUTION
                // =========================================================================
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val density = LocalDensity.current
                    val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    val eraActionSequences = remember {
                        listOf(
                            listOf(Res.drawable.city_fpv_01, Res.drawable.city_fpv_01_b, Res.drawable.city_fpv_01_c),
                            listOf(Res.drawable.city_fpv_02, Res.drawable.city_fpv_02_b, Res.drawable.city_fpv_02_c),
                            listOf(Res.drawable.city_fpv_03, Res.drawable.city_fpv_03_b, Res.drawable.city_fpv_03_c),
                            listOf(Res.drawable.city_fpv_04, Res.drawable.city_fpv_04_b, Res.drawable.city_fpv_04_c),
                            listOf(Res.drawable.city_fpv_05, Res.drawable.city_fpv_05_b, Res.drawable.city_fpv_05_c),
                        )
                    }
                    val cityPlates = remember {
                        listOf(
                            Res.drawable.city_fpv_01,
                            Res.drawable.city_fpv_02,
                            Res.drawable.city_fpv_03,
                            Res.drawable.city_fpv_04,
                            Res.drawable.city_fpv_05,
                            Res.drawable.city_fpv_06,
                        )
                    }

                    // Resolve exact forward-zoom & vanishing-point time-morph state!
                    val cityNorm = (timeProgress / DroneJourneyCatalog.CITY_EVOLUTION_END).coerceIn(0f, 1f)
                    val segFloat = cityNorm * 5f
                    val eraIdx = if (inFinale) 5 else segFloat.toInt().coerceIn(0, 4)
                    val uInEra = if (inFinale) {
                        ((timeProgress - DroneJourneyCatalog.CITY_EVOLUTION_END) /
                            (1f - DroneJourneyCatalog.CITY_EVOLUTION_END)).coerceIn(0f, 1f)
                    } else {
                        (segFloat - eraIdx).coerceIn(0f, 1f)
                    }

                    // Vanishing-point radial emergence window during the last 32% of each city avenue!
                    val morphStart = 0.68f
                    val inMorph = !inFinale && uInEra >= morphStart
                    val morphU = if (inMorph) ((uInEra - morphStart) / (1f - morphStart)).coerceIn(0f, 1f) else 0f
                    val morphSmooth = morphU * morphU * (3f - 2f * morphU)
                    val morphPeak = if (inMorph) sin(morphU * PI.toFloat()) else 0f

                    val lensScale = animatedFovBoost * animatedTurboBoost
                    val swayX = -userSteer * viewportW * 0.085f +
                        (if (inFinale || isPaused) 0f else sin(elapsedSec * 1.7f) * viewportW * 0.014f)
                    val swayY = if (inFinale || isPaused) 0f else cos(elapsedSec * 1.45f) * viewportH * 0.008f
                    val vpOrigin = remember { TransformOrigin(0.50f, 0.48f) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(viewportW, viewportH) {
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
                                        // Drag left/right banks & weaves down the evolving avenue!
                                        userSteer = (userSteer + dragAmount.x / (viewportW * 0.40f)).coerceIn(-1f, 1f)
                                        // Drag UP flies forward into the future; drag DOWN rewinds centuries!
                                        val deltaTime = -dragAmount.y / (viewportH * 0.85f)
                                        timeProgress = (timeProgress + deltaTime).coerceIn(0f, 1f)
                                    },
                                )
                            },
                    ) {
                        if (!inFinale) {
                            // LAYER A: Active City Avenue with LIVE multi-pose moving athletes (Pose A -> B -> C)!
                            val curZoom = (1.10f + 0.46f * uInEra + 0.28f * morphU * morphU) * lensScale
                            val seq = eraActionSequences[eraIdx]
                            // Continuously animate athlete poses across A -> B -> C (even gently looping while hovering!)
                            val actionPos = if (isPaused) {
                                (sin(elapsedSec * 1.6f) * 0.5f + 0.5f) * 2f
                            } else {
                                (uInEra * 2.15f).coerceIn(0f, 2f)
                            }
                            val poseAIdx = actionPos.toInt().coerceIn(0, 1)
                            val poseBIdx = (poseAIdx + 1).coerceIn(0, 2)
                            val poseBlend = (actionPos - poseAIdx).coerceIn(0f, 1f)

                            val fpvLayerMod = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    transformOrigin = vpOrigin
                                    scaleX = curZoom
                                    scaleY = curZoom
                                    translationX = swayX
                                    translationY = swayY
                                    rotationZ = effectiveRollDeg
                                    rotationY = effectiveYawDeg
                                    cameraDistance = 14f * density.density
                                }
                            Image(
                                painter = painterResource(seq[poseAIdx]),
                                contentDescription = activeMilestone.locationTitle,
                                contentScale = ContentScale.Crop,
                                modifier = fpvLayerMod,
                            )
                            if (poseBlend > 0.02f) {
                                Image(
                                    painter = painterResource(seq[poseBIdx]),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = fpvLayerMod.graphicsLayer { alpha = poseBlend },
                                )
                            }

                            // LAYER B: Next Century erupting straight out of the avenue vanishing point!
                            if (inMorph) {
                                val nextIdx = (eraIdx + 1).coerceAtMost(5)
                                val nextZoom = if (nextIdx < 5) {
                                    (0.84f + 0.30f * morphSmooth) * lensScale
                                } else {
                                    1.26f - 0.12f * morphSmooth
                                }
                                val apertureShape = remember(morphSmooth) {
                                    VanishingPointApertureShape(progress = morphSmooth)
                                }
                                Image(
                                    painter = painterResource(cityPlates[nextIdx]),
                                    contentDescription = "Emerging future city era",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            transformOrigin = vpOrigin
                                            scaleX = nextZoom
                                            scaleY = nextZoom
                                            translationX = swayX * (1f - 0.35f * morphSmooth)
                                            translationY = swayY * (1f - 0.35f * morphSmooth)
                                            rotationZ = effectiveRollDeg * (1f - 0.35f * morphSmooth)
                                            rotationY = effectiveYawDeg * (1f - 0.35f * morphSmooth)
                                            alpha = (morphSmooth * 1.15f).coerceIn(0f, 1f)
                                            clip = morphSmooth < 0.96f
                                            shape = apertureShape
                                            cameraDistance = 14f * density.density
                                        },
                                )
                            }
                        } else {
                            // LAYER C: TIET Patiala Night Campus Skyline High-Altitude Finale!
                            val finaleZoom = 1.18f - 0.14f * (1f - (1f - uInEra) * (1f - uInEra))
                            Image(
                                painter = painterResource(cityPlates[5]),
                                contentDescription = "TIET Patiala URJA 2027 Night Skyline",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        transformOrigin = vpOrigin
                                        scaleX = finaleZoom
                                        scaleY = finaleZoom
                                        translationX = swayX * 0.45f
                                        rotationZ = userSteer * 4f
                                    },
                            )
                        }

                        // 2) Multi-Layer 60FPS City FPV Optical-Flow Streaks, Time-Warp Wavefront, AR Hawk-Eye & Reticle
                        CityFpvAtmosphereAndArCanvas(
                            eraIdx = eraIdx,
                            uInEra = uInEra,
                            morphProgress = morphSmooth,
                            morphPeak = morphPeak,
                            elapsedSec = elapsedSec,
                            rollDeg = effectiveRollDeg,
                            speedFactor = (if (turboBoost) 1.6f else 1.0f) * (if (hyperFov) 1.25f else 1.0f),
                            accentColor = accentColor,
                            shutterFlash = shutterFlash,
                            inFinale = inFinale,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // 3) Floating Center-Avenue Interactive AR Target Beacon (tap to capture sports-tech era!)
                        if (!inFinale && activeMilestone.scannable && morphU < 0.72f) {
                            val isRecorded = activeMilestone.id in recordedIds
                            val isFocused = inspectedMilestone?.id == activeMilestone.id
                            val beaconAlpha = (1f - ((morphU - 0.35f) / 0.37f).coerceIn(0f, 1f))
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 64.dp)
                                    .graphicsLayer {
                                        translationX = swayX * 0.55f
                                        alpha = beaconAlpha
                                    },
                            ) {
                                InteractiveArBeaconPill(
                                    milestone = activeMilestone,
                                    isRecorded = isRecorded,
                                    isFocused = isFocused,
                                    pulsePhase = elapsedSec,
                                    onTap = { recordMilestone(activeMilestone) },
                                )
                            }
                        }

                        // 4) High-Altitude TIET Patiala Night Skyline Grand Finale Overlay
                        AnimatedVisibility(
                            visible = inFinale,
                            enter = fadeIn(tween(420)),
                            exit = fadeOut(tween(220)),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            CityFpvFinaleOverlay(
                                recordedCount = recordedIds.size,
                                totalScannable = DroneJourneyCatalog.scannableMilestones.size,
                                aerialBonusClaimed = aerialBonusClaimed || recordedIds.size >= 3,
                                elapsedSec = elapsedSec,
                                onFlyAgain = {
                                    userInteracted = true
                                    timeProgress = 0f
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
        // TOP SAFE-MARGIN CITY FPV TELEMETRY + ROLLING CHRONOMETER YEAR HUD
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
                    if (!cinemaFilmMode) {
                        val altM = DroneJourneyCatalog.computeAltitudeMeters(timeProgress, hyperFov)
                        val spdKmh = DroneJourneyCatalog.computeSpeedKmh(timeProgress, isPaused, turboBoost)
                        val heading = DroneJourneyCatalog.computeCompassHeading(userSteer)
                        val recBlink = ((elapsedSec * 2.6f).toInt() % 2) == 0

                        Surface(
                            color = Color(0xCC090C14),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.48f)),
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
                                        text = "CITY FPV ${formatRecClock(elapsedSec)}  •  ${recordedIds.size}/${DroneJourneyCatalog.scannableMilestones.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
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
                                text = if (!cinemaFilmMode) "FILM REEL" else "LIVE FPV",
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

                // Rolling Time-Evolution Chronometer Badge (`3000 BCE` -> `2027`) + Evolution Progress Rail
                if (!cinemaFilmMode && !inFinale) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = Color(0xC8080C16),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.78f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = chronometerYear,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    letterSpacing = 1.4.sp,
                                ),
                                color = Color(0xFFFFF8E8),
                            )
                            Spacer(Modifier.height(3.dp))
                            // Slim glowing time-evolution progress rail
                            Box(
                                modifier = Modifier
                                    .width(146.dp)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.20f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((timeProgress / DroneJourneyCatalog.CITY_EVOLUTION_END).coerceIn(0.03f, 1f))
                                        .height(3.5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor),
                                )
                            }
                        }
                    }
                }

                // Subtle interactive gesture cue during first 4.5 seconds
                AnimatedVisibility(
                    visible = !cinemaFilmMode && hintVisible && !inFinale,
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(400)),
                ) {
                    Surface(
                        color = Color(0xB8090C14),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = "SWIPE UP/DOWN TO SCRUB TIME  •  LEFT/RIGHT TO BANK FPV",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                            ),
                            color = Color(0xFFEAF4FF),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // =========================================================================
        // BOTTOM SAFE-MARGIN CITY FPV PILOT COCKPIT & TIME-EVOLUTION CONTROLS
        // =========================================================================
        if (!useCalmFallback && !cinemaFilmMode && !inFinale) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xC406080F), Color(0xEE05070D)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Recorded Evolution Telemetry Pop-up Card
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

                // Live City Era & Sports-Tech Evolution Strip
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

                // 5-Century Interactive Time-Jump Dock (tap any era year to warp straight there!)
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
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isDone) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80)),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
                                Text(
                                    text = stop.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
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

                // Compact Tactile City FPV Pilot Deck: WIDE/HYPER • HOVER/FLY • 1x/2x TURBO • ● CAPTURE
                Row(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PilotToggleChip(
                        label = if (hyperFov) "HYPER FOV" else "WIDE FPV",
                        highlighted = hyperFov,
                        accent = Color(0xFF38D4FF),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            hyperFov = !hyperFov
                        },
                    )
                    PilotToggleChip(
                        label = if (isPaused) "FLY" else "HOVER",
                        highlighted = isPaused,
                        accent = Color(0xFFF6C85F),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            isPaused = !isPaused
                        },
                    )
                    PilotToggleChip(
                        label = if (turboBoost) "2× WARP" else "1× TIME",
                        highlighted = turboBoost,
                        accent = Color(0xFFFF8A1F),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            userInteracted = true
                            turboBoost = !turboBoost
                            if (turboBoost) isPaused = false
                        },
                    )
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

/**
 * Circular radial aperture expanding directly out of the City FPV avenue vanishing point `(50% X, 48% Y)`
 * so the next historical era literally materializes down the horizon and sweeps outward over the old city walls!
 */
private class VanishingPointApertureShape(
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cx = size.width * 0.50f
        val cy = size.height * 0.48f
        val maxR = hypot(size.width, size.height) * 0.68f
        val r = (maxR * (0.06f + 1.04f * progress.coerceIn(0f, 1f))).coerceAtLeast(8f)
        val path = Path().apply {
            addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        }
        return Outline.Generic(path)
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
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlighted) Color.White else Color(0xFFD1DDEA),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 9.dp),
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
    val pulse = 0.95f + 0.07f * sin(pulsePhase * 5.2f)
    Surface(
        color = Color(0xD9070B14),
        shape = RoundedCornerShape(50),
        border = BorderStroke(if (isFocused) 2.dp else 1.4.dp, accent),
        modifier = Modifier
            .widthIn(min = 172.dp, max = 224.dp)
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
                    text = if (isRecorded) "ERA CAPTURED ✓" else "TAP TO RECORD ERA",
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
private fun CityFpvAtmosphereAndArCanvas(
    eraIdx: Int,
    uInEra: Float,
    morphProgress: Float,
    morphPeak: Float,
    elapsedSec: Float,
    rollDeg: Float,
    speedFactor: Float,
    accentColor: Color,
    shutterFlash: Float,
    inFinale: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val vpX = w * 0.50f
        val vpY = h * 0.48f
        val maxDiag = hypot(w, h) * 0.68f

        // 1) Continuous Forward Radial Speed-Streaks radiating from the City FPV vanishing point!
        if (!inFinale) {
            val streakCount = if (speedFactor > 1.3f) 24 else 14
            for (i in 0 until streakCount) {
                val angle = (i / streakCount.toFloat()) * 2f * PI.toFloat() + (eraIdx * 0.19f)
                val phase = (elapsedSec * (1.15f * speedFactor) + i * 0.31f) % 1f
                val r0 = maxDiag * (0.24f + phase * 0.46f)
                val len = maxDiag * (0.08f + 0.14f * morphPeak + 0.06f * (speedFactor - 1f))
                val r1 = r0 + len
                val alpha = ((1f - phase) * (0.14f + 0.24f * morphPeak + 0.16f * (speedFactor - 1f).coerceAtLeast(0f)))
                    .coerceIn(0f, 0.55f)
                drawLine(
                    color = accentColor.copy(alpha = alpha),
                    start = Offset(vpX + cos(angle) * r0, vpY + sin(angle) * r0),
                    end = Offset(vpX + cos(angle) * r1, vpY + sin(angle) * r1),
                    strokeWidth = 2.0f + 1.5f * morphPeak,
                    cap = StrokeCap.Round,
                )
            }
        }

        // 2) Luminous Advancing Time-Evolution Wavefront Ring right along the expanding radial morph edge!
        if (morphPeak > 0.02f && !inFinale) {
            val waveR = maxDiag * (0.06f + 1.04f * morphProgress)
            val waveTint = if (eraIdx < 2) Color(0xFFFFD88A) else Color(0xFF5AE8FF)
            drawCircle(
                brush = Brush.radialGradient(
                    0.78f to Color.Transparent,
                    0.92f to waveTint.copy(alpha = 0.34f * morphPeak),
                    1.00f to Color.Transparent,
                    center = Offset(vpX, vpY),
                    radius = (waveR + 44f).coerceAtLeast(24f),
                ),
                radius = (waveR + 44f).coerceAtLeast(24f),
                center = Offset(vpX, vpY),
            )
            drawCircle(
                color = waveTint.copy(alpha = 0.52f * morphPeak),
                radius = waveR.coerceAtLeast(8f),
                center = Offset(vpX, vpY),
                style = Stroke(width = 4.5f * morphPeak),
            )
        }

        // 3) Live Olympic City Arena Broadcast AR: Animated Cyan Hawk-Eye Arc across the 8-Lane Track!
        if (eraIdx == 3 && !inFinale) {
            val env = (1f - abs(uInEra - 0.45f) / 0.45f).coerceIn(0.25f, 1f)
            val sweep = (elapsedSec * 0.72f) % 1f
            val path = Path()
            val steps = 22
            var tip = Offset(w * 0.18f, h * 0.66f)
            for (k in 0..steps) {
                val s = (k / steps.toFloat()) * sweep.coerceAtLeast(0.08f)
                val px = w * (0.18f + 0.64f * s)
                val py = h * (0.68f - 0.14f * sin(s * PI.toFloat()))
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                tip = Offset(px, py)
            }
            drawPath(path, color = Color(0xFF00E5FF).copy(alpha = 0.74f * env), style = Stroke(width = 6.5f, cap = StrokeCap.Round))
            drawPath(path, color = Color.White.copy(alpha = 0.90f * env), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.32f * env), radius = 16f, center = tip)
            drawCircle(Color(0xFFFFD54F).copy(alpha = 0.95f * env), radius = 5.5f, center = tip)
        }

        // 4) Live 2027 Smart City AR: Pulsing Biometric Radar Rings over the Smart-Glass Boulevard!
        if (eraIdx == 4 && !inFinale) {
            val pulse = (elapsedSec * 0.95f) % 1f
            val ringCenter = Offset(w * 0.50f, h * 0.68f)
            drawOval(
                color = Color(0xFF00E5FF).copy(alpha = (1f - pulse) * 0.72f),
                topLeft = Offset(ringCenter.x - (38f + pulse * 72f), ringCenter.y - (16f + pulse * 30f)),
                size = Size((38f + pulse * 72f) * 2f, (16f + pulse * 30f) * 2f),
                style = Stroke(width = 2.6f),
            )
            drawOval(
                color = Color(0xFFFF9A2A).copy(alpha = 0.64f),
                topLeft = Offset(ringCenter.x - 32f, ringCenter.y - 13f),
                size = Size(64f, 26f),
                style = Stroke(width = 2f),
            )
        }

        // 5) FPV Banking Artificial Horizon Reticle centered directly on the Avenue Vanishing Point
        if (!inFinale) {
            val rad = rollDeg * PI.toFloat() / 180f
            val rc = cos(rad)
            val rs = sin(rad)
            val innerR = 34f
            val outerR = 58f
            for (side in listOf(-1f, 1f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.44f),
                    start = Offset(vpX + side * innerR * rc, vpY + side * innerR * rs),
                    end = Offset(vpX + side * outerR * rc, vpY + side * outerR * rs),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(
                color = accentColor.copy(alpha = 0.62f),
                radius = 4.5f,
                center = Offset(vpX, vpY),
                style = Stroke(width = 2f),
            )
        }

        // 6) Crisp Camera Shutter Flash on Era Capture
        if (shutterFlash > 0.01f) {
            drawRect(color = Color.White.copy(alpha = shutterFlash * 0.45f))
        }
    }
}

@Composable
private fun CityFpvFinaleOverlay(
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
                    0.46f to Color(0x52060812),
                    0.75f to Color(0x20060812),
                    1f to Color(0xDC05070E),
                ),
            ),
    ) {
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
                text = "CITY FPV  •  EVOLUTION OF SPORTS",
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
                        "CITY FPV SCOUT UNLOCKED  •  +$DRONE_SCOUT_BONUS_POINTS URJA PTS ✓"
                    } else {
                        "CAPTURED $recordedCount/$totalScannable ERAS  •  FLY AGAIN TO SCAN ALL 5"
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
                text = "City FPV • Evolution of Sports\nAADI  •  VIRASAT  •  UDAAN  •  VIJAY",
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
