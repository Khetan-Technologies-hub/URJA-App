package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * Mandatory first-run profile form (or an editable copy of it when [required] is false).
 *
 * The athlete's name and email come from the Google account and are shown read-only; the
 * academic and phone details are required because registrations, results and the college
 * leaderboard are keyed on them. Once saved, the profile is persisted to the backend, so
 * the next sign-in (on this or any other device) skips this screen entirely.
 *
 * When [required] is true there is no close, back or skip affordance: the only way past it
 * is a valid save. When false (editing from the Profile screen) a close button is shown.
 */
@Composable
fun ProfileSetupScreen(
    store: UrjaAppStore,
    required: Boolean = true,
    onClose: () -> Unit = {},
) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val rollFocus = remember { FocusRequester() }
    val branchFocus = remember { FocusRequester() }
    val collegeFocus = remember { FocusRequester() }
    val phoneFocus = remember { FocusRequester() }
    val user = store.currentUser

    // Prefill from the saved profile. A brand-new account starts with blank details, so the
    // athlete sees the real requirement instead of a pre-filled placeholder.
    var roll by remember { mutableStateOf(user?.rollNumber.orEmpty()) }
    var branch by remember { mutableStateOf(user?.branch.orEmpty()) }
    var college by remember { mutableStateOf(user?.college.orEmpty()) }
    var phone by remember { mutableStateOf(user?.phone.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val canSubmit = !busy &&
        roll.trim().length >= 3 &&
        branch.trim().length >= 2 &&
        college.trim().length >= 3 &&
        phone.length == 10

    val submit: () -> Unit = {
        busy = true
        error = null
        scope.launch {
            val result = store.completeProfile(
                rollNumber = roll,
                branch = branch,
                college = college,
                phone = phone,
            )
            result.onSuccess {
                focusManager.clearFocus()
                busy = false
                if (!required) onClose()
            }
            result.onFailure {
                focusManager.clearFocus()
                error = it.message ?: "Could not save your profile. Try again."
                busy = false
            }
        }
    }

    val formMaxWidth = LocalUrjaLayoutInfo.current.formMaxWidth
    Box(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .navigationBarsPadding()
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = if (formMaxWidth == androidx.compose.ui.unit.Dp.Unspecified) androidx.compose.ui.unit.Dp.Unspecified else formMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PageMargin, vertical = Space.sm),
        ) {
            if (!required) {
            Row(
                Modifier.fillMaxWidth().height(57.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(20.dp), tint = Paper.ink)
                }
            }
            Spacer(Modifier.height(Space.sm))
            Hairline(color = Paper.goldInk)
            Spacer(Modifier.height(Space.md))
        } else {
            Text("URJA'27", style = type.label, color = Paper.goldInk)
            Spacer(Modifier.height(Space.xxs))
        }

        Text(
            if (required) "Complete your athlete profile" else "Update your athlete details",
            style = type.h1,
            color = Paper.ink,
        )
        Spacer(Modifier.height(Space.xxs))
        Text(
            "Required before you enter the fest. These details appear on your passport and are used for event registrations.",
            style = type.meta,
            color = Paper.mutedInk,
        )
        Spacer(Modifier.height(Space.md))
        Hairline(color = Paper.goldInk)
        Spacer(Modifier.height(Space.md))

        SectionTitle("From Google", index = "01")
        Spacer(Modifier.height(Space.sm))
        ReadOnlyField("FULL NAME", user?.name.orEmpty())
        Spacer(Modifier.height(Space.sm))
        ReadOnlyField("EMAIL", user?.email.orEmpty())
        Spacer(Modifier.height(Space.xs))
        Text(
            "Name and email come from your Google account and cannot be changed.",
            style = type.meta,
            color = Paper.mutedInk,
        )

        Spacer(Modifier.height(Space.lg))
        SectionTitle("Athlete details", index = "02")
        Spacer(Modifier.height(Space.sm))
        ProfileField(
            label = "ROLL NUMBER",
            value = roll,
            onValueChange = { roll = it; error = null },
            hint = "e.g. 102403408",
            keyboardType = KeyboardType.Number,
            focusRequester = rollFocus,
            keyboardActions = KeyboardActions(
                onNext = { branchFocus.requestFocus() },
            ),
        )
        Spacer(Modifier.height(Space.sm))
        ProfileField(
            label = "BRANCH",
            value = branch,
            onValueChange = { v ->
                branch = v.replaceFirstChar { it.uppercase() }
                error = null
            },
            hint = "e.g. Computer Science",
            capitalization = KeyboardCapitalization.Words,
            focusRequester = branchFocus,
            keyboardActions = KeyboardActions(
                onNext = { collegeFocus.requestFocus() },
            ),
        )
        Spacer(Modifier.height(Space.sm))
        ProfileField(
            label = "COLLEGE",
            value = college,
            onValueChange = { v ->
                college = v.replaceFirstChar { it.uppercase() }
                error = null
            },
            hint = "e.g. TIET Patiala",
            capitalization = KeyboardCapitalization.Words,
            focusRequester = collegeFocus,
            keyboardActions = KeyboardActions(
                onNext = { phoneFocus.requestFocus() },
            ),
        )
        Spacer(Modifier.height(Space.sm))
        ProfileField(
            label = "PHONE NUMBER",
            value = phone,
            onValueChange = { v ->
                phone = v.filter { it.isDigit() }.take(10)
                error = null
            },
            hint = "10-digit mobile number",
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Done,
            focusRequester = phoneFocus,
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    submit()
                },
            ),
        )
        error?.let {
            Spacer(Modifier.height(Space.sm))
            Text(it, style = type.meta, color = Paper.live, maxLines = 3)
        }

        Spacer(Modifier.height(Space.lg))

        PrimaryButton(
            text = if (required) "Save profile & enter URJA'27" else "Save changes",
            enabled = canSubmit,
            loading = busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = submit,
        )

        Spacer(Modifier.height(Space.lg))
        }
    }
}

@Composable
private fun ReadOnlyField(label: String, value: String) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = type.eyebrow, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xxs))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(Paper.disabled)
                .border(1.dp, Paper.border, RoundedCornerShape(Radius.control))
                .padding(horizontal = Space.sm, vertical = 12.dp),
        ) {
            Text(value.ifBlank { "—" }, style = type.bodyText, color = Paper.ink)
        }
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester,
) {
    val type = LocalPaperType.current
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = type.eyebrow, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.xxs))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.control))
                .background(Paper.white)
                .border(1.dp, Paper.ruleStrong, RoundedCornerShape(Radius.control))
                .padding(horizontal = Space.sm, vertical = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = type.bodyText.copy(color = Paper.ink),
                cursorBrush = SolidColor(Paper.ink),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction, capitalization = capitalization),
                keyboardActions = keyboardActions,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                decorationBox = { innerTextField ->
                    if (value.isEmpty()) {
                        Text(hint, style = type.bodyText, color = Paper.mutedInk)
                    }
                    innerTextField()
                },
            )
        }
    }
}
