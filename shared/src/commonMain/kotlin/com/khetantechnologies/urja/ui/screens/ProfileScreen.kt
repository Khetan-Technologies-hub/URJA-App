package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.accentFor

/**
 * `5. Profile & 4-Era Passport` (390×943): athlete identity, the four era stamps, the perforated
 * ticket wallet and the coin ledger.
 */
@Composable
fun ProfileScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    val user = store.currentUser
    val name = user?.name ?: "Guest Athlete"
    val college = user?.college ?: "TIET Patiala"
    val roll = user?.rollNumber ?: "—"
    val stamped = FestShowcase.stamps.count { it.verified }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(16.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Paper.card)
                .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
                .padding(17.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(80.dp)) {
                Box(
                    Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Paper.page)
                        .border(2.dp, Paper.gold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name.split(" ").take(2).joinToString("") { it.take(1) },
                        style = type.display.copy(fontSize = 28.sp),
                        color = Paper.goldInk,
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 12.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.dark)
                        .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(FestShowcase.RANK_NAME, style = type.label, color = Paper.gold)
                }
            }
            Column(Modifier.weight(1f).padding(top = 2.dp)) {
                Text(name, style = type.h2, color = Paper.ink)
                Spacer(Modifier.height(4.dp))
                Text("$college • Host Contingent", style = type.meta, color = Paper.bodyDeep)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Paper.dark)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("${formatPoints(store.pointsBalance)} 🪙", style = type.monoCode, color = Paper.gold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Roll #$roll", style = type.label, color = Paper.goldInk)
                }
            }
        }

        Spacer(Modifier.height(SectionGap))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("4-Era Digital Passport", style = type.h2, color = Paper.ink)
            Spacer(Modifier.weight(1f))
            Text("$stamped / 4 STAMPED", style = type.monoCode, color = Paper.goldInk)
        }
        Spacer(Modifier.height(8.dp))
        FestShowcase.stamps.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { stamp -> StampTile(stamp, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(SectionGap - 8.dp))
        SectionTitle("My Tickets Wallet", hint = "View Full Stub", onHint = { onModal(FestModal.TICKET_STUB) })
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(FestShowcase.ticketStubs) { stub ->
                TicketStubCard(stub) { onModal(FestModal.TICKET_STUB) }
            }
        }

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Coin Ledger")
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Paper.card)
                .border(1.dp, Paper.gold, RoundedCornerShape(16.dp)),
        ) {
            store.transactions.take(5).forEachIndexed { index, tx ->
                if (index > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tx.title, style = type.rowTitle, color = Paper.ink)
                        Spacer(Modifier.height(2.dp))
                        Text("${tx.timestampLabel} • ${tx.detail}", style = type.meta, color = Paper.body, maxLines = 1)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        (if (tx.pointsDelta >= 0) "+" else "") + "${tx.pointsDelta} 🪙",
                        style = type.monoValue,
                        color = if (tx.pointsDelta >= 0) Paper.successInk else Paper.ink,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StampTile(stamp: FestShowcase.PassportStamp, modifier: Modifier) {
    val type = LocalPaperType.current
    val accent = accentFor(stamp.era)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (stamp.verified) Paper.card else Paper.page)
            .border(
                if (stamp.verified) 1.dp else 2.dp,
                Paper.gold,
                RoundedCornerShape(12.dp),
            )
            .padding(if (stamp.verified) 13.dp else 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stamp.era.title,
                style = type.h2,
                color = if (stamp.verified) accent.fill else Paper.body,
            )
            Spacer(Modifier.weight(1f))
            Icon(
                if (stamp.verified) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (stamp.verified) Paper.successInk else Paper.goldInk,
            )
        }
        Spacer(Modifier.height(4.dp))
        if (stamp.verified) {
            Text("Verified Offline ✓", style = type.label, color = Paper.successInk)
            Spacer(Modifier.height(4.dp))
            Text(stamp.venue, style = type.meta, color = Paper.body)
        } else {
            Text(
                stamp.lockedHint ?: "",
                style = type.meta,
                color = Paper.bodyDeep,
            )
        }
    }
}

@Composable
private fun TicketStubCard(stub: FestShowcase.TicketStub, onClick: () -> Unit) {
    val type = LocalPaperType.current
    Box(
        Modifier
            .width(288.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stub.code, style = type.monoCode, color = Paper.goldInk)
                Spacer(Modifier.height(4.dp))
                Text(stub.title, style = type.h2, color = Paper.ink)
                Spacer(Modifier.height(4.dp))
                Text(stub.where, style = type.meta, color = Paper.bodyDeep)
                Spacer(Modifier.height(4.dp))
                Text(
                    stub.statusLabel,
                    style = type.label,
                    color = if (stub.active) Paper.successInk else Paper.goldInk,
                )
            }
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Paper.page)
                    .border(1.dp, Paper.gold, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(32.dp), tint = Paper.ink)
            }
        }
        // Semicircular die-cut notches.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-8).dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Paper.page)
                .border(1.dp, Paper.gold, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 8.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Paper.page)
                .border(1.dp, Paper.gold, CircleShape),
        )
    }
}
