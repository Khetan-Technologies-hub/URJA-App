package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.data.rememberCheckInEvidenceCapture
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import kotlinx.coroutines.launch

@Composable
fun VenueCheckInScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val type = LocalPaperType.current
    val match = store.matches.firstOrNull { it.id == matchId }
    val scope = rememberCoroutineScope()
    var isSubmitting by remember { mutableStateOf(false) }
    var checkInError by remember { mutableStateOf<String?>(null) }
    val captureEvidence = rememberCheckInEvidenceCapture { captureResult ->
        captureResult.onSuccess { evidence ->
            scope.launch {
                val result = store.submitVenueCheckInWithEvidence(matchId, evidence)
                isSubmitting = false
                result.onSuccess { onBack() }.onFailure { error ->
                    checkInError = error.message ?: "Check-in could not be verified."
                }
            }
        }.onFailure { error ->
            isSubmitting = false
            val message = error.message ?: "Unable to capture check-in evidence."
            checkInError = message
            store.reportProblem(message)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Paper.pageGradient)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin)
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(Space.sm))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(Radius.control)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Paper.ink) }
            Spacer(Modifier.width(Space.sm))
            Text("VENUE CHECK-IN", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (match == null) {
            Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        Text("${match.teamA} vs ${match.teamB}", style = type.h1, color = Paper.ink)
        Text(match.venueName, style = type.h2, color = Paper.goldInk)
        Spacer(Modifier.height(Space.xs))
        Text(match.startTimeLabel, style = type.monoCode, color = Paper.mutedInk)
        if (match.status != com.khetantechnologies.urja.model.MatchStatus.LIVE) {
            Spacer(Modifier.height(Space.xs))
            Text("Check-in opens when this match goes LIVE.", style = type.meta, color = Paper.mutedInk)
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Check-in", index = "01")
        Spacer(Modifier.height(Space.sm))
        Text(
            "Verify your attendance at the venue to earn +150 points. The server checks your GPS location and camera photo.",
            style = type.bodyText,
            color = Paper.ink,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            "Within 150 m of the venue, while this match is LIVE. Up to 5 verified check-ins per day.",
            style = type.meta,
            color = Paper.mutedInk,
        )
        store.checkIns[matchId]?.let { checkIn ->
            Spacer(Modifier.height(Space.sm))
            Text(checkIn.note, style = type.meta, color = Paper.goldInk)
        }
        checkInError?.let { error ->
            Spacer(Modifier.height(Space.xs))
            Text(error, style = type.meta, color = Paper.live)
        }
        Spacer(Modifier.height(Space.md))
        PrimaryButton(
            text = if (isSubmitting) "Verifying…" else "Capture GPS + Photo",
            onClick = {
                if (!isSubmitting) {
                    isSubmitting = true
                    checkInError = null
                    if (store.isDemoSession) {
                        store.submitVenueCheckIn(matchId, "Camera + GPS (Demo)", 22)
                        isSubmitting = false
                        onBack()
                    } else {
                        captureEvidence()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            dark = true,
            enabled = !isSubmitting && match.status == com.khetantechnologies.urja.model.MatchStatus.LIVE,
        )

        Spacer(Modifier.height(Space.lg))
    }
}