package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Space
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.urja_logo_2027

/**
 * Mandatory Google Sign-In gate. Full screen with no close, back or skip affordance: the only
 * way into the festival is a successful Google sign-in.
 */
@Composable
fun AuthSheet(store: UrjaAppStore) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val startSignIn: () -> Unit = {
        busy = true
        error = null
        scope.launch {
            val result = store.signInWithGoogle()
            busy = false
            result.onFailure { error = it.message ?: "Something went wrong. Try again." }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .navigationBarsPadding()
            .padding(horizontal = PageMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painter = painterResource(Res.drawable.urja_logo_2027), contentDescription = null)
        Text(
            "THE EVOLUTION OF INDIAN SPORTS",
            style = type.label,
            color = Paper.goldInk,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space.xs))
        Hairline(color = Paper.goldInk)
        Spacer(Modifier.height(Space.sm))
        Text(
            "Sign in with Google to enter URJA'27. Your registrations, predictions, points and check-ins are saved to your account and sync across devices.",
            style = type.meta,
            color = Paper.mutedInk,
            textAlign = TextAlign.Center,
        )
        error?.let {
            Spacer(Modifier.height(Space.xs))
            Text(it, style = type.meta, color = Paper.live, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(Space.sm))
        PrimaryButton(
            text = "Sign in with Google",
            enabled = !busy,
            loading = busy,
            modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth(),
            onClick = startSignIn,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            "Google sign-in is required to use the app.",
            style = type.meta,
            color = Paper.mutedInk,
            textAlign = TextAlign.Center,
        )
    }
}