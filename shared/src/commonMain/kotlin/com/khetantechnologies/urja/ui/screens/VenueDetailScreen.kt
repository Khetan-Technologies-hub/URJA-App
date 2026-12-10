package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import com.khetantechnologies.urja.data.matchesAtVenueToday
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.VenueInfo
import com.khetantechnologies.urja.util.currentTimeMillis
import kotlinx.coroutines.delay
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.BackButton
import com.khetantechnologies.urja.ui.components.PageMargin
import com.khetantechnologies.urja.ui.components.SectionGap
import com.khetantechnologies.urja.ui.components.SectionTitle
import com.khetantechnologies.urja.ui.theme.LocalPaperType
import com.khetantechnologies.urja.ui.theme.Paper
import com.khetantechnologies.urja.ui.theme.Radius
import com.khetantechnologies.urja.ui.theme.Space

@Composable
fun VenueDetailScreen(
    venueId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val type = LocalPaperType.current
    val venue = store.venues.firstOrNull { it.id == venueId }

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
            Text("VENUE DETAIL", style = type.eyebrow, color = Paper.goldInk)
        }
        Spacer(Modifier.height(Space.lg))

        if (venue == null) {
            Text("Venue not found.", style = type.meta, color = Paper.mutedInk)
            return
        }

        Text(venue.name, style = type.h1, color = Paper.ink)
        Text(venue.campusZone, style = type.h2, color = Paper.goldInk)
        Spacer(Modifier.height(Space.xs))
        Text(venue.coordinatesLabel, style = type.monoCode, color = Paper.mutedInk)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Details", index = "01")
        Spacer(Modifier.height(Space.sm))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("CAPACITY", style = type.eyebrow, color = Paper.mutedInk, modifier = Modifier.width(120.dp))
            Text("${venue.capacity}", style = type.bodyText, color = Paper.ink)
        }
        Spacer(Modifier.height(Space.xs))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("SPORTS HOSTED", style = type.eyebrow, color = Paper.mutedInk, modifier = Modifier.width(120.dp))
            Text(venue.sportsHosted.joinToString(", "), style = type.bodyText, color = Paper.ink)
        }
        Spacer(Modifier.height(Space.sm))
        VenueLocation(venue)

        Spacer(Modifier.height(SectionGap))
        SectionTitle("Today here", index = "02")
        Spacer(Modifier.height(Space.sm))
        val now by produceState(initialValue = currentTimeMillis()) {
            while (true) {
                delay(60_000)
                value = currentTimeMillis()
            }
        }
        VenueToday(matchesAtVenueToday(store.matches, venue.id, now))

        Spacer(Modifier.height(Space.lg))
    }
}
/** The venue's address and, when it has coordinates or a link, "Open in Maps" (#105). */
@Composable
internal fun VenueLocation(venue: VenueInfo) {
    val type = LocalPaperType.current
    if (venue.addressText.isNotBlank()) {
        Text("ADDRESS", style = type.eyebrow, color = Paper.mutedInk)
        Text(venue.addressText, style = type.bodyText, color = Paper.ink)
    }
    val link = venue.mapLink ?: return
    val uriHandler = LocalUriHandler.current
    Spacer(Modifier.height(Space.xs))
    Text(
        "Open in Maps ↗",
        style = type.bodyText,
        color = Paper.goldInk,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = "Open ${venue.name} in Maps") {
                runCatching { uriHandler.openUri(link) }
            }
            .padding(vertical = 12.dp),
    )
}

/** Today's matches at a venue, from the loaded fixtures; LIVE ones are marked. */
@Composable
internal fun VenueToday(matches: List<FestMatch>) {
    val type = LocalPaperType.current
    if (matches.isEmpty()) {
        Text("No matches here today.", style = type.meta, color = Paper.mutedInk)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        matches.forEach { match ->
            val live = if (match.status == MatchStatus.LIVE) " · LIVE" else ""
            Text(
                "${match.startTimeLabel} · ${match.sport}: ${match.teamAShort} vs ${match.teamBShort}$live",
                style = type.bodyText,
                color = Paper.ink,
            )
        }
    }
}
