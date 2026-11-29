package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.getPlatform
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_crater_backdrop
import urjaapp.shared.generated.resources.urja_logo_2027
import kotlin.math.PI
import kotlin.math.sin

enum class UrjaAuthCardMode {
    SIGN_IN,
    SIGN_UP,
}

private val ObsidianBg = Color(0xFF06070B)
private val CardSurface = Color(0xD80E0E16)
private val FieldFill = Color(0xFF191724)
private val FieldBorderMuted = Color(0xFF342E42)
private val GoldPrimary = Color(0xFFF3BA4E)
private val GoldBright = Color(0xFFFFDE92)
private val TerracottaAccent = Color(0xFFE06D2B)
private val SapphireAccent = Color(0xFF5CB4FF)
private val TextPrimary = Color(0xFFFFF8EE)
private val TextMuted = Color(0xFFB7AEBF)
private val ErrorCrimson = Color(0xFFFF5C6C)
private val SuccessEmerald = Color(0xFF4ADE80)
private val WarningAmber = Color(0xFFFBBF24)

/**
 * Matches the obsidian studio backdrop + dual warm-terracotta/sapphire glow + drifting golden embers
 * of the final frame of `urja_intro.mp4` for a zero-seam handoff behind the popped-up Login Card.
 */
@Composable
fun UrjaObsidianEmblemBackdrop(
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val layout = LocalUrjaLayoutInfo.current
    val viewRatio = if (layout.screenHeight.value > 0f) {
        layout.screenWidth.value / layout.screenHeight.value
    } else {
        0.56f
    }
    val drift = if (reducedMotion) {
        0.5f
    } else {
        val infinite = rememberInfiniteTransition(label = "urja_obsidian_embers")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ember_drift",
        ).value
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        // Exact pixel-matched glowing molten-gold & sapphire crater floor from the splash boom finale
        // (full 1.0 brightness + identical aspect rule as NativeSplashVideoPlayer so handoff is 100% invisible!).
        Image(
            painter = painterResource(Res.drawable.urja_crater_backdrop),
            contentDescription = null,
            contentScale = if (viewRatio > 0.62f) ContentScale.Fit else ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        )

        // Seamless horizontal obsidian edge blend on wide tablets & landscape screens
        if (layout.isLandscape) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.00f to ObsidianBg,
                            0.24f to Color.Transparent,
                            0.76f to Color.Transparent,
                            1.00f to ObsidianBg,
                        ),
                    ),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Gently rising molten-gold & sapphire embers from the shattered ground crater
            val emberCount = 26
            for (i in 0 until emberCount) {
                val seedX = ((i * 37 + 13) % 92 + 4) / 100f
                val seedY = ((i * 53 + 7) % 100) / 100f
                val speed = 0.65f + (i % 5) * 0.22f
                val yNorm = (seedY - drift * speed + 2f) % 1f
                val xWobble = sin((drift * 2.0 * PI + i * 1.1)).toFloat() * 0.015f
                val alpha = (0.18f + 0.30f * (0.5f + 0.5f * sin(drift * 6.0 * PI + i).toFloat())) *
                    (1f - kotlin.math.abs(yNorm - 0.55f) * 1.1f).coerceIn(0.15f, 1f)
                val color = if (i % 4 == 0) SapphireAccent else GoldBright
                val radius = (1.6f + (i % 3) * 1.1f).dp.toPx()
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset((seedX + xWobble) * w, yNorm * h),
                )
            }
        }
    }
}

/**
 * Synchronized Compose shockwave burst layer triggered right on the splash's 5.45s BOOM
 * so the Login Card visually explodes out of the golden-sapphire blast wave.
 */
@Composable
fun UrjaBoomShockwaveLayer(
    boomTriggered: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(boomTriggered) {
        if (boomTriggered) {
            progress.snapTo(0f)
            if (!reducedMotion) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
                )
            } else {
                progress.snapTo(1f)
            }
        }
    }

    val p = progress.value
    if (!boomTriggered || p >= 0.999f || reducedMotion) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.50f, size.height * 0.72f)
        val maxR = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 0.78f

        // Warm core ignition glow decaying rapidly
        val flashAlpha = ((1f - p * 2.4f).coerceIn(0f, 1f)) * 0.42f
        if (flashAlpha > 0.005f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GoldBright.copy(alpha = flashAlpha), Color.Transparent),
                    center = center,
                    radius = maxR * (0.35f + 0.45f * p),
                ),
                center = center,
                radius = maxR * (0.35f + 0.45f * p),
            )
        }

        // Primary golden-amber shockwave ring
        val r1 = 24.dp.toPx() + maxR * p
        val a1 = ((1f - p) * (1f - p)).coerceIn(0f, 1f) * 0.80f
        drawCircle(
            color = GoldPrimary.copy(alpha = a1),
            radius = r1,
            center = center,
            style = Stroke(width = (10f * (1f - p * 0.65f)).dp.toPx()),
        )

        // Secondary sapphire harmonic wave slightly trailing
        val p2 = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
        if (p2 > 0f) {
            val r2 = 18.dp.toPx() + maxR * 0.90f * p2
            val a2 = ((1f - p2) * (1f - p2)).coerceIn(0f, 1f) * 0.52f
            drawCircle(
                color = SapphireAccent.copy(alpha = a2),
                radius = r2,
                center = center,
                style = Stroke(width = (6f * (1f - p2 * 0.65f)).dp.toPx()),
            )
        }
    }
}

/**
 * Floating Pop-Up Login Card ("Sign In" | "Create Pass") that springs into view
 * right after the URJA'27 emblem boom instead of navigating to a separate full login page.
 */
@Composable
fun UrjaLoginPopupCard(
    store: UrjaAppStore,
    visible: Boolean,
    initialMode: UrjaAuthCardMode = UrjaAuthCardMode.SIGN_IN,
    reducedMotion: Boolean = store.reducedMotionEnabled,
    showGuestOption: Boolean = !store.isGuestMode && !store.isSignedIn,
    onDismiss: (() -> Unit)? = null,
    onReplayIntro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Auth is suspend (repository contracts), so button handlers launch into composition scope.
    val coroutineScope = rememberCoroutineScope()
    var modeName by rememberSaveable(initialMode.name) { mutableStateOf(initialMode.name) }
    val mode = if (modeName == UrjaAuthCardMode.SIGN_UP.name) {
        UrjaAuthCardMode.SIGN_UP
    } else {
        UrjaAuthCardMode.SIGN_IN
    }

    // Sign In fields
    var signInEmail by rememberSaveable { mutableStateOf("") }
    // Credentials are deliberately NOT rememberSaveable: saved instance state is persisted by the OS.
    var signInPassword by remember { mutableStateOf("") }
    var signInShowPassword by rememberSaveable { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    // Create Pass (Sign Up) fields
    var fullName by rememberSaveable { mutableStateOf("") }
    var signUpEmail by rememberSaveable { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpShowPassword by rememberSaveable { mutableStateOf(false) }
    var rollNumber by rememberSaveable { mutableStateOf("") }
    var selectedCollege by rememberSaveable { mutableStateOf(store.authRepo.participatingColleges.first()) }
    var selectedSports by remember { mutableStateOf(setOf("Cricket", "Kabaddi")) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var signUpSubmitError by remember { mutableStateOf<String?>(null) }

    // Spring pop-up physics triggered right on the BOOM!
    val scaleAnim = remember { Animatable(if (visible && reducedMotion) 1f else 0.66f) }
    val alphaAnim = remember { Animatable(if (visible && reducedMotion) 1f else 0f) }
    val slideYAnim = remember { Animatable(if (visible && reducedMotion) 0f else 1f) }

    LaunchedEffect(visible, reducedMotion) {
        if (visible) {
            if (reducedMotion) {
                scaleAnim.snapTo(1f)
                slideYAnim.snapTo(0f)
                alphaAnim.animateTo(1f, tween(220))
            } else {
                scaleAnim.snapTo(0.66f)
                alphaAnim.snapTo(0f)
                slideYAnim.snapTo(1f)
                launch {
                    alphaAnim.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                }
                launch {
                    scaleAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.60f,
                            stiffness = 380f,
                        ),
                    )
                }
                launch {
                    slideYAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = 340f,
                        ),
                    )
                }
            }
        } else {
            scaleAnim.snapTo(0.66f)
            alphaAnim.snapTo(0f)
            slideYAnim.snapTo(1f)
        }
    }

    if (!visible && alphaAnim.value <= 0.01f) return

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GoldPrimary,
        unfocusedBorderColor = FieldBorderMuted,
        focusedLabelColor = GoldPrimary,
        unfocusedLabelColor = TextMuted,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedPlaceholderColor = TextMuted.copy(alpha = 0.6f),
        unfocusedPlaceholderColor = TextMuted.copy(alpha = 0.6f),
        focusedContainerColor = FieldFill,
        unfocusedContainerColor = FieldFill,
        errorBorderColor = ErrorCrimson,
        errorLabelColor = ErrorCrimson,
        errorSupportingTextColor = ErrorCrimson,
        cursorColor = GoldPrimary,
    )

    fun submitSignIn() {
        val trimmedEmail = signInEmail.trim()
        when {
            !trimmedEmail.contains("@") -> signInError = "Enter a valid college email address."
            signInPassword.isEmpty() -> signInError = "Enter your password."
            else -> coroutineScope.launch {
                signInError = null
                store.signIn(trimmedEmail, signInPassword).onFailure {
                    // Generic message: never reveal whether the email or the password was wrong.
                    signInError = "Email or password is incorrect."
                }
            }
        }
    }

    fun submitSignUp() {
        var valid = true
        if (fullName.trim().length < 2) {
            nameError = "Enter your full name (2+ characters)."
            valid = false
        }
        if (!signUpEmail.trim().contains("@") || !signUpEmail.trim().contains(".")) {
            emailError = "Enter a valid college email."
            valid = false
        }
        if (signUpPassword.length < 6) {
            passwordError = "Password must be at least 6 characters."
            valid = false
        }
        if (valid) {
            coroutineScope.launch {
                signUpSubmitError = null
                store.signUp(
                    name = fullName,
                    email = signUpEmail,
                    password = signUpPassword,
                    college = selectedCollege,
                    rollNumber = rollNumber,
                    sports = selectedSports.toList(),
                ).onFailure { err ->
                    signUpSubmitError = err.message ?: "Unable to create pass right now."
                }
            }
        }
    }

    val slidePx = with(density) { 58.dp.toPx() }
    val cardBorderBrush = Brush.linearGradient(
        colors = listOf(
            GoldBright.copy(alpha = 0.85f),
            TerracottaAccent.copy(alpha = 0.72f),
            SapphireAccent.copy(alpha = 0.78f),
            GoldPrimary.copy(alpha = 0.75f),
        ),
    )

    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.4.dp, cardBorderBrush),
        shadowElevation = 24.dp,
        tonalElevation = 0.dp,
        modifier = modifier
            .widthIn(max = 430.dp)
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                alpha = alphaAnim.value
                translationY = slideYAnim.value * slidePx
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {}, // Consume taps inside the card so scrim doesn't dismiss it
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Luxury gold top accent pill
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(listOf(TerracottaAccent, GoldBright, SapphireAccent)),
                    ),
            )

            Spacer(Modifier.height(12.dp))

            // Header row: eyebrow + title + optional close / replay icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ऊर्जा '27  •  TIET PATIALA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        ),
                        color = GoldPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (mode == UrjaAuthCardMode.SIGN_IN) "Enter the Arena" else "Claim Athlete Pass",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp,
                        ),
                        color = TextPrimary,
                    )
                }

                if (onDismiss != null) {
                    Surface(
                        color = FieldFill,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, FieldBorderMuted),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { onDismiss() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = UrjaIcons.Close,
                                contentDescription = "Close Login Card",
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else if (onReplayIntro != null) {
                    Surface(
                        color = FieldFill,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { onReplayIntro() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = UrjaIcons.Play,
                                contentDescription = "Replay Splash Intro",
                                tint = GoldPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Intro",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Compact in-card Segmented Mode Switcher (Sign In | Create Pass)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0A10))
                    .border(1.dp, FieldBorderMuted, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    UrjaAuthCardMode.SIGN_IN to "Sign In",
                    UrjaAuthCardMode.SIGN_UP to "Create Pass",
                ).forEach { (tabMode, label) ->
                    val selected = mode == tabMode
                    Surface(
                        color = if (selected) GoldPrimary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                modeName = tabMode.name
                                signInError = null
                                signUpSubmitError = null
                            },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 13.sp,
                            ),
                            color = if (selected) Color(0xFF140D06) else TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 9.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "urja_login_card_mode",
            ) { activeMode ->
                if (activeMode == UrjaAuthCardMode.SIGN_IN) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = signInEmail,
                            onValueChange = {
                                signInEmail = it
                                signInError = null
                            },
                            label = { Text("College Email") },
                            placeholder = { Text("demo@urja2027.edu") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = signInPassword,
                            onValueChange = {
                                signInPassword = it
                                signInError = null
                            },
                            label = { Text("Password") },
                            visualTransformation = if (signInShowPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                Text(
                                    text = if (signInShowPassword) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoldPrimary,
                                    modifier = Modifier
                                        .clickable { signInShowPassword = !signInShowPassword }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitSignIn() }),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Text(
                                text = "Forgot password?",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = GoldPrimary.copy(alpha = 0.92f),
                                modifier = Modifier.clickable { showForgotDialog = true },
                            )
                        }

                        if (signInError != null) {
                            Surface(
                                color = ErrorCrimson.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = signInError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCrimson,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        Button(
                            onClick = { submitSignIn() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color(0xFF140D06),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text(
                                text = "Sign In to URJA '27",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                ),
                            )
                        }

                        // Compact Instant Demo Pass & Guest entry row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { coroutineScope.launch { store.signInWithDemoAccount() } },
                                border = BorderStroke(1.2.dp, SapphireAccent.copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                            ) {
                                Text(
                                    text = if (showGuestOption) "Demo Pass" else "One-Tap Demo Pass",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                    ),
                                    color = SapphireAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (showGuestOption) {
                                OutlinedButton(
                                    onClick = { store.continueAsGuest() },
                                    border = BorderStroke(1.dp, FieldBorderMuted),
                                    shape = RoundedCornerShape(13.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                ) {
                                    Text(
                                        text = "Guest Mode →",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                        ),
                                        color = TextPrimary.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val strengthScore = computePasswordStrength(signUpPassword)
                    val strengthLabel = when {
                        signUpPassword.isEmpty() -> ""
                        strengthScore < 2 -> "Weak — use 8+ chars with letters & digits"
                        strengthScore == 2 -> "Fair — add uppercase or a number"
                        else -> "Strong password"
                    }
                    val strengthColor = when {
                        strengthScore < 2 -> ErrorCrimson
                        strengthScore == 2 -> WarningAmber
                        else -> SuccessEmerald
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                nameError = null
                                signUpSubmitError = null
                            },
                            label = { Text("Full Name") },
                            placeholder = { Text("e.g., Kabir Singhania") },
                            isError = nameError != null,
                            supportingText = nameError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = signUpEmail,
                            onValueChange = {
                                signUpEmail = it
                                emailError = null
                                signUpSubmitError = null
                            },
                            label = { Text("College Email") },
                            placeholder = { Text("student@college.edu.in") },
                            isError = emailError != null,
                            supportingText = emailError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = signUpPassword,
                            onValueChange = {
                                signUpPassword = it
                                passwordError = null
                                signUpSubmitError = null
                            },
                            label = { Text("Password") },
                            visualTransformation = if (signUpShowPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                Text(
                                    text = if (signUpShowPassword) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoldPrimary,
                                    modifier = Modifier
                                        .clickable { signUpShowPassword = !signUpShowPassword }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            },
                            isError = passwordError != null,
                            supportingText = passwordError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Next,
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (signUpPassword.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                LinearProgressIndicator(
                                    progress = { (strengthScore / 3f).coerceIn(0.15f, 1f) },
                                    color = strengthColor,
                                    trackColor = FieldFill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.5.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                                Text(
                                    text = strengthLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = strengthColor,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = rollNumber,
                            onValueChange = { rollNumber = it },
                            label = { Text("Roll Number / Student ID (optional)") },
                            placeholder = { Text("e.g., 102403188") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitSignUp() }),
                            colors = fieldColors,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            text = "YOUR COLLEGE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = GoldPrimary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            store.authRepo.participatingColleges.forEach { college ->
                                val chosen = college == selectedCollege
                                Surface(
                                    color = if (chosen) GoldPrimary else FieldFill,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (chosen) GoldPrimary else FieldBorderMuted),
                                    modifier = Modifier.clickable { selectedCollege = college },
                                ) {
                                    Text(
                                        text = college,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.5.sp,
                                        ),
                                        color = if (chosen) Color(0xFF140D06) else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "SPORTS OF INTEREST",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = SapphireAccent,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            store.authRepo.sportsInterests.forEach { sport ->
                                val chosen = sport in selectedSports
                                Surface(
                                    color = if (chosen) SapphireAccent else FieldFill,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (chosen) SapphireAccent else FieldBorderMuted),
                                    modifier = Modifier.clickable {
                                        selectedSports = if (chosen && selectedSports.size > 1) {
                                            selectedSports - sport
                                        } else {
                                            selectedSports + sport
                                        }
                                    },
                                ) {
                                    Text(
                                        text = sport,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.5.sp,
                                        ),
                                        color = if (chosen) Color(0xFF07111E) else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        if (signUpSubmitError != null) {
                            Surface(
                                color = ErrorCrimson.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = signUpSubmitError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCrimson,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        Button(
                            onClick = { submitSignUp() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color(0xFF140D06),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text(
                                text = "Create Pass & Enter (+100 Pts)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Feb 19–21, 2027  •  Ignite The Spirit  •  ${getPlatform().name}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextMuted.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = Color(0xFF15131E),
            titleContentColor = TextPrimary,
            textContentColor = TextMuted,
            title = { Text("Reset Password on URJA Portal") },
            text = {
                Text(
                    "Password resets are handled on the official URJA 2027 portal (urja2027.campus.edu/reset). " +
                        "For instant access right now, sign in with demo@urja2027.edu / urja2027 or tap Demo Pass.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Got it", color = GoldPrimary)
                }
            },
        )
    }
}

/**
 * Shared adaptive container for the sculpted URJA'27 emblem + popped-up floating Login Card:
 * - Portrait (compact phones, standard phones, foldables, portrait tablets): Emblem crest on top,
 *   floating Login Card centered below over the glowing shattered crater.
 * - Landscape (phone landscape & tablet landscape): Split 2-column showcase with gleaming emblem
 *   on the left and full-height floating Login Card on the right so nothing ever feels cramped.
 */
@Composable
fun UrjaResponsiveAuthStageContent(
    store: UrjaAppStore,
    cardVisible: Boolean,
    crestAlpha: Float,
    initialMode: UrjaAuthCardMode = UrjaAuthCardMode.SIGN_IN,
    reducedMotion: Boolean = store.reducedMotionEnabled,
    showGuestOption: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    onReplayIntro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val layout = LocalUrjaLayoutInfo.current
    val useLandscapeSplit = layout.isLandscape && layout.screenWidth >= 560.dp

    if (useLandscapeSplit) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val landscapeEmblemHeight = (layout.screenHeight * 0.44f).coerceIn(112.dp, 224.dp)
            Row(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (layout.isTablet) 28.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left pane: Gleaming URJA'27 sculpted emblem (+ prestige caption on landscape tablets)
                Column(
                    modifier = Modifier.weight(0.90f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(0.92f)
                            .height(landscapeEmblemHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (crestAlpha > 0.01f) {
                            Image(
                                painter = painterResource(Res.drawable.urja_logo_2027),
                                contentDescription = "URJA '27 — Ignite The Spirit",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = crestAlpha },
                            )
                        }
                    }

                    if (layout.screenHeight >= 520.dp && crestAlpha > 0.01f) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "THE EVOLUTION OF INDIAN SPORTS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.2.sp,
                            ),
                            color = GoldBright.copy(alpha = 0.90f * crestAlpha),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "AADI  •  VIRASAT  •  UDAAN  •  VIJAY",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                            color = TextMuted.copy(alpha = 0.85f * crestAlpha),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Right pane: Floating Login Card with full vertical room
                Box(
                    modifier = Modifier.weight(1.10f),
                    contentAlignment = Alignment.Center,
                ) {
                    UrjaLoginPopupCard(
                        store = store,
                        visible = cardVisible,
                        initialMode = initialMode,
                        reducedMotion = reducedMotion,
                        showGuestOption = showGuestOption,
                        onDismiss = onDismiss,
                        onReplayIntro = onReplayIntro,
                    )
                }
            }
        }
    } else {
        // Portrait (phones, foldables, portrait tablets):
        // Lock the transparent RGBA URJA'27 emblem to the EXACT pixel size & vertical center
        // of the settled crest in `urja_intro.mp4` (height = 22.42% of full screen height,
        // centerY = 19.5% of full screen height, aspect = 1032 / 633) so the handoff from
        // video to live stage has ZERO logo shrink, ZERO shift, and ZERO black background!
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val logoAspect = 1032f / 633f
            val videoEmblemHeight = maxHeight * 0.2242f
            val emblemWidth = (videoEmblemHeight * logoAspect)
                .coerceAtMost((maxWidth - 20.dp).coerceAtLeast(180.dp))
            val emblemHeight = emblemWidth / logoAspect
            val emblemTopOffset = (maxHeight * 0.195f - emblemHeight / 2f).coerceAtLeast(12.dp)

            if (crestAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = emblemTopOffset)
                        .width(emblemWidth)
                        .height(emblemHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.urja_logo_2027),
                        contentDescription = "URJA '27 — Ignite The Spirit",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = crestAlpha },
                    )
                }
            }

            // Floating Login Card centered in the glowing crater space directly beneath the crest
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(
                        start = layout.horizontalPadding,
                        end = layout.horizontalPadding,
                        top = emblemTopOffset + emblemHeight + 6.dp,
                        bottom = 12.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                UrjaLoginPopupCard(
                    store = store,
                    visible = cardVisible,
                    initialMode = initialMode,
                    reducedMotion = reducedMotion,
                    showGuestOption = showGuestOption,
                    onDismiss = onDismiss,
                    onReplayIntro = onReplayIntro,
                )
            }
        }
    }
}

/**
 * Full obsidian emblem stage with the sculpted URJA'27 emblem and floating Login Card
 * (adapts cleanly across phones, foldables, portrait tablets, and landscape tablets).
 */
@Composable
fun UrjaEmblemLoginCardStage(
    store: UrjaAppStore,
    initialMode: UrjaAuthCardMode = UrjaAuthCardMode.SIGN_IN,
    onReplayIntro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cardVisible = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        UrjaObsidianEmblemBackdrop(reducedMotion = store.reducedMotionEnabled)

        UrjaResponsiveAuthStageContent(
            store = store,
            cardVisible = cardVisible,
            crestAlpha = 1f,
            initialMode = initialMode,
            reducedMotion = store.reducedMotionEnabled,
            showGuestOption = true,
            onDismiss = null,
            onReplayIntro = onReplayIntro,
        )
    }
}

/**
 * Modal pop-up Login Card overlay rendered over the dimmed Hub/current screen whenever a Guest
 * triggers an auth-gated action (Predict, Venue Check-In, Register, Redeem, or Profile Sign In).
 */
@Composable
fun UrjaModalLoginCardOverlay(
    store: UrjaAppStore,
    initialMode: UrjaAuthCardMode = UrjaAuthCardMode.SIGN_IN,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalUrjaLayoutInfo.current
    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cardVisible = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC805060A))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val showStackedMiniEmblem = !layout.isLandscape && layout.screenHeight >= 560.dp
        if (layout.isLandscape && layout.screenWidth >= 600.dp) {
            UrjaResponsiveAuthStageContent(
                store = store,
                cardVisible = cardVisible,
                crestAlpha = 1f,
                initialMode = initialMode,
                reducedMotion = store.reducedMotionEnabled,
                showGuestOption = false,
                onDismiss = onDismiss,
                onReplayIntro = null,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (showStackedMiniEmblem) {
                    Image(
                        painter = painterResource(Res.drawable.urja_logo_2027),
                        contentDescription = "URJA '27 — Ignite The Spirit",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .fillMaxWidth(0.56f)
                            .height(86.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }

                UrjaLoginPopupCard(
                    store = store,
                    visible = cardVisible,
                    initialMode = initialMode,
                    reducedMotion = store.reducedMotionEnabled,
                    showGuestOption = false,
                    onDismiss = onDismiss,
                    onReplayIntro = null,
                )
            }
        }
    }
}

private fun computePasswordStrength(password: String): Int {
    if (password.length < 6) return 1
    var score = 1
    if (password.length >= 8) score++
    if (password.any { it.isDigit() } && password.any { it.isLetter() }) score++
    return score.coerceIn(1, 3)
}
