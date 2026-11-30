package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.RegistrationStatus
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.DetailTopBar
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.theme.LocalEraTokens

/**
 * E1.7 — Athlete profile.
 *
 * One page for the whole fest identity: the pass itself, every point earned or spent, the teams
 * entered, the calls made, the stands stood in and the goodies claimed. Everything reads from the
 * active era's tokens, so the page re-inks itself from kraft stock in AADI to obsidian mint in VIJAY.
 */
@Composable
fun ProfileScreen(
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val user = store.currentUser
    val era = store.activeEra

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "Athlete Profile",
            subtitle = user?.passCode ?: "GUEST SESSION · ${era.chapterLabel}",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { IdentityCard(store, era) }
            item { PointsLedgerCard(store) }
            item { RegistrationsCard(store) }
            item { PredictionsCard(store) }
            item { AttendanceCard(store) }
            item { RedemptionsCard(store) }
            item { SettingsCard(store) }
            item { SessionAction(store) }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Identity
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun IdentityCard(store: UrjaAppStore, era: UrjaEra) {
    val tokens = LocalEraTokens.current
    val user = store.currentUser
    val name = user?.name ?: "Guest Explorer"
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2)
        .map { it.first().uppercaseChar() }.joinToString("")

    EraCard(highlightBorder = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "URJA '27 · ATHLETE PASS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                    color = tokens.primary,
                )
                Text(
                    text = "${era.chapterLabel} · ${era.title}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.onSurfaceMuted,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(tokens.primary, tokens.secondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initials, style = MaterialTheme.typography.titleLarge, color = tokens.onPrimary)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = user?.college ?: "Sign in to link your college",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.secondary,
                    )
                    Text(
                        text = if (user != null) {
                            "${user.rollNumber}  ·  ${user.email}"
                        } else {
                            "Previewing the demo athlete pass"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (user != null && user.sportsOfInterest.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    user.sportsOfInterest.take(3).forEach { sport -> SmallChip(sport) }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = tokens.border.copy(alpha = 0.35f))

            Row(Modifier.fillMaxWidth()) {
                StatCell(formatPoints(store.pointsBalance), "POINTS", Modifier.weight(1f))
                VerticalHairline()
                StatCell("#${store.currentUserRank}", "FEST RANK", Modifier.weight(1f))
                VerticalHairline()
                StatCell(store.predictions.size.toString(), "PREDICTIONS", Modifier.weight(1f))
            }

            if (user == null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Sign in to save your own history on this pass.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { store.navigate(UrjaRoute.SignIn) }) {
                        Text(
                            text = "SIGN IN",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = tokens.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalHairline() {
    val tokens = LocalEraTokens.current
    Box(
        Modifier
            .width(1.dp)
            .height(30.dp)
            .background(tokens.border.copy(alpha = 0.35f)),
    )
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    val tokens = LocalEraTokens.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
            color = tokens.onSurfaceMuted,
        )
    }
}

@Composable
private fun SmallChip(label: String) {
    val tokens = LocalEraTokens.current
    Surface(
        color = tokens.primary.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.primary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Points ledger
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun PointsLedgerCard(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    ProfileCard(
        title = "Points ledger",
        trailing = "${formatPoints(store.pointsBalance)} pts balance",
    ) {
        if (store.transactions.isEmpty()) {
            EmptyLine("No points yet. Predict a winner, check in at a venue or register a team to open the ledger.")
        } else {
            store.transactions.forEachIndexed { index, tx ->
                if (index > 0) RowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(sourceTint(tx.source)),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tx.title, style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                        Text(
                            text = "${tx.timestampLabel} · ${tx.detail}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onSurfaceMuted,
                        )
                    }
                    Text(
                        text = signedPoints(tx.pointsDelta),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tx.pointsDelta >= 0) tokens.success else tokens.liveRed,
                    )
                }
            }
            Text(
                text = "Every entry is graded by the URJA scoring engine — your balance is always the sum of this page.",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.onSurfaceMuted,
            )
        }
    }
}

@Composable
private fun sourceTint(source: PointSource): Color {
    val tokens = LocalEraTokens.current
    return when (source) {
        PointSource.PREDICTION -> tokens.primary
        PointSource.ATTENDANCE -> tokens.success
        PointSource.BONUS -> tokens.secondary
        PointSource.REDEMPTION -> tokens.liveRed
    }
}

private fun signedPoints(delta: Int): String =
    if (delta > 0) "+${formatPoints(delta)}" else formatPoints(delta)

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Registrations
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun RegistrationsCard(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    ProfileCard(
        title = "My registrations",
        trailing = countLabel(store.registrations.size, "entry", "entries"),
    ) {
        if (store.registrations.isEmpty()) {
            EmptyLine("No teams entered yet. Every approved registration adds +50 pts to your pass.")
        } else {
            store.registrations.forEachIndexed { index, registration ->
                if (index > 0) RowDivider()
                val event = store.events.firstOrNull { it.id == registration.eventId }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = registration.eventName,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(registration.status.label, registrationTint(registration.status))
                    }
                    Text(
                        text = registration.teamName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.secondary,
                    )
                    Text(
                        text = event?.let { "${it.scheduleLabel} · ${it.venueName}" } ?: "Schedule to be announced",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )
                    Text(
                        text = "Team of ${registration.members.size} · Captain ${registration.captainContact}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                    )
                    Text(
                        text = "${registration.members.joinToString(", ")}  ·  Submitted ${registration.submittedAtLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun countLabel(count: Int, singular: String, plural: String = singular + "s"): String =
    "$count " + if (count == 1) singular else plural

@Composable
private fun registrationTint(status: RegistrationStatus): Color {
    val tokens = LocalEraTokens.current
    return when (status) {
        RegistrationStatus.APPROVED -> tokens.success
        RegistrationStatus.PENDING -> tokens.warning
        RegistrationStatus.REJECTED -> tokens.liveRed
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Predictions
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun PredictionsCard(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    val rows = store.matches.mapNotNull { match ->
        store.predictions[match.id]?.let { prediction -> match to prediction }
    }

    ProfileCard(
        title = "My predictions",
        trailing = "${rows.size} saved · ${rows.count { it.second.isGraded }} graded",
    ) {
        if (rows.isEmpty()) {
            EmptyLine("No calls yet. Picks lock at the first whistle — choose a winner before then.")
        } else {
            rows.forEachIndexed { index, (match, prediction) ->
                if (index > 0) RowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${match.teamAShort} vs ${match.teamBShort}",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        when {
                            prediction.isGraded -> Text(
                                text = "+${formatPoints(prediction.pointsAwarded)} pts",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.success,
                            )

                            match.status == MatchStatus.LIVE -> Text(
                                text = "LOCKED",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                color = tokens.liveRed,
                            )

                            else -> Text(
                                text = "AWAITING RESULT",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                color = tokens.onSurfaceMuted,
                            )
                        }
                    }
                    Text(
                        text = "${match.sport} · ${match.stage} · ${match.dayLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )
                    Text(
                        text = "Your pick: ${prediction.pickedWinner}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onBackground,
                    )
                    if (prediction.bonusAnswers.isNotEmpty()) {
                        Text(
                            text = prediction.bonusAnswers.values.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.onSurfaceMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    prediction.gradingBreakdown.forEach { line ->
                        Text(
                            text = "— $line",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onSurfaceMuted,
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Attendance
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun AttendanceCard(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    val records = store.checkIns.values.toList().reversed()

    ProfileCard(
        title = "Attendance",
        trailing = "${records.count { it.status == CheckInStatus.VERIFIED }} verified",
    ) {
        if (records.isEmpty()) {
            EmptyLine("No venue check-ins yet. Photo + GPS proof from the stands earns +150 pts.")
        } else {
            records.forEachIndexed { index, record ->
                if (index > 0) RowDivider()
                val match = store.getMatchById(record.matchId)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = record.venueName,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(record.status.label, checkInTint(record.status))
                    }
                    Text(
                        text = record.timestampLabel + " · " + (
                            match?.let { "${it.teamAShort} vs ${it.teamBShort}" } ?: "Fest fixture"
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )
                    Text(
                        text = "${record.photoSourceLabel} · GPS ${record.distanceMeters}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                    )
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )
                    if (record.pointsAwarded > 0) {
                        Text(
                            text = "+${formatPoints(record.pointsAwarded)} pts credited",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.success,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun checkInTint(status: CheckInStatus): Color {
    val tokens = LocalEraTokens.current
    return when (status) {
        CheckInStatus.VERIFIED -> tokens.success
        CheckInStatus.PENDING -> tokens.warning
        CheckInStatus.DECLINED -> tokens.liveRed
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Redemptions
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun RedemptionsCard(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    ProfileCard(
        title = "Redemptions",
        trailing = countLabel(store.redeemedVouchers.size, "voucher"),
    ) {
        if (store.redeemedVouchers.isEmpty()) {
            EmptyLine("Nothing claimed yet. Points trade for jerseys, pin packs and courtside passes in VIJAY.")
        } else {
            store.redeemedVouchers.forEachIndexed { index, voucher ->
                if (index > 0) RowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = voucher.goodieName,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "−${formatPoints(voucher.pointsSpent)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.liveRed,
                        )
                    }
                    Text(
                        text = "Redeemed ${voucher.redeemedAtLabel} · ${voucher.pickupDesk}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.onSurfaceMuted,
                    )
                    Surface(
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(tokens.cardRadius * 0.6f),
                        border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = voucher.code,
                                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.6.sp),
                                color = tokens.onBackground,
                            )
                            Text(
                                text = "SHOW AT DESK",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                color = tokens.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Settings
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun SettingsCard(store: UrjaAppStore) {
    val prefs = store.notificationPrefs
    ProfileCard(title = "Settings & notifications") {
        PrefRow(
            label = "Reduced motion",
            hint = "Calmer fades between the four era chapters.",
            checked = store.reducedMotionEnabled,
            onCheckedChange = { store.toggleReducedMotion(it) },
        )
        RowDivider()
        PrefRow(
            label = "Match starting soon",
            hint = "A nudge 30 minutes before your starred matches.",
            checked = prefs.matchStarting,
            onCheckedChange = { store.updateNotificationPrefs(prefs.copy(matchStarting = it)) },
        )
        RowDivider()
        PrefRow(
            label = "Official results posted",
            hint = "Final scores and auto-graded predictions.",
            checked = prefs.resultsPosted,
            onCheckedChange = { store.updateNotificationPrefs(prefs.copy(resultsPosted = it)) },
        )
        RowDivider()
        PrefRow(
            label = "Live stream alerts",
            hint = "Go-live pings from the URJA TV channels.",
            checked = prefs.liveStreams,
            onCheckedChange = { store.updateNotificationPrefs(prefs.copy(liveStreams = it)) },
        )
        RowDivider()
        PrefRow(
            label = "Points awarded",
            hint = "Check-ins, prediction grades and redemption receipts.",
            checked = prefs.pointsAwarded,
            onCheckedChange = { store.updateNotificationPrefs(prefs.copy(pointsAwarded = it)) },
        )
    }
}

@Composable
private fun PrefRow(
    label: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalEraTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onPrimary,
                checkedTrackColor = tokens.primary,
            ),
        )
    }
}

@Composable
private fun SessionAction(store: UrjaAppStore) {
    val tokens = LocalEraTokens.current
    if (store.isSignedIn) {
        OutlinedButton(
            onClick = { store.signOut() },
            border = BorderStroke(1.2.dp, tokens.liveRed),
            shape = RoundedCornerShape(tokens.cardRadius),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(
                text = "SIGN OUT OF THIS PASS",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                color = tokens.liveRed,
            )
        }
    } else {
        Button(
            onClick = { store.navigate(UrjaRoute.SignIn) },
            colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
            shape = RoundedCornerShape(tokens.cardRadius),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text(
                text = "SIGN IN / CREATE ATHLETE PASS",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Shared bits
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun ProfileCard(
    title: String,
    trailing: String? = null,
    content: @Composable () -> Unit,
) {
    val tokens = LocalEraTokens.current
    EraCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                    color = tokens.primary,
                )
                if (trailing != null) {
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.onSurfaceMuted,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun RowDivider() {
    val tokens = LocalEraTokens.current
    HorizontalDivider(thickness = 1.dp, color = tokens.border.copy(alpha = 0.22f))
}

@Composable
private fun StatusPill(label: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun EmptyLine(text: String) {
    val tokens = LocalEraTokens.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = tokens.onSurfaceMuted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
