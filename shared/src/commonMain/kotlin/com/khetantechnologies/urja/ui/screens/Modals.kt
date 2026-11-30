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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.Perforation
import com.khetantechnologies.urja.ui.components.ProgressPill
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper

/**
 * The three sheets the design file draws as full-height frames: offline check-in verification,
 * the notification inbox and the enlarged ticket stub.
 */
@Composable
fun FestModalSheet(modal: FestModal, store: UrjaAppStore, onClose: () -> Unit) {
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
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Paper.page)
                .border(1.dp, Paper.gold, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        ) {
            Box(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Paper.border))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PageMargin)
                    .padding(bottom = 24.dp),
            ) {
                when (modal) {
                    FestModal.OFFLINE_VERIFICATION -> CheckInSheet(store, onClose)
                    FestModal.NOTIFICATIONS -> NotificationsSheet(onClose)
                    FestModal.TICKET_STUB -> TicketSheet(onClose)
                }
            }
        }
    }
}

@Composable
private fun SheetHeading(title: String, subtitle: String, onClose: () -> Unit) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = type.h1, color = Paper.ink)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = type.meta, color = Paper.body)
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Paper.card)
                .border(1.dp, Paper.gold, CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(14.dp), tint = Paper.ink)
        }
    }
}

@Composable
private fun CheckInSheet(store: UrjaAppStore, onClose: () -> Unit) {
    val type = LocalPaperType.current
    var option by remember { mutableStateOf(0) }
    val match = store.matches.firstOrNull { it.id == "m_cric_live" }

    SheetHeading(
        title = "Offline\nVerification",
        subtitle = "Prove you are at the arena to claim +150 URJA Coins.",
        onClose = onClose,
    )
    Spacer(Modifier.height(16.dp))

    listOf(
        "Scan Arena QR" to "Fastest — point at the gate board",
        "Enable Location + Camera" to "Fallback — geofence and photo proof",
    ).forEachIndexed { index, (title, body) ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (option == index) Paper.activeTint else Paper.card)
                .border(if (option == index) 2.dp else 1.dp, Paper.gold, RoundedCornerShape(12.dp))
                .clickable { option = index }
                .padding(if (option == index) 12.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Paper.dark),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (index == 0) Icons.Outlined.QrCode2 else Icons.Outlined.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Paper.gold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = type.title, color = Paper.ink)
                Spacer(Modifier.height(2.dp))
                Text(body, style = type.meta, color = Paper.body)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.dark)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("OPTION ${index + 1}", style = type.label, color = Paper.gold)
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    Spacer(Modifier.height(8.dp))
    if (match != null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Paper.card)
                .border(1.dp, Paper.border, RoundedCornerShape(12.dp))
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("CHECKING IN AT", style = type.label, color = Paper.goldInk)
                Spacer(Modifier.height(2.dp))
                Text("${match.teamA} vs ${match.teamB}", style = type.rowTitle, color = Paper.ink)
                Spacer(Modifier.height(2.dp))
                Text("${match.venueName} • ${match.clockOrDetail}", style = type.meta, color = Paper.body)
            }
            EraBadge(FestShowcase.eraForDay(match.dayNumber))
        }
    }

    Spacer(Modifier.height(16.dp))
    Text("REQUIREMENTS", style = type.label, color = Paper.ink)
    Spacer(Modifier.height(8.dp))
    listOf(
        "Within 50 m of the venue geofence",
        "Only while the match is LIVE",
        "One verified check-in per day",
    ).forEach { rule ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.successInk)
            Spacer(Modifier.width(8.dp))
            Text(rule, style = type.meta, color = Paper.bodyDeep)
        }
    }

    Spacer(Modifier.height(16.dp))
    Text(
        "Check-ins are verified against the arena geofence. Fake submissions lock your account for the rest of the day.",
        style = type.meta,
        color = Paper.muted,
    )

    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(9999.dp))
                .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text("Cancel", style = type.button, color = Paper.ink)
        }
        Box(
            Modifier
                .weight(1.6f)
                .height(44.dp)
                .clip(RoundedCornerShape(9999.dp))
                .background(Paper.gold)
                .clickable {
                    store.submitVenueCheckIn(
                        matchId = match?.id ?: "m_cric_live",
                        photoSourceLabel = if (option == 0) "Arena QR" else "Camera + GPS",
                        distanceMeters = 22,
                    )
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Submit Proof & Claim +150 🪙", style = type.button, color = Paper.ink)
        }
    }
}

@Composable
private fun NotificationsSheet(onClose: () -> Unit) {
    val type = LocalPaperType.current
    SheetHeading(
        title = "Notifications",
        subtitle = "3 unread • predictions, stamps and gate alerts.",
        onClose = onClose,
    )
    Spacer(Modifier.height(16.dp))

    FestShowcase.notifications.forEachIndexed { index, item ->
        if (index > 0) Hairline()
        val toneBg = when (item.tone) {
            FestShowcase.Tone.DARK -> Paper.dark
            FestShowcase.Tone.SUCCESS -> Paper.success
            FestShowcase.Tone.GOLD -> Paper.gold
        }
        val toneFg = when (item.tone) {
            FestShowcase.Tone.DARK -> Paper.gold
            FestShowcase.Tone.SUCCESS -> Paper.white
            FestShowcase.Tone.GOLD -> Paper.ink
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp)) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(toneBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = toneFg)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.label, style = type.label, color = Paper.goldInk)
                    Spacer(Modifier.weight(1f))
                    Text(item.timeLabel, style = type.monoCode, color = Paper.muted)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.body, style = type.meta, color = Paper.bodyDeep)
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(Paper.gold)
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Text("Mark All Read & Close", style = type.button, color = Paper.ink)
    }
}

@Composable
private fun TicketSheet(onClose: () -> Unit) {
    val type = LocalPaperType.current
    val stub = FestShowcase.ticketStubs.first()

    SheetHeading(
        title = "Entry Pass",
        subtitle = "Show this stub at the gate. Screenshot works offline.",
        onClose = onClose,
    )
    Spacer(Modifier.height(16.dp))

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("URJA'27 • TIET PATIALA", style = type.label, color = Paper.goldInk)
        Spacer(Modifier.height(8.dp))
        Text(stub.title, style = type.h1, color = Paper.ink)
        Spacer(Modifier.height(4.dp))
        Text(stub.where, style = type.meta, color = Paper.bodyDeep)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("DATE", style = type.label, color = Paper.muted)
                Text("26 NOV 2026", style = type.monoValue, color = Paper.ink)
            }
            Column {
                Text("GATE", style = type.label, color = Paper.muted)
                Text("06:30 PM", style = type.monoValue, color = Paper.ink)
            }
            Column {
                Text("PASS", style = type.label, color = Paper.muted)
                Text(stub.code, style = type.monoValue, color = Paper.goldInk)
            }
        }
        Spacer(Modifier.height(16.dp))
        Perforation()
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Paper.page)
                .border(1.dp, Paper.gold, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.QrCode2, contentDescription = "QR code", modifier = Modifier.size(96.dp), tint = Paper.ink)
        }
        Spacer(Modifier.height(12.dp))
        Text(stub.statusLabel, style = type.label, color = Paper.successInk)
        Spacer(Modifier.height(12.dp))
        ProgressPill(fraction = 0.62f, track = Paper.page)
        Spacer(Modifier.height(6.dp))
        Text("Gate closes in 42 mins", style = type.meta, color = Paper.body)
    }

    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(9999.dp))
                .background(Paper.gold)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text("Add to Wallet", style = type.button, color = Paper.ink)
        }
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(9999.dp))
                .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text("Close", style = type.button, color = Paper.ink)
        }
    }
}
