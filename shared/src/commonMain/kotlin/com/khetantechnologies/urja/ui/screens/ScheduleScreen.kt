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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsSoccer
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.accentFor

/**
 * `2. Schedule & Calendar` (390×884): view toggle, day strip, sport chips and the chronological
 * timeline of event cards.
 */
@Composable
fun ScheduleScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit) {
    val type = LocalPaperType.current
    var day by remember { mutableStateOf(2) }
    var sport by remember { mutableStateOf("All Sports") }
    var view by remember { mutableStateOf(0) }

    val days = store.matches
        .map { it.dayNumber to it.dayLabel.substringAfter("·").trim().uppercase() }
        .distinct()
        .sortedBy { it.first }
    val sportFilters = listOf("All Sports") + store.matches.map { it.sport }.distinct().sorted()

    val visible = store.matches.filter { match ->
        match.dayNumber == day && (sport == "All Sports" || match.sport == sport)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Fest\nTimeline", style = type.h1.copy(lineHeight = 30.sp), color = Paper.ink)
            Spacer(Modifier.weight(1f))
            ViewToggle(view) { view = it }
        }
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            days.forEach { (number, dateLabel) ->
                DayTile(
                    dayLabel = "DAY $number",
                    dateLabel = dateLabel,
                    selected = day == number,
                    modifier = Modifier.weight(1f),
                ) { day = number }
            }
        }
        Spacer(Modifier.height(12.dp))
        FilterChips(options = sportFilters, selected = sport, onSelect = { sport = it })

        Spacer(Modifier.height(SectionGap))
        if (view == 0) {
            if (visible.isEmpty()) {
                Text(
                    "No matches on this day for $sport.",
                    style = type.meta,
                    color = Paper.muted,
                    modifier = Modifier.padding(vertical = 32.dp),
                )
            }
            visible.forEachIndexed { index, match ->
                TimelineRow(
                    match = match,
                    showDivider = index != visible.lastIndex,
                    onGetTicket = { onModal(FestModal.TICKET_STUB) },
                )
                Spacer(Modifier.height(12.dp))
            }
        } else {
            store.venues.forEach { venue ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Paper.card)
                        .border(1.dp, Paper.gold, RoundedCornerShape(12.dp))
                        .padding(13.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = Paper.goldInk)
                        Spacer(Modifier.width(6.dp))
                        Text(venue.name, style = type.title, color = Paper.ink)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${venue.campusZone} • ${venue.capacity} capacity • ${venue.demoDistanceMeters} m away",
                        style = type.meta,
                        color = Paper.body,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ViewToggle(selected: Int, onSelect: (Int) -> Unit) {
    val type = LocalPaperType.current
    Row(
        Modifier
            .height(46.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(Paper.card)
            .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
            .padding(5.dp),
    ) {
        listOf("Timeline\nList", "Live Arena\nMap").forEachIndexed { index, label ->
            Box(
                Modifier
                    .height(36.dp)
                    .width(if (index == 0) 85.dp else 99.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(if (selected == index) Paper.gold else Paper.card)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = type.label.copy(lineHeight = 14.sp),
                    color = if (selected == index) Paper.ink else Paper.bodyDeep,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun DayTile(dayLabel: String, dateLabel: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val type = LocalPaperType.current
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Paper.gold else Paper.card)
            .border(1.dp, if (selected) Paper.gold else Paper.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(dayLabel, style = type.label, color = if (selected) Paper.ink else Paper.body)
        Spacer(Modifier.height(2.dp))
        Text(dateLabel, style = type.monoCode, color = Paper.ink)
    }
}

@Composable
private fun TimelineRow(match: FestMatch, showDivider: Boolean, onGetTicket: () -> Unit) {
    val type = LocalPaperType.current
    val availed = FestShowcase.ticketStubs.any { it.matchId == match.id }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(4.dp))
            Text(match.startTimeLabel.substringBefore(" IST"), style = type.monoCode, color = Paper.goldInk)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .width(1.dp)
                    .height(120.dp)
                    .background(if (showDivider) Paper.gold else Paper.border),
            )
        }
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Paper.card)
                .border(1.dp, Paper.gold, RoundedCornerShape(16.dp))
                .padding(13.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SportsSoccer, contentDescription = null, modifier = Modifier.size(13.dp), tint = Paper.goldInk)
                Spacer(Modifier.width(4.dp))
                Text(match.sport.uppercase(), style = type.label, color = Paper.goldInk)
                Spacer(Modifier.weight(1f))
                EraBadge(FestShowcase.eraForDay(match.dayNumber))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${match.teamA} vs\n${match.teamB}",
                style = type.h2,
                color = Paper.ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${match.venueName} • ${match.stage}",
                style = type.meta,
                color = Paper.bodyDeep,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (availed) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Paper.success)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text("Ticket Availed ✓", style = type.label, color = Paper.white)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Paper.page)
                            .border(1.dp, Paper.gold, RoundedCornerShape(9999.dp))
                            .clickable(onClick = onGetTicket)
                            .padding(horizontal = 13.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Get Free Ticket", style = type.label, color = Paper.goldInk)
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (availed) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(12.dp), tint = Paper.goldInk)
                        Spacer(Modifier.width(4.dp))
                        Text("15m Alert", style = type.label, color = Paper.ink)
                    } else {
                        Text("+150 🪙", style = type.monoCode, color = Paper.body)
                    }
                }
            }
        }
    }
}
