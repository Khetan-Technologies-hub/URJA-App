package com.khetantechnologies.urja.ui.screens

import com.khetantechnologies.urja.ui.components.CloseButton
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.notifications.NotificationPermissionStatus
import com.khetantechnologies.urja.notifications.getNotificationPermissionStatus
import com.khetantechnologies.urja.notifications.openNotificationSettings
import com.khetantechnologies.urja.state.CHECK_IN_CLOSED_NOTE
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LabelValue
import com.khetantechnologies.urja.ui.components.SpreadRow
import com.khetantechnologies.urja.ui.theme.isLargeText
import androidx.compose.ui.platform.LocalDensity
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Perforation
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SlotMeter
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.LocalReducedMotion
import com.khetantechnologies.urja.ui.theme.Motion
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * The three sheets the design file draws as full-height frames: offline check-in verification,
 * the notification inbox and the enlarged ticket stub.
 */
@Composable
fun AnimatedVisibilityScope.FestModalSheet(modal: FestModal, store: UrjaAppStore, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x66130F0A))
                // Tap-outside-to-close is for touch; readers close via the sheet's dismiss action.
                .clearAndSetSemantics {}
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        // Under reduced motion the plate doesn't slide; it fades with the container.
        val reducedMotion = LocalReducedMotion.current
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .animateEnterExit(
                    enter = if (reducedMotion) EnterTransition.None else slideInVertically(
                        animationSpec = tween(Motion.enter, easing = Motion.standard),
                        initialOffsetY = { it },
                    ),
                    exit = if (reducedMotion) ExitTransition.None else slideOutVertically(
                        animationSpec = tween(Motion.exit, easing = Motion.leaving),
                        targetOffsetY = { it },
                    ),
                )
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .background(Paper.pageGradient)
                .border(1.dp, Paper.goldInk, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
                .semantics {
                    paneTitle = when (modal) {
                        FestModal.OFFLINE_VERIFICATION -> "Check-in"
                        FestModal.NOTIFICATIONS -> "Notifications"
                        FestModal.TICKET_STUB -> "Ticket"
                    }
                    dismiss(label = "Close") { onClose(); true }
                }
                // Keeps the sheet's actions clear of the system gesture bar.
                .navigationBarsPadding(),
        ) {
            Box(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Paper.border),
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PageMargin)
                    .padding(bottom = Space.xl),
            ) {
                when (modal) {
                    FestModal.OFFLINE_VERIFICATION -> CheckInSheet(store, onClose)
                    FestModal.NOTIFICATIONS -> NotificationsSheet(store, onClose)
                    FestModal.TICKET_STUB -> TicketSheet(onClose)
                }
            }
        }
    }
}

/** Eyebrow, headline, one line of support copy, and the close control in the trailing corner. */
@Composable
private fun SheetHeading(eyebrow: String, title: String, subtitle: String, onClose: () -> Unit) {
    val type = LocalPaperType.current
    Spacer(Modifier.height(Space.md))
    // At large text the close button moves up beside the eyebrow, so the title gets the full
    // width ("Notifications" split mid-word at 200% on a 360 dp phone, audit #66).
    val large = LocalDensity.current.isLargeText
    val close = @Composable { CloseButton(onClick = onClose, background = Paper.card, borderColor = Paper.ruleStrong) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            SpreadRow {
                Text(eyebrow, style = type.eyebrow, color = Paper.goldInk)
                if (large) close()
            }
            Spacer(Modifier.height(4.dp))
            Text(title, style = type.h1, color = Paper.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = type.meta, color = Paper.mutedInk)
        }
        if (!large) {
            Spacer(Modifier.width(Space.sm))
            close()
        }
    }
}

@Composable
private fun CheckInSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    var option by remember { mutableStateOf(0) }
    // Only a LIVE match can be checked in to; null means nothing is live and the sheet cannot submit (#67).
    val match = store.checkInMatch

    SheetHeading(
        eyebrow = "PROOF OF PRESENCE",
        title = "Offline\nVerification",
        subtitle = "Prove you are at the arena to claim +150 URJA Coins.",
        onClose = onClose,
    )
    Spacer(Modifier.height(Space.md))

    listOf(
        "Scan Arena QR" to "Fastest — point at the gate board",
        "Enable Location + Camera" to "Fallback — geofence and photo proof",
    ).forEachIndexed { index, (title, body) ->
        PaperCard(
            padding = Space.sm,
            selected = option == index,
            onClick = { option = index },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(Radius.control))
                        .background(if (option == index) Paper.ink else Paper.page)
                        .then(
                            if (option == index) Modifier else Modifier.border(1.dp, Paper.goldInk, RoundedCornerShape(Radius.control)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (index == 0) Icons.Outlined.QrCode2 else Icons.Outlined.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (option == index) Paper.page else Paper.goldInk,
                    )
                }
                Spacer(Modifier.width(Space.sm))
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.title, color = Paper.ink)
                    Spacer(Modifier.height(2.dp))
                    Text(body, style = type.meta, color = Paper.mutedInk)
                }
                Spacer(Modifier.width(Space.xs))
                Text(
                    if (option == index) "SELECTED" else "OPTION ${index + 1}",
                    style = type.eyebrow,
                    color = if (option == index) Paper.goldInk else Paper.mutedInk,
                )
            }
        }
        Spacer(Modifier.height(Space.xs))
    }

    Spacer(Modifier.height(Space.sm))
    if (match == null) {
        PaperCard(padding = Space.sm) {
            Text(CHECK_IN_CLOSED_NOTE, style = type.meta, color = Paper.mutedInk)
        }
    } else {
        PaperCard(padding = Space.sm) {
            // At large text the badge moves up beside the eyebrow, so the match name gets the full
            // width instead of splitting "Chandigarh" (audit #66).
            val large = LocalDensity.current.isLargeText
            val era = FestShowcase.eraForDay(match.dayNumber)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SpreadRow {
                        Text("CHECKING IN AT", style = type.eyebrow, color = Paper.mutedInk)
                        if (large) EraBadge(era)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text("${match.teamA} vs ${match.teamB}", style = type.title, color = Paper.ink)
                    Spacer(Modifier.height(3.dp))
                    Text("${match.venueName} • ${match.clockOrDetail}", style = type.meta, color = Paper.mutedInk)
                }
                if (!large) EraBadge(era)
            }
        }
    }

    Spacer(Modifier.height(Space.md))
    Text("REQUIREMENTS", style = type.eyebrow, color = Paper.ink)
    Spacer(Modifier.height(Space.xs))
    listOf(
        "Within 50 m of the venue geofence",
        "Only while the match is LIVE",
        "One verified check-in per day",
    ).forEach { rule ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Paper.successInk,
            )
            Spacer(Modifier.width(Space.xs))
            Text(rule, style = type.meta, color = Paper.mutedInk)
        }
    }

    Spacer(Modifier.height(Space.md))
    Text(
        "Check-ins are verified against the arena geofence. Fake submissions lock your account for the rest of the day.",
        style = type.meta,
        color = Paper.mutedInk,
    )

    Spacer(Modifier.height(Space.md))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        SecondaryButton(
            text = "Cancel",
            onClick = onClose,
            modifier = Modifier.weight(1f),
        )
        PrimaryButton(
            text = "Submit & Claim +150",
            onClick = {
                val live = match ?: return@PrimaryButton
                store.submitVenueCheckIn(
                    matchId = live.id,
                    photoSourceLabel = if (option == 0) "Arena QR" else "Camera + GPS",
                    distanceMeters = 22,
                )
                onClose()
            },
            modifier = Modifier.weight(1.6f),
            enabled = match != null,
        )
    }
}

@Composable
private fun NotificationsSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    var permissionStatus by remember { mutableStateOf(NotificationPermissionStatus.UNDETERMINED) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        permissionStatus = getNotificationPermissionStatus()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            permissionStatus = getNotificationPermissionStatus()
        }
    }

    SheetHeading(
        eyebrow = "INBOX",
        title = "Notifications",
        subtitle = "SAMPLE ALERTS • Control device notifications below.",
        onClose = onClose,
    )
    Spacer(Modifier.height(Space.md))

    if (permissionStatus == NotificationPermissionStatus.DENIED) {
        PaperCard(padding = Space.sm) {
            Text("DEVICE NOTIFICATIONS ARE OFF", style = type.eyebrow, color = Paper.goldInk)
            Spacer(Modifier.height(4.dp))
            Text(
                "Allow notifications in your device settings to receive match alerts. Your in-app inbox still works.",
                style = type.meta,
                color = Paper.ink,
            )
            Spacer(Modifier.height(Space.sm))
            SecondaryButton(
                text = "Open notification settings",
                onClick = ::openNotificationSettings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(Space.md))
    }

    Text("DEVICE ALERT CATEGORIES", style = type.eyebrow, color = Paper.goldInk)
    Spacer(Modifier.height(Space.xs))
    NotificationPreferenceRow(
        title = "Match starting",
        description = "Kickoff and start-time reminders",
        checked = store.notificationPrefs.matchStarting,
        onCheckedChange = { enabled ->
            store.updateNotificationPrefs(store.notificationPrefs.copy(matchStarting = enabled))
        },
    )
    Hairline()
    NotificationPreferenceRow(
        title = "Live updates",
        description = "In-progress score and status changes",
        checked = store.notificationPrefs.liveStreams,
        onCheckedChange = { enabled ->
            store.updateNotificationPrefs(store.notificationPrefs.copy(liveStreams = enabled))
        },
    )
    Hairline()
    NotificationPreferenceRow(
        title = "Results posted",
        description = "Final scores and prediction results",
        checked = store.notificationPrefs.resultsPosted,
        onCheckedChange = { enabled ->
            store.updateNotificationPrefs(store.notificationPrefs.copy(resultsPosted = enabled))
        },
    )
    Hairline()
    NotificationPreferenceRow(
        title = "Points awarded",
        description = "Points and achievement updates",
        checked = store.notificationPrefs.pointsAwarded,
        onCheckedChange = { enabled ->
            store.updateNotificationPrefs(store.notificationPrefs.copy(pointsAwarded = enabled))
        },
    )
    Spacer(Modifier.height(Space.md))
    Text("SAMPLE IN-APP ALERTS", style = type.eyebrow, color = Paper.goldInk)
    Spacer(Modifier.height(Space.xs))

    FestShowcase.notifications.forEachIndexed { index, item ->
        if (index > 0) Hairline()
        val toneBg = when (item.tone) {
            FestShowcase.Tone.DARK -> Paper.dark
            FestShowcase.Tone.SUCCESS -> Paper.success
            FestShowcase.Tone.GOLD -> Paper.gold
        }
        val toneFg = when (item.tone) {
            FestShowcase.Tone.DARK -> Paper.page
            FestShowcase.Tone.SUCCESS -> Paper.white
            FestShowcase.Tone.GOLD -> Paper.ink
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.sm)) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(toneBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = toneFg)
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                // The time drops to its own line at large text instead of being squeezed (audit #66).
                SpreadRow {
                    Text(item.label, style = type.eyebrow, color = Paper.goldInk)
                    Text(item.timeLabel, style = type.monoCode, color = Paper.mutedInk)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.body, style = type.meta, color = Paper.ink)
            }
        }
    }

    Spacer(Modifier.height(Space.md))
    PrimaryButton(
        text = "Mark All Read & Close",
        onClick = onClose,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val type = LocalPaperType.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The switch reads the title and description itself, so readers skip these texts;
        // otherwise a screen reader reaches them twice (TalkBack pass, #123).
        val shownOnly = Modifier.semantics { hideFromAccessibility() }
        Column(Modifier.weight(1f).padding(end = Space.sm)) {
            Text(title, style = type.label, color = Paper.ink, modifier = shownOnly)
            Text(description, style = type.meta, color = Paper.mutedInk, modifier = shownOnly)
        }
        val switchSemantics = Modifier.semantics {
            contentDescription = "$title. $description"
            stateDescription = if (checked) "On" else "Off"
        }
        if (LocalReducedMotion.current) {
            StillSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = switchSemantics)
        } else {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = switchSemantics,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Paper.page,
                    checkedTrackColor = Paper.goldInk,
                    uncheckedThumbColor = Paper.mutedInk,
                    uncheckedTrackColor = Paper.card,
                    uncheckedBorderColor = Paper.ruleStrong,
                ),
            )
        }
    }
}

/**
 * The notification switch under reduced motion: the same size and colours as the Material
 * switch above, but the thumb changes side instantly instead of sliding.
 */
@Composable
private fun StillSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier) {
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(if (checked) Paper.goldInk else Paper.card)
            .then(if (checked) Modifier else Modifier.border(2.dp, Paper.ruleStrong, CircleShape))
            .padding(horizontal = if (checked) 4.dp else 8.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(if (checked) 24.dp else 16.dp)
                .clip(CircleShape)
                .background(if (checked) Paper.page else Paper.mutedInk),
        )
    }
}

@Composable
private fun TicketSheet(onClose: () -> Unit) {
    val type = LocalPaperType.current
    val stub = FestShowcase.ticketStubs.first()

    SheetHeading(
        eyebrow = "GATE PASS",
        title = "Entry Pass",
        subtitle = "Show this stub at the gate. Screenshot works offline.",
        onClose = onClose,
    )
    Spacer(Modifier.height(Space.md))

    PaperCard(padding = Space.md) {
        // At large text the pill drops below the eyebrow instead of stacking letter by letter (audit #66).
        SpreadRow {
            Text("URJA'27 • TIET PATIALA", style = type.eyebrow, color = Paper.goldInk)
            Pill("OFFLINE READY", Paper.page, Paper.goldInk, borderColor = Paper.goldInk)
        }
        Spacer(Modifier.height(8.dp))
        Text(stub.title, style = type.h1, color = Paper.ink)
        Spacer(Modifier.height(4.dp))
        Text(stub.where, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.md))
        if (LocalDensity.current.isLargeText) {
            // Thirds are too narrow at large text: "#URJ-4092" split across lines (audit #66).
            SpreadRow {
                LabelValue("Date", "26 NOV")
                LabelValue("Gate", "06:30 PM")
                LabelValue("Pass", stub.code, valueColor = Paper.goldInk)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                LabelValue("Date", "26 NOV", Modifier.weight(1f))
                LabelValue("Gate", "06:30 PM", Modifier.weight(1f))
                LabelValue("Pass", stub.code, Modifier.weight(1f), Paper.goldInk)
            }
        }
        Spacer(Modifier.height(Space.md))
        Perforation()
        Spacer(Modifier.height(Space.md))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(148.dp)
                .clip(RoundedCornerShape(Radius.control))
                .background(Paper.pageGradient)
                .border(1.dp, Paper.ruleStrong, RoundedCornerShape(Radius.control)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.QrCode2, contentDescription = "QR code", modifier = Modifier.size(96.dp), tint = Paper.ink)
        }
        Spacer(Modifier.height(Space.sm))
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            Pill(stub.statusLabel.uppercase(), Paper.success, Paper.white)
        }
        Spacer(Modifier.height(Space.md))
        SlotMeter(fraction = 0.62f, track = Paper.white)
        Spacer(Modifier.height(6.dp))
        Text("Gate closes in 42 mins", style = type.eyebrow, color = Paper.mutedInk)
    }

    Spacer(Modifier.height(Space.md))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        PrimaryButton(
            text = "Add to Wallet",
            onClick = onClose,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(
            text = "Close",
            onClick = onClose,
            modifier = Modifier.weight(1f),
        )
    }
}
