package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.getPlatform
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.DetailTopBar
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.UrjaCrestEmblem
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.tokensForEra

/**
 * E1.3 — AADI Welcome Screen popping up cleanly right after the sporty intro movie.
 */
@Composable
fun AadiWelcomeScreen(
    onSignUpClick: () -> Unit,
    onSignInClick: () -> Unit,
    onDemoSignIn: () -> Unit,
    onExploreAsGuest: () -> Unit,
    onReplayIntro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var appeared by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appeared = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B180E), tokens.background, Color(0xFF120B08)),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTag(text = "CHAPTER I  •  AADI — THE ORIGIN", color = tokens.primary)
                Surface(
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, tokens.border),
                    modifier = Modifier.clickable { onReplayIntro() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = UrjaIcons.Film,
                            contentDescription = "Replay Sporty Intro",
                            tint = tokens.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Replay Intro",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.onBackground,
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            AnimatedVisibility(
                visible = appeared,
                enter = fadeIn(tween(420)) + slideInVertically(tween(460)) { it / 5 },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UrjaCrestEmblem(
                        modifier = Modifier.size(94.dp),
                        primaryColor = tokens.primary,
                        secondaryColor = tokens.secondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "URJA 2027",
                        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 4.sp),
                        color = tokens.onBackground,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "The Evolution of Indian Sports",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Journey through four chapters — from ancient mud arenas to futuristic floodlit championships.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // 4-chapter evolution teaser strip (in exact order)
            AnimatedVisibility(
                visible = appeared,
                enter = fadeIn(tween(520)) + slideInVertically(tween(520)) { it / 4 },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UrjaEra.entries.forEach { era ->
                        val eraTokens = tokensForEra(era)
                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, eraTokens.eraAnchorColor.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = eraTokens.primary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "0${era.chapterNumber}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = eraTokens.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${era.title} — ${era.subtitle}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.onBackground,
                                    )
                                    Text(
                                        text = era.tagline,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = tokens.onSurfaceMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = onSignUpClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.primary,
                    contentColor = tokens.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(
                    text = "Sign Up — Claim Athlete Pass (+100 pts)",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSignInClick,
                    border = BorderStroke(1.2.dp, tokens.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Sign In", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                }

                OutlinedButton(
                    onClick = onDemoSignIn,
                    border = BorderStroke(1.2.dp, tokens.secondary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Demo Pass", style = MaterialTheme.typography.labelLarge, color = tokens.secondary)
                }
            }

            Spacer(Modifier.height(8.dp))

            TextButton(onClick = onExploreAsGuest) {
                Text(
                    text = "Explore as Guest (personal predictions & goodies locked)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Kotlin Multiplatform • ${getPlatform().name}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                color = tokens.onSurfaceMuted.copy(alpha = 0.65f),
            )
        }
    }
}

/**
 * E1.4 — AADI Sign Up screen with inline validation, password strength meter, college list & sports chips.
 */
@Composable
fun AadiSignUpScreen(
    store: UrjaAppStore,
    onBack: () -> Unit,
    onSwitchToSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var rollNumber by remember { mutableStateOf("") }
    var selectedCollege by remember { mutableStateOf(store.authRepo.participatingColleges.first()) }
    var selectedSports by remember { mutableStateOf(setOf("Cricket", "Kabaddi")) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }

    val strengthScore = computePasswordStrength(password)
    val strengthLabel = when {
        password.isEmpty() -> ""
        strengthScore < 2 -> "Weak — use 8+ chars with letters & digits"
        strengthScore == 2 -> "Fair — add an uppercase letter or number"
        else -> "Strong password"
    }
    val strengthColor = when {
        strengthScore < 2 -> tokens.liveRed
        strengthScore == 2 -> tokens.warning
        else -> tokens.success
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.border,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.onSurfaceMuted,
        focusedTextColor = tokens.onBackground,
        unfocusedTextColor = tokens.onBackground,
        cursorColor = tokens.primary,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        DetailTopBar(
            title = "Create Athlete Pass",
            subtitle = "CHAPTER I  •  AADI SIGN UP",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EraCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = null
                            submitError = null
                        },
                        label = { Text("Full Name") },
                        placeholder = { Text("e.g., Kabir Singhania") },
                        isError = nameError != null,
                        supportingText = nameError?.let { err -> { Text(err) } },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            emailError = null
                            submitError = null
                        },
                        label = { Text("College Email") },
                        placeholder = { Text("student@college.edu.in") },
                        isError = emailError != null,
                        supportingText = emailError?.let { err -> { Text(err) } },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            passwordError = null
                            submitError = null
                        },
                        label = { Text("Password") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Text(
                                text = if (showPassword) "Hide" else "Show",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.primary,
                                modifier = Modifier
                                    .clickable { showPassword = !showPassword }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        },
                        isError = passwordError != null,
                        supportingText = passwordError?.let { err -> { Text(err) } },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (password.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { (strengthScore / 3f).coerceIn(0.15f, 1f) },
                                color = strengthColor,
                                trackColor = tokens.surfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                            Text(
                                text = strengthLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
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
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = "YOUR COLLEGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        store.authRepo.participatingColleges.forEach { college ->
                            val chosen = college == selectedCollege
                            Surface(
                                color = if (chosen) tokens.primary else tokens.surfaceElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, if (chosen) tokens.primary else tokens.border),
                                modifier = Modifier.clickable { selectedCollege = college },
                            ) {
                                Text(
                                    text = college,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = if (chosen) tokens.onPrimary else tokens.onBackground,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = "SPORTS OF INTEREST (TAP TO TOGGLE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        store.authRepo.sportsInterests.forEach { sport ->
                            val chosen = sport in selectedSports
                            Surface(
                                color = if (chosen) tokens.secondary else tokens.surfaceElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, if (chosen) tokens.secondary else tokens.border),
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
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = if (chosen) tokens.onPrimary else tokens.onBackground,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    if (submitError != null) {
                        Surface(
                            color = tokens.liveRed.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.liveRed.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = submitError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.liveRed,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            var valid = true
                            if (name.trim().length < 2) {
                                nameError = "Enter your full name (at least 2 characters)."
                                valid = false
                            }
                            if (!email.trim().contains("@") || !email.trim().contains(".")) {
                                emailError = "Enter a valid college email address."
                                valid = false
                            }
                            if (password.length < 6) {
                                passwordError = "Password must be at least 6 characters."
                                valid = false
                            }
                            if (valid) {
                                store.signUp(
                                    name = name,
                                    email = email,
                                    password = password,
                                    college = selectedCollege,
                                    rollNumber = rollNumber,
                                    sports = selectedSports.toList(),
                                ).onFailure { err ->
                                    submitError = err.message ?: "Unable to register right now."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.primary,
                            contentColor = tokens.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("Create Pass & Enter URJA 2027", style = MaterialTheme.typography.labelLarge)
                    }

                    TextButton(
                        onClick = onSwitchToSignIn,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Already have an Athlete Pass? Sign In", color = tokens.primary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * E1.5 — AADI Sign In screen with show/hide password, wrong-credential persistence,
 * one-tap demo sign in, and forgot-password flow.
 */
@Composable
fun AadiSignInScreen(
    store: UrjaAppStore,
    onBack: () -> Unit,
    onSwitchToSignUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.border,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.onSurfaceMuted,
        focusedTextColor = tokens.onBackground,
        unfocusedTextColor = tokens.onBackground,
        cursorColor = tokens.primary,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        DetailTopBar(
            title = "Sign In",
            subtitle = "CHAPTER I  •  AADI PORTAL",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EraCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Welcome back, Athlete",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.onBackground,
                    )
                    Text(
                        text = "Sign in to place predictions, verify live venue check-ins, and redeem URJA goodies.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text("College Email") },
                        placeholder = { Text("demo@urja2027.edu") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Password") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Text(
                                text = if (showPassword) "Hide" else "Show",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.primary,
                                modifier = Modifier
                                    .clickable { showPassword = !showPassword }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = "Forgot password?",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.primary,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable { showForgotDialog = true },
                    )

                    if (errorMessage != null) {
                        Surface(
                            color = tokens.liveRed.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.liveRed.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.liveRed,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (!email.contains("@")) {
                                errorMessage = "Enter a valid email address."
                            } else if (password.isEmpty()) {
                                errorMessage = "Enter your password."
                            } else {
                                store.signIn(email, password).onFailure { err ->
                                    errorMessage = err.message ?: "Invalid credentials."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.primary,
                            contentColor = tokens.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("Sign In", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = { store.signInWithDemoAccount() },
                        border = BorderStroke(1.2.dp, tokens.secondary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = "One-Tap Demo Account (Pitch Mode)",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.secondary,
                        )
                    }

                    TextButton(
                        onClick = onSwitchToSignUp,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("New to URJA 2027? Create Athlete Pass", color = tokens.primary)
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.onBackground,
            textContentColor = tokens.onSurfaceMuted,
            title = { Text("Reset Password on URJA Portal") },
            text = {
                Text(
                    "Password resets are handled on the official URJA 2027 website (urja2027.campus.edu/reset). " +
                        "For this pitch demo, you can also sign in immediately with demo@urja2027.edu / urja2027 or tap One-Tap Demo Account.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Got it", color = tokens.primary)
                }
            },
        )
    }
}

private fun computePasswordStrength(password: String): Int {
    if (password.length < 6) return 1
    var score = 1
    if (password.length >= 8) score++
    if (password.any { it.isDigit() } && password.any { it.isLetter() }) score++
    return score.coerceIn(1, 3)
}
