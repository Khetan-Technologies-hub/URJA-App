package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * Athlete sign-in / create-account sheet. Accounts and their saved state live in Firebase,
 * so predictions, registrations, points and check-ins sync across devices.
 */
@Composable
fun AuthSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var college by remember { mutableStateOf("") }
    var rollNumber by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Paper.ink.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .heightIn(max = 720.dp)
                .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .background(Paper.pageGradient)
                .border(1.dp, Paper.goldInk, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (creating) "CREATE ATHLETE PASS" else "ATHLETE SIGN IN",
                    style = type.h2,
                    color = Paper.ink,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(Radius.control)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(18.dp), tint = Paper.ink)
                }
            }
            Hairline(color = Paper.goldInk)
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PageMargin, vertical = Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Text(
                    "Your registrations, predictions, points and check-ins are saved to your account and sync across devices.",
                    style = type.meta,
                    color = Paper.mutedInk,
                )
                if (creating) {
                    AuthField("Full name", name) { name = it }
                    AuthField("College", college) { college = it }
                    AuthField("Roll number", rollNumber) { rollNumber = it }
                }
                AuthField("Email", email) { email = it }
                AuthField("Password", password, secret = true) { password = it }
                error?.let {
                    Text(it, style = type.meta, color = Paper.live)
                }
                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = if (creating) "Create account" else "Sign in",
                    enabled = !busy && email.isNotBlank() && password.length >= 6 && (!creating || name.isNotBlank()),
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        error = null
                        scope.launch {
                            val result = if (creating) {
                                store.signUp(name, email, password, college, rollNumber, emptyList())
                            } else {
                                store.signIn(email, password)
                            }
                            busy = false
                            result.onFailure { error = it.message ?: "Something went wrong. Try again." }
                            if (result.isSuccess) onClose()
                        }
                    },
                )
                SecondaryButton(
                    text = if (creating) "I already have an account" else "Create a new account",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        creating = !creating
                        error = null
                    },
                )
            }
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    secret: Boolean = false,
    onChange: (String) -> Unit,
) {
    val type = LocalPaperType.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = type.meta) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.fillMaxWidth(),
    )
}
