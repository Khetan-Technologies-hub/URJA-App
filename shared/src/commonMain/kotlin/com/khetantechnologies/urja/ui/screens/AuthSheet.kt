package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.khetantechnologies.urja.auth.usesAppleSignIn
import com.khetantechnologies.urja.ui.components.AppleLogo
import com.khetantechnologies.urja.ui.components.LoadingRing
import com.khetantechnologies.urja.ui.theme.Radius
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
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

@Composable
fun AuthSheet(store: UrjaAppStore) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    val layout = LocalUrjaLayoutInfo.current
    val provider = if (usesAppleSignIn) "Apple" else "Google"
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val startSignIn: () -> Unit = {
        busy = true
        error = null
        scope.launch {
            val result = if (usesAppleSignIn) store.signInWithApple() else store.signInWithGoogle()
            busy = false
            result.onFailure { error = it.message ?: "Something went wrong. Try again." }
        }
    }

    val branding: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(painter = painterResource(Res.drawable.urja_logo_2027), contentDescription = "URJA'27")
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
                "Sign in with $provider to enter URJA'27. Your registrations, predictions, points and check-ins are saved to your account and sync across devices.",
                style = type.meta,
                color = Paper.mutedInk,
                textAlign = TextAlign.Center,
            )
        }
    }

    val action: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            error?.let {
                Text(it, style = type.meta, color = Paper.live, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Space.xs))
            }
            if (usesAppleSignIn) {
                AppleSignInButton(
                    busy = busy,
                    modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth(),
                    onClick = startSignIn,
                )
            } else {
                PrimaryButton(
                    text = "Sign in with Google",
                    enabled = !busy,
                    loading = busy,
                    modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth(),
                    onClick = startSignIn,
                )
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                "$provider sign-in is required to use the app.",
                style = type.meta,
                color = Paper.mutedInk,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (layout.useSplitAuthLayout) {
        Row(
            Modifier
                .fillMaxSize()
                .background(Paper.pageGradient)
                .navigationBarsPadding()
                .padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { branding() }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { action() }
        }
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = if (layout.formMaxWidth == androidx.compose.ui.unit.Dp.Unspecified) androidx.compose.ui.unit.Dp.Unspecified else layout.formMaxWidth)
                .background(Paper.pageGradient)
                .navigationBarsPadding()
                .padding(horizontal = PageMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            branding()
            Spacer(Modifier.height(Space.sm))
            action()
        }
    }
}

/** Apple's HIG button: black fill, white logo and "Sign in with Apple". */
@Composable
private fun AppleSignInButton(busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val type = LocalPaperType.current
    val label = "Sign in with Apple"
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(Color.Black)
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                if (busy) stateDescription = "Loading"
            }
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            LoadingRing(size = 16.dp, strokeWidth = 2.dp, color = Color.White)
        } else {
            Icon(AppleLogo, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(label, style = type.button, color = Color.White, textAlign = TextAlign.Center)
        }
    }
}
