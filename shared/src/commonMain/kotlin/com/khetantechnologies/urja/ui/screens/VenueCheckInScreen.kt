package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.khetantechnologies.urja.data.CheckInError
import com.khetantechnologies.urja.data.CheckInPhase
import com.khetantechnologies.urja.data.CheckInStrings
import com.khetantechnologies.urja.location.platformDeviceLocation
import com.khetantechnologies.urja.state.CheckInAction
import com.khetantechnologies.urja.state.CheckInView
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.LoadingRing
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.util.MatchTiming
import com.khetantechnologies.urja.util.currentTimeMillis
import com.khetantechnologies.urja.util.localUtcOffsetMinutes
import kotlinx.coroutines.delay

/**
 * Venue check-in for one match (#86). Every state comes from the server (#85): the screen reads
 * it when it opens and when the app resumes, and the claim countdown runs from the server's
 * `claimableAt`. The only device work is one GPS fix per step.
 */
@Composable
fun VenueCheckInScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val type = LocalPaperType.current
    val match = store.matches.firstOrNull { it.id == matchId }

    LaunchedEffect(matchId, store.currentUser?.id) { store.refreshCheckIn(matchId) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { store.refreshCheckIn(matchId) }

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
            BackButton(onClick = onBack)
            Spacer(Modifier.width(Space.sm))
            Text(CheckInStrings.TITLE, style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (match == null) {
            Text("Match not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        // Names wrap rather than ellipsize, so nothing is cut off at 200% text (#84).
        Text("${match.teamA} vs ${match.teamB}", style = type.h1, color = Paper.ink)
        Text(match.venueName, style = type.h2, color = Paper.goldInk)
        Spacer(Modifier.height(Space.xs))
        Text(match.startTimeLabel, style = type.monoCode, color = Paper.mutedInk)

        Spacer(Modifier.height(SectionGap))
        SectionTitle(CheckInStrings.SECTION, index = "01")
        Spacer(Modifier.height(Space.sm))
        Text(CheckInStrings.INTRO, style = type.bodyText, color = Paper.ink)
        Spacer(Modifier.height(Space.md))

        if (!store.canCheckIn) {
            Note(CheckInStrings.SIGN_IN_NEEDED)
        } else {
            CheckInBody(
                view = store.checkInState(matchId),
                onStart = { store.startCheckIn(matchId) },
                onClaim = { store.claimCheckIn(matchId) },
                onRetry = { store.refreshCheckIn(matchId) },
            )
        }
        Spacer(Modifier.height(Space.lg))
    }
}

@Composable
private fun CheckInBody(
    view: CheckInView,
    onStart: () -> Unit,
    onClaim: () -> Unit,
    onRetry: () -> Unit,
) {
    val snapshot = view.snapshot
    if (snapshot == null) {
        when {
            view.error != null -> ErrorNote(view.error, onRetry = onRetry)
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                LoadingRing(size = Space.lg, strokeWidth = Space.xxs, color = Paper.goldInk)
                Spacer(Modifier.width(Space.sm))
                Note(CheckInStrings.LOADING)
            }
        }
        return
    }

    when (snapshot.phase) {
        CheckInPhase.NOT_OPEN -> Note(CheckInStrings.NOT_OPEN)
        CheckInPhase.EXPIRED -> Note(CheckInStrings.EXPIRED)
        CheckInPhase.VERIFIED -> Status(CheckInStrings.VERIFIED, Paper.successInk)
        CheckInPhase.AVAILABLE -> {
            snapshot.minStayMinutes?.let { Note(CheckInStrings.minStay(it)) }
            Spacer(Modifier.height(Space.sm))
            Note(CheckInStrings.RATIONALE)
            Spacer(Modifier.height(Space.md))
            PrimaryButton(
                text = CheckInStrings.START,
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                enabled = view.busy == null,
                loading = view.busy == CheckInAction.START,
            )
        }
        CheckInPhase.PENDING -> PendingBody(view, onClaim)
    }
    view.error?.let { error ->
        Spacer(Modifier.height(Space.md))
        // A failed claim keeps its own button: retrying is the Claim button itself.
        ErrorNote(error, onRetry = if (snapshot.phase == CheckInPhase.PENDING || snapshot.phase == CheckInPhase.AVAILABLE) null else onRetry)
    }
}

@Composable
private fun PendingBody(view: CheckInView, onClaim: () -> Unit) {
    val snapshot = view.snapshot ?: return
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    val claimableAt = snapshot.claimableAtMillis
    LaunchedEffect(claimableAt) {
        while (claimableAt != null && now < claimableAt) {
            delay(1_000)
            now = currentTimeMillis()
        }
    }
    snapshot.startedAtMillis?.let { started ->
        Status(
            CheckInStrings.checkedInAt(MatchTiming.clockText(started, localUtcOffsetMinutes(started))),
            Paper.ink,
        )
    }
    Spacer(Modifier.height(Space.xs))
    val ready = claimableAt == null || now >= claimableAt
    // Announced once when it changes to "claim now", not every second.
    val countdown = if (ready) CheckInStrings.CLAIM_READY else CheckInStrings.claimIn(CheckInStrings.countdown(claimableAt!! - now))
    Text(
        countdown,
        style = LocalPaperType.current.monoCode,
        color = Paper.mutedInk,
        modifier = if (ready) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
    )
    Spacer(Modifier.height(Space.md))
    PrimaryButton(
        text = CheckInStrings.CLAIM,
        onClick = onClaim,
        modifier = Modifier.fillMaxWidth(),
        enabled = ready && view.busy == null,
        loading = view.busy == CheckInAction.CLAIM,
    )
}

@Composable
private fun ErrorNote(error: CheckInError, onRetry: (() -> Unit)?) {
    val type = LocalPaperType.current
    PaperCard(padding = Space.sm) {
        Text(
            CheckInStrings.message(error),
            style = type.bodyText,
            color = Paper.live,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        when {
            error == CheckInError.PermissionDenied -> {
                Spacer(Modifier.height(Space.sm))
                SecondaryButton(
                    text = CheckInStrings.OPEN_SETTINGS,
                    onClick = { platformDeviceLocation().openSettings() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            onRetry != null && CheckInStrings.canRetry(error) -> {
                Spacer(Modifier.height(Space.sm))
                SecondaryButton(text = CheckInStrings.RETRY, onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Status(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        style = LocalPaperType.current.title,
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Note(text: String) {
    Text(text, style = LocalPaperType.current.meta, color = Paper.mutedInk)
}
