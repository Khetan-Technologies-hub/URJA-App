package com.khetantechnologies.urja.ui.screens

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import com.khetantechnologies.urja.ui.theme.isLargeText

import com.khetantechnologies.urja.ui.components.SpreadRow
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.ui.components.MatchesLoadState
import com.khetantechnologies.urja.ui.components.LiveFeedEffect
import com.khetantechnologies.urja.ui.components.LiveFeedOfflineNote
import com.khetantechnologies.urja.ui.components.MatchesPullToRefresh
import com.khetantechnologies.urja.ui.components.rememberNowMillis
import com.khetantechnologies.urja.util.MatchTiming
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FestModal
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.CenteredEmpty
import com.khetantechnologies.urja.ui.components.EraBadge
import com.khetantechnologies.urja.ui.components.FilterChips
import com.khetantechnologies.urja.ui.components.Hairline
import com.khetantechnologies.urja.ui.components.LabelValue
import com.khetantechnologies.urja.ui.components.MetaRow
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.PaperCard
import com.khetantechnologies.urja.ui.components.Pill
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.LocalEraForDay
import com.khetantechnologies.urja.ui.content.ticketStubs
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space
import com.khetantechnologies.urja.ui.theme.accentFor

/**
 * `2. Schedule & Calendar`: a two-state view switch, the day rail, sport chips with counts and the
 * chronological timeline.
 */
@Composable
fun ScheduleScreen(store: UrjaAppStore, onModal: (FestModal) -> Unit, onMatchOpen: (String) -> Unit = {}, onVenueOpen: (String) -> Unit = {}) {
    val type = LocalPaperType.current
    var savedDay by rememberSaveable { mutableStateOf(2) }
    var sport by rememberSaveable { mutableStateOf("All Sports") }
    var view by rememberSaveable { mutableStateOf(0) }

    val days = store.matches
        .map { it.dayNumber to it.dayLabel.substringAfter("·").trim().uppercase() }
        .distinct()
        .sortedBy { it.first }
    // Day 2 opens by default (the demo's headline day). Server fixtures may not have a day 2,
    // so fall back to the first day that has matches (#93).
    val day = savedDay.takeIf { d -> days.any { it.first == d } } ?: days.firstOrNull()?.first ?: savedDay
    val dayMatches = store.matches.filter { it.dayNumber == day }
    val sportFilters = listOf("All Sports") + store.matches.map { it.sport }.distinct().sorted()
    val counts = buildMap {
        put("All Sports", dayMatches.size)
        sportFilters.drop(1).forEach { key -> put(key, dayMatches.count { it.sport == key }) }
    }
    val visible = dayMatches.filter { sport == "All Sports" || it.sport == sport }

    LiveFeedEffect(store)
    MatchesPullToRefresh(store) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin),
    ) {
        Spacer(Modifier.height(Space.sm))
        // The toggle sits beside the eyebrow, not the headline: at 360dp the two together ran
        // out of room and the title bled under the control.
        // At large text the toggle drops under the eyebrow rather than squeezing "MAP".
        SpreadRow {
            Text("PROGRAMME", style = type.eyebrow, color = Paper.goldInk)
            ViewToggle(view) { view = it }
        }
        Spacer(Modifier.height(6.dp))
        Text("Fest Timeline", style = type.h1, color = Paper.ink)

        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), modifier = Modifier.fillMaxWidth().selectableGroup()) {
            days.forEach { (number, dateLabel) ->
                DayTile(
                    dayLabel = number.toString().padStart(2, '0'),
                    dateLabel = dateLabel,
                    selected = day == number,
                    modifier = Modifier.weight(1f),
                ) { savedDay = number }
            }
        }

        Spacer(Modifier.height(Space.sm))
        FilterChips(options = sportFilters, selected = sport, onSelect = { sport = it }, counts = counts)

        Spacer(Modifier.height(SectionGap))
        if (view == 0) {
            LiveFeedOfflineNote(store, besideSavedFixturesNote = true)
            // Loading, error with Retry, or "no fixtures yet" for the session's matches (#93).
            if (MatchesLoadState(store)) {
                // Drawn by MatchesLoadState.
            } else if (visible.isEmpty()) {
                CenteredEmpty("No $sport on day $day. Try another day or sport.")
            }
            visible.forEachIndexed { index, match ->
                TimelineRow(
                    match = match,
                    last = index == visible.lastIndex,
                    onGetTicket = { onModal(FestModal.TICKET_STUB) },
                    onMatchOpen = { onMatchOpen(match.id) },
                    tickets = store.ticketStubs(),
                )
                Spacer(Modifier.height(Space.sm))
            }
        } else {
            store.venues.forEach { venue ->
                PaperCard(onClick = { onVenueOpen(venue.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = Paper.goldInk,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(venue.name, style = type.h2, color = Paper.ink)
                    }
                    Spacer(Modifier.height(6.dp))
                    MetaRow(
                        Icons.Outlined.LocationOn,
                        // The address often starts with the zone; don't print the zone twice (phone test).
                        if (venue.campusZone.isNotBlank() && venue.addressText.contains(venue.campusZone, ignoreCase = true)) {
                            venue.addressText
                        } else {
                            listOf(venue.campusZone, venue.addressText).filter { it.isNotBlank() }.joinToString(" • ")
                        },
                        color = Paper.mutedInk,
                    )
                    Spacer(Modifier.height(Space.sm))
                    Hairline()
                    Spacer(Modifier.height(Space.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                        LabelValue("Capacity", venue.capacity.toString())
                        LabelValue("Zone", venue.campusZone)
                    }
                }
                Spacer(Modifier.height(Space.sm))
            }
        }
        Spacer(Modifier.height(Space.xl))
    }
    }
}

/** Two fixed-width segments, ink on the active one — no width jump when switching. */
@Composable
private fun ViewToggle(selected: Int, onSelect: (Int) -> Unit) {
    val type = LocalPaperType.current
    Row(
        Modifier
            .clip(RoundedCornerShape(Radius.control))
            .background(Paper.card)
            .border(1.dp, Paper.ruleStrong, RoundedCornerShape(Radius.control))
            .padding(3.dp)
            .selectableGroup(),
    ) {
        listOf("Timeline", "Map").forEachIndexed { index, label ->
            Box(
                Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 32.dp)
                    .widthIn(min = 74.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected == index) Paper.ink else Paper.card)
                    .selectable(selected = selected == index, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.uppercase(),
                    modifier = Modifier.padding(horizontal = Space.xs, vertical = 4.dp),
                    style = type.eyebrow,
                    color = if (selected == index) Paper.page else Paper.ink,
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
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(Radius.plate))
            .background(if (selected) Paper.ink else Paper.card)
            .border(
                1.dp,
                if (selected) Paper.ink else Paper.goldInk,
                RoundedCornerShape(Radius.plate),
            )
            // Days are tabs over one timeline: "Day 2, 14 Feb, tab, selected".
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "DAY $dayLabel",
            style = type.eyebrow,
            color = if (selected) Paper.page else Paper.ink,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            dateLabel,
            style = type.monoCode,
            color = if (selected) Paper.page else Paper.ink,
            // Wraps to "14 / Feb" at large text rather than losing the month.
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TimelineRow(match: FestMatch, last: Boolean, onGetTicket: () -> Unit, onMatchOpen: () -> Unit = {}, tickets: List<FestShowcase.TicketStub> = emptyList()) {
    val type = LocalPaperType.current
    val availed = tickets.any { it.matchId == match.id }
    val accent = accentFor(LocalEraForDay.current(match.dayNumber))
    if (LocalDensity.current.isLargeText) {
        // At large text the time sits above the card, so the card gets the full width.
        Column(Modifier.fillMaxWidth()) {
            Text(match.startTimeLabel, style = type.monoCode, color = Paper.ink)
            Spacer(Modifier.height(4.dp))
            TimelineCard(match, availed, accent, onGetTicket, onMatchOpen, Modifier.fillMaxWidth())
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        // Time column: the only place a time is set in the app, so it stays tabular.
        // At least 64dp, wider when the time needs it at large text. One reader item ("06:30 PM IST"),
        // not a lone "IST" repeated on every slot (Accessibility Scanner, audit #66).
        Column(Modifier.widthIn(min = 64.dp).semantics(mergeDescendants = true) {}) {
            Spacer(Modifier.height(4.dp))
            Text(
                match.startTimeLabel.substringBefore(" IST").trim(),
                style = type.monoCode,
                color = Paper.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
            Spacer(Modifier.height(3.dp))
            Text("IST", style = type.eyebrow, color = Paper.ink)
            Spacer(Modifier.height(Space.sm))
            Box(
                Modifier
                    .width(2.dp)
                    .height(if (last) 24.dp else 120.dp)
                    .background(if (last) Paper.border else Paper.ruleStrong),
            )
        }

        TimelineCard(match, availed, accent, onGetTicket, onMatchOpen, Modifier.weight(1f))
    }
}

@Composable
private fun TimelineCard(
    match: FestMatch,
    availed: Boolean,
    accent: com.khetantechnologies.urja.ui.theme.EraAccent,
    onGetTicket: () -> Unit,
    onMatchOpen: () -> Unit,
    modifier: Modifier,
) {
    val type = LocalPaperType.current
        PaperCard(modifier, padding = Space.sm, onClick = onMatchOpen) {
            SpreadRow {
                Pill(match.sport.uppercase(), accent.fill, accent.onFill)
                EraBadge(LocalEraForDay.current(match.dayNumber))
            }
            Spacer(Modifier.height(8.dp))
            Text("${match.teamA} vs\n${match.teamB}", style = type.h2, color = Paper.ink)
            Spacer(Modifier.height(6.dp))
            Text("${match.venueName} • ${match.stage}", style = type.meta, color = Paper.mutedInk)
            // Server fixtures carry kickoffAt, so upcoming cards count down to it (#93).
            if (match.kickoffAtMillis != null && match.status == MatchStatus.UPCOMING) {
                Spacer(Modifier.height(4.dp))
                Text(MatchTiming.countdownText(match, rememberNowMillis()), style = type.monoCode, color = Paper.goldInk)
            }
            Spacer(Modifier.height(Space.sm))
            SpreadRow {
                if (availed) {
                    Pill("TICKET AVAILED", Paper.success, Paper.white)
                } else {
                    Pill(
                        "GET FREE TICKET",
                        Paper.ink,
                        Paper.page,
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button, onClick = onGetTicket)
                            // Every card has this button, so readers also hear which match (Scanner, audit #66).
                            .semantics { contentDescription = "Get free ticket, ${match.teamA} vs ${match.teamB}" },
                    )
                }
                if (availed) {
                    Text("15M ALERT ON", style = type.eyebrow, color = Paper.successInk)
                } else {
                    Text("+150 🪙", style = type.monoCode, color = Paper.goldInk)
                }
            }
        }
}
