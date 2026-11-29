package com.khetantechnologies.urja.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.VenueInfo
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.EmptyStateCard
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.components.EraHeroBanner
import com.khetantechnologies.urja.ui.components.EraJourneyRail
import com.khetantechnologies.urja.ui.components.FestQuickJumpBar
import com.khetantechnologies.urja.ui.components.FilterChipsBar
import com.khetantechnologies.urja.ui.components.KineticEraMarquee
import com.khetantechnologies.urja.ui.components.MatchStatusBadge
import com.khetantechnologies.urja.ui.components.NextEraJourneyCard
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.ScoreBugCard
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UdaanCrowdBattleWidget
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.components.VestaboardLiveTicker
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.adaptiveGridItems

private enum class UdaanSubTab(val label: String) {
    HUB("Live & Schedule"),
    RESULTS("Results"),
    VENUES("Venues"),
}

/**
 * Chapter III: UDAAN — The Transformation (E3.1 – E3.7)
 * Stadium & broadcast hub featuring Live Now strip, Day Tabs, Sport Filters, Team Search,
 * Results archive, Venues directory, and Live Stream entry points.
 */
@Composable
fun UdaanTabScreen(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    val milestones = remember { store.catalogRepo.getUdaanMilestones() }
    val venues = remember { store.catalogRepo.getVenues() }

    val activeSubTab = UdaanSubTab.entries.getOrElse(store.udaanSubTabIndex) { UdaanSubTab.HUB }
    var selectedDay by remember { mutableIntStateOf(0) } // 0 = All Days, 1..3 = Day 1..3
    var selectedSport by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val availableSports = remember(store.matches) {
        listOf("All") + store.matches.map { it.sport }.distinct()
    }
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val filteredSchedule = store.matches.filter { m ->
        val dayOk = selectedDay == 0 || m.dayNumber == selectedDay
        val sportOk = selectedSport == "All" || m.sport == selectedSport
        val q = searchQuery.trim().lowercase()
        val searchOk = q.isEmpty() ||
            m.teamA.lowercase().contains(q) ||
            m.teamB.lowercase().contains(q) ||
            m.sport.lowercase().contains(q) ||
            m.venueName.lowercase().contains(q)
        dayOk && sportOk && searchOk
    }
    val completedMatches = store.matches.filter { m ->
        m.status == MatchStatus.COMPLETED && (selectedSport == "All" || m.sport == selectedSport)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            FestQuickJumpBar(store = store)
        }

        item {
            EraJourneyRail(activeEra = store.activeEra, onSelectEra = store::selectEra)
        }

        item {
            EraHeroBanner(
                era = UrjaEra.UDAAN,
                pointsBalance = store.pointsBalance,
                isGuest = !store.isSignedIn,
                onPointsClick = { store.jumpToPoints() },
                onProfileClick = { store.navigate(UrjaRoute.Profile) },
            )
        }

        item {
            KineticEraMarquee(era = UrjaEra.UDAAN)
        }

        // Split-flap Vestaboard Arena Telemetry Strip across all campus venues
        item {
            VestaboardLiveTicker(
                matches = store.matches,
                onMatchClick = { match -> store.navigate(UrjaRoute.MatchDetail(match.id)) },
            )
        }

        // Turning points in Indian sports (1983, Bindra, IPL, Pro Kabaddi)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(milestones, key = { it.id }) { milestone ->
                    MilestoneChipCard(milestone)
                }
            }
        }

        // Live Now Strip (E3.1)
        if (liveMatches.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Live Now (${liveMatches.size})",
                    subtitle = store.lastLiveSyncLabel,
                    actionText = "Refresh Score ↻",
                    onActionClick = { store.tickLiveMatches() },
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(liveMatches, key = { it.id }) { match ->
                        LiveBroadcastStripCard(
                            match = match,
                            onWatchStream = { store.navigate(UrjaRoute.LiveStream(match.id)) },
                            onOpenDetail = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                            onCheckIn = {
                                if (store.requireSignedInOrPrompt(UrjaRoute.VenueCheckIn(match.id))) {
                                    store.navigate(UrjaRoute.VenueCheckIn(match.id))
                                }
                            },
                        )
                    }
                }
            }

            // Live Interactive Stadium Crowd Tug-of-War Battle!
            val featuredLive = liveMatches.first()
            item {
                UdaanCrowdBattleWidget(
                    teamA = featuredLive.teamA,
                    teamAShort = featuredLive.teamAShort,
                    teamB = featuredLive.teamB,
                    teamBShort = featuredLive.teamBShort,
                    votesA = store.crowdCheerTeamA,
                    votesB = store.crowdCheerTeamB,
                    onCheerA = { store.cheerLiveTeamA() },
                    onCheerB = { store.cheerLiveTeamB() },
                )
            }
        }

        // Hub Shortcuts: Live & Schedule | Results | Venues
        item {
            FilterChipsBar(
                options = UdaanSubTab.entries.map { it.label },
                selected = activeSubTab.label,
                onSelect = { label ->
                    val idx = UdaanSubTab.entries.indexOfFirst { it.label == label }
                    if (idx >= 0) store.setUdaanSubTab(idx)
                },
            )
        }

        when (activeSubTab) {
            UdaanSubTab.HUB -> {
                // Day Tabs + Sport Filters + Search Bar (E3.2)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChipsBar(
                            options = listOf("All Days", "Day 1", "Day 2", "Day 3"),
                            selected = when (selectedDay) {
                                1 -> "Day 1"
                                2 -> "Day 2"
                                3 -> "Day 3"
                                else -> "All Days"
                            },
                            onSelect = { day ->
                                selectedDay = when (day) {
                                    "Day 1" -> 1
                                    "Day 2" -> 2
                                    "Day 3" -> 3
                                    else -> 0
                                }
                            },
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableSports.forEach { sport ->
                                val active = sport == selectedSport
                                Surface(
                                    color = if (active) tokens.secondary else tokens.surfaceElevated,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (active) tokens.secondary else tokens.border),
                                    modifier = Modifier.clickable { selectedSport = sport },
                                ) {
                                    Text(
                                        text = sport,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = if (active) tokens.onPrimary else tokens.onBackground,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search college, team or sport (e.g. TIET, Kabaddi)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.primary,
                                unfocusedBorderColor = tokens.border,
                                focusedTextColor = tokens.onBackground,
                                unfocusedTextColor = tokens.onBackground,
                                unfocusedPlaceholderColor = tokens.onSurfaceMuted,
                                focusedPlaceholderColor = tokens.onSurfaceMuted,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (filteredSchedule.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No matching fixtures",
                            message = "Try switching the day tab, selecting All sports, or clearing your search.",
                        )
                    }
                } else {
                    adaptiveGridItems(
                        items = filteredSchedule,
                        columns = layout.twoColOnTablet,
                        keyPrefix = "udaan_sched_${selectedDay}_${selectedSport}",
                    ) { match ->
                        val starred = match.id in store.starredMatchIds
                        ScoreBugCard(
                            match = match,
                            onClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                            trailingAction = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // 1-Tap Match Alert Star
                                    Surface(
                                        color = if (starred) tokens.secondary.copy(alpha = 0.22f) else tokens.surfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (starred) tokens.secondary else tokens.border),
                                        modifier = Modifier.clickable { store.toggleStarMatch(match.id) },
                                    ) {
                                        Text(
                                            text = if (starred) "★" else "☆",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                            color = if (starred) tokens.secondary else tokens.onSurfaceMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }

                                    when (match.status) {
                                        MatchStatus.UPCOMING -> {
                                            val predicted = match.id in store.predictions
                                            Surface(
                                                color = if (predicted) tokens.success.copy(alpha = 0.2f) else tokens.primary,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.clickable {
                                                    if (store.requireSignedInOrPrompt(UrjaRoute.PredictMatch(match.id))) {
                                                        store.navigate(UrjaRoute.PredictMatch(match.id))
                                                    }
                                                },
                                            ) {
                                                Text(
                                                    text = if (predicted) "Picked ✓" else "Predict",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                                    color = if (predicted) tokens.success else tokens.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                        MatchStatus.LIVE -> {
                                            Surface(
                                                color = tokens.liveRed,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.clickable {
                                                    store.navigate(UrjaRoute.LiveStream(match.id))
                                                },
                                            ) {
                                                Text(
                                                    text = "Watch",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                                    color = tokens.onBackground,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                        MatchStatus.COMPLETED -> {
                                            PillTag(text = "Result →", color = tokens.success)
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }

            UdaanSubTab.RESULTS -> {
                item {
                    SectionHeader(
                        title = "Official Results",
                        subtitle = "Winners highlighted • Tap any completed match for full grading & recap",
                    )
                }

                if (completedMatches.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No completed matches yet for $selectedSport",
                            message = "Switch to All sports or open a LIVE match to simulate final whistle.",
                        )
                    }
                } else {
                    adaptiveGridItems(
                        items = completedMatches,
                        columns = layout.twoColOnTablet,
                        keyPrefix = "udaan_results",
                    ) { match ->
                        ScoreBugCard(
                            match = match,
                            onClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                        )
                    }
                }
            }

            UdaanSubTab.VENUES -> {
                item {
                    SectionHeader(
                        title = "Campus Venues (${venues.size})",
                        subtitle = "Tap a venue for location coordinates, sports hosted & today's matches",
                    )
                }

                adaptiveGridItems(
                    items = venues,
                    columns = layout.twoColOnTablet,
                    keyPrefix = "udaan_venues",
                ) { venue ->
                    val venueMatchesCount = store.matches.count { it.venueId == venue.id }
                    VenueListCard(
                        venue = venue,
                        fixturesCount = venueMatchesCount,
                        onClick = { store.navigate(UrjaRoute.VenueDetail(venue.id)) },
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            NextEraJourneyCard(
                nextEra = UrjaEra.VIJAY,
                description = "Enter Futuristic VIJAY — Predict Matches, Check In, Climb Leaderboards & Redeem Goodies",
                onClick = { store.selectEra(UrjaEra.VIJAY) },
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MilestoneChipCard(milestone: TransformationMilestone) {
    val tokens = LocalEraTokens.current
    Surface(
        modifier = Modifier.width(236.dp),
        color = tokens.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, tokens.border),
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            PillTag(text = milestone.year, color = tokens.secondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = milestone.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.onBackground,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = milestone.detail,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = tokens.onSurfaceMuted,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun LiveBroadcastStripCard(
    match: FestMatch,
    onWatchStream: () -> Unit,
    onOpenDetail: () -> Unit,
    onCheckIn: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    Surface(
        modifier = Modifier
            .width(layout.carouselCardWidth)
            .clickable { onOpenDetail() },
        color = tokens.surface,
        shape = RoundedCornerShape(tokens.cardRadius),
        border = BorderStroke(1.4.dp, tokens.primary.copy(alpha = 0.78f)),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MatchStatusBadge(status = MatchStatus.LIVE)
                Text(
                    text = "${formatPoints(match.streamViewers)} watching",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "${match.sport.uppercase()}  •  ${match.stage}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.onSurfaceMuted,
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                    Text(match.teamAShort, style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                    Text(match.scoreA, style = MaterialTheme.typography.headlineMedium, color = tokens.primary)
                }
                Text("VS", style = MaterialTheme.typography.labelSmall, color = tokens.onSurfaceMuted)
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(match.teamBShort, style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                    Text(match.scoreB, style = MaterialTheme.typography.headlineMedium, color = tokens.secondary)
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = match.clockOrDetail,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = tokens.onBackground.copy(alpha = 0.9f),
                maxLines = 1,
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onWatchStream,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.liveRed,
                        contentColor = tokens.onBackground,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(UrjaIcons.Play, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Live Stream", style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp))
                }
                Button(
                    onClick = onCheckIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.primary,
                        contentColor = tokens.onPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(UrjaIcons.Camera, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check In", style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp))
                }
            }
        }
    }
}

@Composable
private fun VenueListCard(
    venue: VenueInfo,
    fixturesCount: Int,
    onClick: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    EraCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = tokens.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.5f)),
                modifier = Modifier.size(46.dp),
            ) {
                Icon(
                    imageVector = UrjaIcons.LocationPin,
                    contentDescription = venue.name,
                    tint = tokens.primary,
                    modifier = Modifier.padding(11.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = venue.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onBackground,
                )
                Text(
                    text = "${venue.campusZone}  •  ~${venue.demoDistanceMeters}m away",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = tokens.primary,
                )
                Text(
                    text = "${venue.sportsHosted.joinToString(" • ")}  •  $fixturesCount fixtures",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tokens.onSurfaceMuted,
                )
            }
            Text("→", color = tokens.primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}
