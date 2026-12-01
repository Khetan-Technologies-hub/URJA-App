package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.Scoreboard
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LivePill
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.SlotMeter
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.components.cornerBrackets
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import org.jetbrains.compose.resources.painterResource
import urjaapp.shared.generated.resources.Res
import urjaapp.shared.generated.resources.stream_cricket

/**
 * `3. Live Hub` (390×1035): full-bleed stream plate, crowd-hype strip, sport switcher,
 * live scorecards and the settled-prediction strip.
 */
@Composable
fun LiveScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val featured = liveMatches.firstOrNull { it.isStreamed } ?: liveMatches.firstOrNull()
    var sport by remember { mutableStateOf("All Live (${liveMatches.size})") }
    val switches = listOf("All Live (${liveMatches.size})", "Cricket", "Football", "Basketball", "Volleyball")
    val shown = liveMatches.filter {
        sport.startsWith("All Live") || it.sport.equals(sport, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (featured != null) {
            StreamPlate(featured, onCheer = { store.cheerLiveTeamA() })
        }

        Column(Modifier.padding(horizontal = PageMargin)) {
            Spacer(Modifier.height(16.dp))
            FilterChips(options = switches, selected = sport, onSelect = { sport = it })

            Spacer(Modifier.height(SectionGap))
            if (shown.isEmpty()) {
                Text(
                    "No live $sport feed right now — check the schedule.",
                    style = type.meta,
                    color = Paper.muted,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            shown.forEach { match ->
                if (match.sport.equals("Cricket", ignoreCase = true)) CricketCard(match, onModal)
                else FootballCard(match, store, onModal)
                Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(SectionGap - 12.dp))
            SectionTitle("Match Predictions")
            Spacer(Modifier.height(8.dp))
            PredictionStrip(store)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StreamPlate(match: FestMatch, onCheer: () -> Unit) {
    val type = LocalPaperType.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(275.dp)
            .background(Paper.dark),
    ) {
        Box(Modifier.fillMaxWidth().height(219.dp)) {
            Image(
                painterResource(Res.drawable.stream_cricket),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Paper.dark.copy(alpha = 0.70f), Paper.dark.copy(alpha = 0.40f)),
                    ),
                ),
            )
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LivePill("LIVE • ${FestShowcase.STREAM_VIEWERS} WATCHING")
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.dark)
                        .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cam 1: Pitch", style = type.label, color = Paper.page)
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Paper.dark)
                        .border(1.dp, Paper.gold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.NorthEast, contentDescription = "Fullscreen", modifier = Modifier.size(14.dp), tint = Paper.page)
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Paper.dark)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    match.venueName.uppercase(),
                    style = type.label,
                    color = Paper.gold,
                )
                Text(
                    "${match.teamA} vs ${match.teamB}",
                    style = type.h2,
                    color = Paper.page,
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(56.dp)
                .background(Paper.darkRaised)
                .padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("LIVE CROWD HYPE", style = type.label, color = Paper.page)
                    Spacer(Modifier.weight(1f))
                    Text("${FestShowcase.HYPE_PERCENT}%", style = type.monoCode, color = Paper.gold)
                }
                Spacer(Modifier.height(6.dp))
                SlotMeter(
                    fraction = FestShowcase.HYPE_PERCENT / 100f,
                    track = Paper.dark,
                    height = 8.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.gold)
                    .clickable(onClick = onCheer)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(13.dp), tint = Paper.ink)
                Spacer(Modifier.width(4.dp))
                Text("Wolf Cheer", style = type.label, color = Paper.ink)
            }
        }
    }
}

@Composable
private fun CricketCard(match: FestMatch, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    Scoreboard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LivePill("LIVE • ${match.sport.uppercase()} T20")
            Spacer(Modifier.weight(1f))
            Text(match.clockOrDetail.substringBefore(" • "), style = type.monoCode, color = Paper.gold)
        }
        Spacer(Modifier.height(12.dp))
        ScoreRow(match.teamAShort, match.teamA, match.scoreA, leading = true)
        Spacer(Modifier.height(8.dp))
        ScoreRow(match.teamBShort, match.teamB, match.scoreB, leading = false)
        Spacer(Modifier.height(12.dp))
        Hairline(color = Paper.darkRaised)
        Spacer(Modifier.height(9.dp))
        Text(match.clockOrDetail, style = type.monoCode, color = Paper.muted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.darkRaised)
                    .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                    .clickable { },
                contentAlignment = Alignment.Center,
            ) {
                Text("Watch Stream", style = type.label, color = Paper.page)
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(Paper.gold)
                    .clickable { onModal(FestModal.OFFLINE_VERIFICATION) },
                contentAlignment = Alignment.Center,
            ) {
                Text("Check-In (+150 🪙)", style = type.label, color = Paper.ink)
            }
        }
    }
}

@Composable
private fun FootballCard(match: FestMatch, store: UrjaAppStore, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    val prediction = store.predictions[match.id]
    Scoreboard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LivePill("LIVE • ${match.sport.uppercase()} ${match.stage.uppercase()}")
            Spacer(Modifier.weight(1f))
            Text(match.clockOrDetail.substringBefore(" • ").take(6), style = type.monoValue, color = Paper.gold)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(match.teamA, style = type.title, color = Paper.page, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(match.teamAShort, style = type.meta, color = Paper.muted)
            }
            Text(
                "${match.scoreA} - ${match.scoreB}",
                style = type.monoBig.copy(fontSize = 22.sp),
                color = Paper.gold,
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(match.teamB, style = type.title, color = Paper.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(match.teamBShort, style = type.meta, color = Paper.muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Hairline(color = Paper.darkRaised)
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (prediction != null) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Paper.success)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("Prediction Locked 🔒 ${prediction.pickedWinner}", style = type.label, color = Paper.white)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Check-In +150 🪙 →",
                style = type.label,
                color = Paper.gold,
                modifier = Modifier.clickable { onModal(FestModal.OFFLINE_VERIFICATION) },
            )
        }
    }
}

@Composable
private fun ScoreRow(short: String, name: String, score: String, leading: Boolean) {
    val type = LocalPaperType.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (leading) Paper.gold else Paper.darkRaised)
                .then(if (leading) Modifier else Modifier.border(1.dp, Paper.border, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                short.take(2),
                style = type.display.copy(fontSize = 11.sp),
                color = if (leading) Paper.ink else Paper.muted,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(name, style = type.title, color = if (leading) Paper.page else Paper.muted)
        Spacer(Modifier.weight(1f))
        Text(
            score,
            style = if (leading) type.monoBig else type.monoValue,
            color = if (leading) Paper.gold else Paper.muted,
        )
    }
}

@Composable
private fun PredictionStrip(store: UrjaAppStore) {
    val type = LocalPaperType.current
    val entry = store.predictions.entries.firstOrNull()
    val match = entry?.let { store.matches.firstOrNull { m -> m.id == it.key } }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
            .padding(17.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                match?.let { "${it.sport.uppercase()} • ${it.startTimeLabel}" } ?: "PREDICTIONS",
                style = type.label,
                color = Paper.goldInk,
            )
            Spacer(Modifier.weight(1f))
            val points = entry?.value?.pointsAwarded ?: 0
            Box(
                Modifier
                    .clip(RoundedCornerShape(9999.dp))
                    .background(if (points > 0) Paper.success else Paper.darkRaised)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    if (points > 0) "Won +$points 🪙" else "Awaiting result",
                    style = type.monoCode,
                    color = Paper.white,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            match?.let { "${it.teamA} vs ${it.teamB}" } ?: "No predictions yet",
            style = type.title,
            color = Paper.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            entry?.value?.let { "Your pick: ${it.pickedWinner} • ${it.savedAtLabel}" }
                ?: "Predict a winner on Arena Hub to start earning coins.",
            style = type.meta,
            color = Paper.bodyDeep,
        )
    }
}
