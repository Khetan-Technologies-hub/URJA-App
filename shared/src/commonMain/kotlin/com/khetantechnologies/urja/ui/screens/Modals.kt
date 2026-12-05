package com.khetantechnologies.urja.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.notifications.MatchNotificationCategory
import com.khetantechnologies.urja.notifications.NotificationPermissionStatus
import com.khetantechnologies.urja.notifications.openNotificationSettings
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LabelValue
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Perforation
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.PrimaryButton
import com.khetantechnologies.urja.ui.components.SecondaryButton
import com.khetantechnologies.urja.ui.components.SlotMeter
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .animateEnterExit(
                    enter = slideInVertically(
                        animationSpec = tween(Motion.enter, easing = Motion.standard),
                        initialOffsetY = { it },
                    ),
                    exit = slideOutVertically(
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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, style = type.eyebrow, color = Paper.goldInk)
            Spacer(Modifier.height(4.dp))
            Text(title, style = type.h1, color = Paper.ink)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = type.meta, color = Paper.mutedInk)
        }
        Spacer(Modifier.width(Space.sm))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Paper.card)
                .border(1.dp, Paper.ruleStrong, CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(15.dp), tint = Paper.ink)
        }
    }
}

@Composable
private fun CheckInSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    var option by remember { mutableStateOf(0) }
    val match = store.matches.firstOrNull { it.id == "m_cric_live" }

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
    if (match != null) {
        PaperCard(padding = Space.sm) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CHECKING IN AT", style = type.eyebrow, color = Paper.mutedInk)
                    Spacer(Modifier.height(3.dp))
                    Text("${match.teamA} vs ${match.teamB}", style = type.title, color = Paper.ink)
                    Spacer(Modifier.height(3.dp))
                    Text("${match.venueName} • ${match.clockOrDetail}", style = type.meta, color = Paper.mutedInk)
                }
                EraBadge(FestShowcase.eraForDay(match.dayNumber))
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
                store.submitVenueCheckIn(
                    matchId = match?.id ?: "m_cric_live",
                    photoSourceLabel = if (option == 0) "Arena QR" else "Camera + GPS",
                    distanceMeters = 22,
                )
                onClose()
            },
            modifier = Modifier.weight(1.6f),
        )
    }
}

@Composable
private fun NotificationPreferenceRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val type = LocalPaperType.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = type.bodyText, color = Paper.ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NotificationsSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    val scope = rememberCoroutineScope()
    var permissionStatus by remember {
        mutableStateOf(store.notificationPermissionStatus())
    }
    SheetHeading(
        eyebrow = "INBOX",
        title = "Notifications",
        subtitle = "Sample match alerts • permissions and categories.",
        onClose = onClose,
    )
    Spacer(Modifier.height(Space.md))

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.control))
            .border(1.dp, Paper.border, RoundedCornerShape(Radius.control))
            .background(Paper.page)
            .padding(Space.md),
    ) {
        NotificationPreferenceRow(
            label = "Match starts",
            checked = store.notificationPrefs.matchStarting,
            onCheckedChange = {
                store.updateNotificationPrefs(store.notificationPrefs.copy(matchStarting = it))
            },
        )
        Hairline()
        NotificationPreferenceRow(
            label = "Live score updates",
            checked = store.notificationPrefs.liveStreams,
            onCheckedChange = {
                store.updateNotificationPrefs(store.notificationPrefs.copy(liveStreams = it))
            },
        )
        Hairline()
        NotificationPreferenceRow(
            label = "Final results",
            checked = store.notificationPrefs.resultsPosted,
            onCheckedChange = {
                store.updateNotificationPrefs(store.notificationPrefs.copy(resultsPosted = it))
            },
        )
    }

    Spacer(Modifier.height(Space.sm))
    val permissionText = when (permissionStatus) {
        NotificationPermissionStatus.GRANTED -> "Notification permission granted"
        NotificationPermissionStatus.DENIED -> "Notification permission denied — enable it in device settings"
        NotificationPermissionStatus.UNDETERMINED -> "Notification permission not requested"
    }
    Text(permissionText, style = type.meta, color = Paper.mutedInk)
    Spacer(Modifier.height(Space.sm))
    SecondaryButton(
        text = when (permissionStatus) {
            NotificationPermissionStatus.GRANTED -> "Send sample match start"
            NotificationPermissionStatus.DENIED -> "Open notification settings"
            NotificationPermissionStatus.UNDETERMINED -> "Enable notifications"
        },
        onClick = {
            if (permissionStatus == NotificationPermissionStatus.GRANTED) {
                store.sendDemoMatchNotification(
                    MatchNotificationCategory.MATCH_START,
                    store.matches.firstOrNull { it.status == MatchStatus.UPCOMING }?.id
                        ?: "m_bball_up",
                )
            } else if (permissionStatus == NotificationPermissionStatus.DENIED) {
                openNotificationSettings()
            } else {
                scope.launch {
                    permissionStatus = store.requestNotificationPermission()
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    if (permissionStatus == NotificationPermissionStatus.GRANTED) {
        Spacer(Modifier.height(Space.sm))
        SecondaryButton(
            text = "Send sample live score",
            onClick = {
                store.sendDemoMatchNotification(
                    MatchNotificationCategory.LIVE_UPDATE,
                    store.matches.firstOrNull { it.status == MatchStatus.LIVE }?.id
                        ?: "m_cric_live",
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.sm))
        SecondaryButton(
            text = "Send sample final result",
            onClick = {
                store.sendDemoMatchNotification(
                    MatchNotificationCategory.FINAL_RESULT,
                    store.matches.firstOrNull { it.status == MatchStatus.COMPLETED }?.id
                        ?: "m_hockey_done",
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(Space.md))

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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.label, style = type.eyebrow, color = Paper.goldInk)
                    Spacer(Modifier.weight(1f))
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("URJA'27 • TIET PATIALA", style = type.eyebrow, color = Paper.goldInk)
            Spacer(Modifier.weight(1f))
            Pill("OFFLINE READY", Paper.page, Paper.goldInk, borderColor = Paper.goldInk)
        }
        Spacer(Modifier.height(8.dp))
        Text(stub.title, style = type.h1, color = Paper.ink)
        Spacer(Modifier.height(4.dp))
        Text(stub.where, style = type.meta, color = Paper.mutedInk)
        Spacer(Modifier.height(Space.md))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            LabelValue("Date", "26 NOV", Modifier.weight(1f))
            LabelValue("Gate", "06:30 PM", Modifier.weight(1f))
            LabelValue("Pass", stub.code, Modifier.weight(1f), Paper.goldInk)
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
