package com.khetantechnologies.urja.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.DetailTopBar
import com.khetantechnologies.urja.ui.components.EmptyStateCard
import com.khetantechnologies.urja.ui.components.EraCard
import com.khetantechnologies.urja.ui.components.FilterChipsBar
import com.khetantechnologies.urja.ui.components.MatchStatusBadge
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.ScoreBugCard
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// 1. E2.1 — Sport Detail Screen
@Composable
fun SportDetailScreen(
    sportId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val sport = remember(sportId) { store.catalogRepo.getSportById(sportId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = sport?.name ?: "Sport Details",
            subtitle = sport?.let { "${it.era.chapterLabel}  •  ${it.traditionalTitle}" },
            onBack = onBack,
        )

        if (sport == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Sport not found", "This sport entry could not be located.")
            }
            return
        }

        val relatedFixtures = store.matches.filter {
            it.sport.equals(sport.linkedSportName, ignoreCase = true)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = tokens.primary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(52.dp),
                            ) {
                                Icon(
                                    imageVector = UrjaIcons.sportPictogram(sport.name),
                                    contentDescription = sport.name,
                                    tint = tokens.primary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            Column {
                                Text(sport.period.uppercase(), style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                                Text(sport.name, style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
                                Text(sport.originRegion, style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("History & Heritage", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(sport.historyStory, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground)
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("How It Is Played", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(sport.howItIsPlayed, style = MaterialTheme.typography.bodyLarge, color = tokens.onSurfaceMuted)
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("URJA 2027 Format & Rules", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        sport.urjaFormatAndRules.forEach { rule ->
                            Text("•  $rule", style = MaterialTheme.typography.bodyMedium, color = tokens.onBackground)
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "URJA 2027 Fixtures (${relatedFixtures.size})",
                    subtitle = "Tap any fixture to view scores, live stream or predict",
                )
            }

            if (relatedFixtures.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Exhibition & Showcase Slot",
                        message = "${sport.name} is featured as a live heritage showcase during URJA 2027 Day 1 & Day 2.",
                    )
                }
            } else {
                items(relatedFixtures, key = { it.id }) { match ->
                    ScoreBugCard(
                        match = match,
                        onClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                    )
                }
            }
        }
    }
}

// 2. E2.2 — Legend Profile Screen
@Composable
fun LegendDetailScreen(
    legendId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val legend = remember(legendId) { store.catalogRepo.getLegendById(legendId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = legend?.name ?: "Legend Profile",
            subtitle = legend?.let { "${it.sport.uppercase()}  •  ${it.eraYears}" },
            onBack = onBack,
        )

        if (legend == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Legend not found", "Could not find this legend profile.")
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(tokens.primary, tokens.secondary))),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initials = legend.name.split(" ").filter { it.isNotBlank() }.take(2)
                                .map { it.first().uppercaseChar() }.joinToString("")
                            Text(initials, style = MaterialTheme.typography.headlineMedium, color = tokens.onPrimary)
                        }
                        Spacer(Modifier.height(12.dp))
                        PillTag(text = legend.headline.uppercase(), color = tokens.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(legend.name, style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
                        Text("${legend.sport}  •  ${legend.eraYears}", style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "\"${legend.quote}\"",
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = tokens.primary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Story", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(legend.story, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground)
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Career Milestones & Key Stats", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        legend.keyStats.forEach { stat ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(UrjaIcons.Check, contentDescription = null, tint = tokens.success, modifier = Modifier.size(16.dp))
                                Text(stat, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground)
                            }
                        }
                    }
                }
            }
        }
    }
}

// 3. E3.3 & E3.4 — Match Detail Screen
@Composable
fun MatchDetailScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val match = store.getMatchById(matchId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = match?.let { "${it.teamAShort} vs ${it.teamBShort}" } ?: "Match Detail",
            subtitle = match?.let { "${it.sport.uppercase()}  •  ${it.stage}" },
            onBack = onBack,
        )

        if (match == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Match not found", "This match ID does not exist in the schedule.")
            }
            return
        }

        val prediction = store.predictions[match.id]
        val checkIn = store.checkIns[match.id]

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ScoreBugCard(match = match, onClick = {})
            }

            // State-aware primary actions (E3.3)
            item {
                EraCard(highlightBorder = true) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (match.status) {
                            MatchStatus.UPCOMING -> {
                                Text("Predictions Open", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                                Text(
                                    text = "Pick the winner (+${PointsConfig.WINNER_POINTS} pts) and optional bonus questions before ${match.startTimeLabel}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.onSurfaceMuted,
                                )
                                Button(
                                    onClick = {
                                        if (store.requireSignedInOrPrompt(UrjaRoute.PredictMatch(match.id))) {
                                            store.navigate(UrjaRoute.PredictMatch(match.id))
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text(if (prediction != null) "Edit Your Prediction" else "Predict This Match", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = { store.startUpcomingMatchForDemo(match.id) },
                                    border = BorderStroke(1.dp, tokens.border),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Demo: Kick Off Match (Locks Predictions)", color = tokens.warning)
                                }
                            }
                            MatchStatus.LIVE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Match In Progress", style = MaterialTheme.typography.titleMedium, color = tokens.liveRed)
                                    Text(store.lastLiveSyncLabel, style = MaterialTheme.typography.labelSmall, color = tokens.onSurfaceMuted)
                                }
                                Button(
                                    onClick = { store.navigate(UrjaRoute.LiveStream(match.id)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.liveRed, contentColor = tokens.onBackground),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Icon(UrjaIcons.Play, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Watch Live Stream (${match.streamChannel})", style = MaterialTheme.typography.labelLarge)
                                }
                                Button(
                                    onClick = {
                                        if (store.requireSignedInOrPrompt(UrjaRoute.VenueCheckIn(match.id))) {
                                            store.navigate(UrjaRoute.VenueCheckIn(match.id))
                                        }
                                    },
                                    enabled = checkIn?.status != CheckInStatus.VERIFIED,
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.secondary, contentColor = tokens.onPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Icon(UrjaIcons.Camera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (checkIn?.status == CheckInStatus.VERIFIED) "Venue Attendance Verified ✓" else "I'm at ${match.venueName} (+${PointsConfig.VENUE_CHECKIN_POINTS} pts)",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { store.tickLiveMatches() },
                                        border = BorderStroke(1.dp, tokens.border),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Live Tick ↻", color = tokens.primary)
                                    }
                                    OutlinedButton(
                                        onClick = { store.finalizeMatchAndAutoGrade(match.id) },
                                        border = BorderStroke(1.dp, tokens.success),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Finish & Grade", color = tokens.success)
                                    }
                                }
                            }
                            MatchStatus.COMPLETED -> {
                                Text("Official Final Result", style = MaterialTheme.typography.titleMedium, color = tokens.success)
                                Text(
                                    text = "Winner: ${match.officialWinner ?: match.teamA}  •  ${match.clockOrDetail}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = tokens.onBackground,
                                )
                                if (prediction != null) {
                                    HorizontalDivider(color = tokens.border.copy(alpha = 0.5f))
                                    Text(
                                        text = "Your Prediction Reward: +${prediction.pointsAwarded} pts",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.primary,
                                    )
                                    prediction.gradingBreakdown.forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                EraCard(onClick = { store.navigate(UrjaRoute.VenueDetail(match.venueId)) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("MATCH VENUE", style = MaterialTheme.typography.labelSmall, color = tokens.primary)
                            Text(match.venueName, style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                            Text("${match.dayLabel}  •  ${match.startTimeLabel}", style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                        }
                        Text("Venue Info →", style = MaterialTheme.typography.labelLarge, color = tokens.primary)
                    }
                }
            }
        }
    }
}

// 4. E3.6 — Venue Detail Screen
@Composable
fun VenueDetailScreen(
    venueId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val venue = remember(venueId) { store.catalogRepo.getVenueById(venueId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = venue?.name ?: "Venue",
            subtitle = venue?.campusZone,
            onBack = onBack,
        )

        if (venue == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Venue not found", "Could not locate venue details.")
            }
            return
        }

        val venueMatches = store.matches.filter { it.venueId == venue.id }
        var mapHintVisible by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(venue.name, style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
                        Text("${venue.campusZone}  •  GPS ${venue.coordinatesLabel}", style = MaterialTheme.typography.bodyMedium, color = tokens.primary)
                        Text("Seating Capacity: ${formatPoints(venue.capacity)} spectators  •  ~${venue.demoDistanceMeters}m away", style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                        Text("Sports Hosted: ${venue.sportsHosted.joinToString(" • ")}", style = MaterialTheme.typography.bodyMedium, color = tokens.onBackground)
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { mapHintVisible = !mapHintVisible },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(UrjaIcons.LocationPin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Campus Map Pin", style = MaterialTheme.typography.labelLarge)
                        }
                        if (mapHintVisible) {
                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Directions Ready: Head toward ${venue.campusZone} (${venue.coordinatesLabel}). Geofence check-in radius is ${PointsConfig.VENUE_GEOFENCE_METERS}m.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.success,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("Matches at ${venue.name} (${venueMatches.size})")
            }

            items(venueMatches, key = { it.id }) { match ->
                ScoreBugCard(match = match, onClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) })
            }
        }
    }
}

// 5. E3.7 — Live Stream Player Screen
@Composable
fun LiveStreamScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val match = store.getMatchById(matchId)
    var quality by remember { mutableStateOf("1080p HD") }
    var cheers by remember { mutableIntStateOf(418) }
    var externalNotice by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "stream_radar")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050A14))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = match?.streamChannel ?: "URJA Live Stream",
            subtitle = match?.let { "${it.teamAShort} vs ${it.teamBShort}  •  $quality" },
            onBack = onBack,
        )

        if (match == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Stream unavailable", "Match stream could not be found.")
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Simulated 16:9 Live Broadcast Arena Canvas (capped cleanly for tablets & landscape)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.radialGradient(listOf(Color(0xFF153462), Color(0xFF071122)))),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Pitch / court outline
                    drawRect(
                        color = Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(w * 0.1f, h * 0.16f),
                        size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.68f),
                        style = Stroke(width = 2.5f),
                    )
                    drawLine(Color.White.copy(alpha = 0.16f), Offset(w * 0.5f, h * 0.16f), Offset(w * 0.5f, h * 0.84f), strokeWidth = 2f)
                    drawCircle(Color.White.copy(alpha = 0.18f), radius = h * 0.18f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 2f))

                    // Animated live ball/player movement
                    val angle = animPhase * 2f * PI.toFloat()
                    val bx = w * 0.5f + cos(angle) * w * 0.24f
                    val by = h * 0.5f + sin(angle * 1.5f) * h * 0.22f
                    drawCircle(tokens.primary.copy(alpha = 0.35f), radius = 22f, center = Offset(bx, by))
                    drawCircle(Color.White, radius = 7f, center = Offset(bx, by))
                }

                // Top broadcast overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MatchStatusBadge(status = match.status)
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "${formatPoints(match.streamViewers)} LIVE  •  $quality",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Bottom broadcast score bug bar
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${match.teamAShort} ${match.scoreA}", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        Text(match.clockOrDetail, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                        Text("${match.teamBShort} ${match.scoreB}", style = MaterialTheme.typography.titleMedium, color = tokens.secondary)
                    }
                }
            }

            FilterChipsBar(
                options = listOf("1080p HD", "720p", "Auto"),
                selected = quality,
                onSelect = { quality = it },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { cheers += 1 },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.secondary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cheer Crowd ($cheers)", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { store.tickLiveMatches() },
                    border = BorderStroke(1.dp, tokens.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Sync Live Score ↻", color = tokens.primary)
                }
            }

            if (match.status == MatchStatus.LIVE) {
                Button(
                    onClick = {
                        if (store.requireSignedInOrPrompt(UrjaRoute.VenueCheckIn(match.id))) {
                            store.navigate(UrjaRoute.VenueCheckIn(match.id))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Watching at ${match.venueName}? Check In (+${PointsConfig.VENUE_CHECKIN_POINTS} pts)", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = { externalNotice = true },
                border = BorderStroke(1.dp, tokens.border),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open External Stream Link (Fallback)", color = tokens.onSurfaceMuted)
            }

            if (externalNotice) {
                Text(
                    text = "External fallback ready: HLS / YouTube Live URL will open directly in browser once M4 stream links are connected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.onSurfaceMuted,
                )
            }
        }
    }
}

// 6. E4.1 & E4.2 — Match Prediction Screen
@Composable
fun PredictionScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val match = store.getMatchById(matchId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "Match Prediction",
            subtitle = match?.let { "${it.teamAShort} vs ${it.teamBShort}  •  ${it.sport}" },
            onBack = onBack,
        )

        if (match == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Match not found", "Could not open predictions for this fixture.")
            }
            return
        }

        val existing = store.predictions[match.id]
        val canPredict = store.grader.canPredict(match)

        var selectedWinner by remember(match.id, existing) {
            mutableStateOf(existing?.pickedWinner ?: match.teamA)
        }
        var bonusAnswers by remember(match.id, existing) {
            mutableStateOf(existing?.bonusAnswers ?: emptyMap())
        }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        val maxPotential = PointsConfig.WINNER_POINTS +
            match.bonusQuestions.sumOf { it.pointsReward } +
            if (match.bonusQuestions.isNotEmpty()) PointsConfig.PERFECT_SWEEP_BONUS else 0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            PillTag(
                                text = if (canPredict) "OPEN • UP TO $maxPotential PTS" else "LOCKED",
                                color = if (canPredict) tokens.secondary else tokens.warning,
                            )
                            Text(match.startTimeLabel, style = MaterialTheme.typography.labelSmall, color = tokens.onSurfaceMuted)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("${match.teamA}  vs  ${match.teamB}", style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
                        Text(
                            text = if (canPredict) {
                                "Predictions lock automatically at match start. Answer all questions right for +${PointsConfig.PERFECT_SWEEP_BONUS} Sweep Bonus!"
                            } else {
                                "Predictions are locked (${match.lockedAtLabel ?: "Match started"})."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onSurfaceMuted,
                        )
                    }
                }
            }

            // Required Question 1: Winner
            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1. Match Winner (Required)", style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                            PillTag(text = "+${PointsConfig.WINNER_POINTS} pts", color = tokens.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(match.teamA, match.teamB).forEach { team ->
                                val picked = selectedWinner == team
                                Surface(
                                    color = if (picked) tokens.primary else tokens.surfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, if (picked) tokens.primary else tokens.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = canPredict) { selectedWinner = team },
                                ) {
                                    Text(
                                        text = team,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (picked) tokens.onPrimary else tokens.onBackground,
                                        modifier = Modifier.padding(vertical = 13.dp, horizontal = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Harder Bonus Questions (Margin + Top Performer)
            items(match.bonusQuestions, key = { it.id }) { q ->
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${q.prompt} (Optional)", style = MaterialTheme.typography.titleMedium, color = tokens.onBackground, modifier = Modifier.weight(1f))
                            PillTag(text = "+${q.pointsReward} pts", color = tokens.secondary)
                        }
                        q.options.forEach { option ->
                            val picked = bonusAnswers[q.id] == option
                            Surface(
                                color = if (picked) tokens.secondary.copy(alpha = 0.2f) else tokens.surfaceElevated,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, if (picked) tokens.secondary else tokens.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canPredict) {
                                        bonusAnswers = if (picked) {
                                            bonusAnswers - q.id
                                        } else {
                                            bonusAnswers + (q.id to option)
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(option, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground)
                                    if (picked) {
                                        Icon(UrjaIcons.Check, contentDescription = "Selected", tint = tokens.secondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = tokens.liveRed, style = MaterialTheme.typography.bodyMedium)
                }
                Button(
                    onClick = {
                        store.savePrediction(match.id, selectedWinner, bonusAnswers)
                            .onSuccess { onBack() }
                            .onFailure { err -> errorMsg = err.message }
                    },
                    enabled = canPredict,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(
                        text = if (canPredict) "Save Prediction ($selectedWinner)" else "Predictions Locked",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

// 7. E4.7 — Live Venue Check-In Screen (Photo + Location Verification)
@Composable
fun VenueCheckInScreen(
    matchId: String,
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val match = store.getMatchById(matchId)
    val venue = match?.let { store.catalogRepo.getVenueById(it.venueId) }

    var photoChoice by remember { mutableStateOf("Camera · Live Stadium Selfie") }
    var simulatedDistance by remember { mutableIntStateOf(venue?.demoDistanceMeters ?: 62) }
    var statusError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "Venue Check-In",
            subtitle = "ATTENDANCE REWARD  •  +${PointsConfig.VENUE_CHECKIN_POINTS} PTS",
            onBack = onBack,
        )

        if (match == null) {
            Box(Modifier.padding(16.dp)) {
                EmptyStateCard("Match not found", "Could not open venue check-in.")
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MatchStatusBadge(status = match.status)
                        Text("${match.teamA} vs ${match.teamB}", style = MaterialTheme.typography.headlineMedium, color = tokens.onBackground)
                        Text("Venue: ${match.venueName}", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        Text(
                            text = "Why we ask for Location & Photo: We confirm you are within ${PointsConfig.VENUE_GEOFENCE_METERS}m of ${match.venueName} during a LIVE match so attendance points stay fair for everyone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.onSurfaceMuted,
                        )
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Step 1 · Attach Match Photo Proof", style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                        FilterChipsBar(
                            options = listOf("Camera · Live Stadium Selfie", "Gallery · Court Photo"),
                            selected = photoChoice,
                            onSelect = { photoChoice = it },
                        )
                    }
                }
            }

            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Step 2 · Verify Campus Location", style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                        Text(
                            text = "Detected distance to ${match.venueName}: ${simulatedDistance}m (limit: ${PointsConfig.VENUE_GEOFENCE_METERS}m)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (simulatedDistance <= PointsConfig.VENUE_GEOFENCE_METERS) tokens.success else tokens.liveRed,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    simulatedDistance = venue?.demoDistanceMeters ?: 62
                                    statusError = null
                                },
                                border = BorderStroke(1.dp, tokens.success),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Inside Stands (${venue?.demoDistanceMeters ?: 62}m)", style = MaterialTheme.typography.labelSmall, color = tokens.success)
                            }
                            OutlinedButton(
                                onClick = {
                                    simulatedDistance = 320
                                    statusError = null
                                },
                                border = BorderStroke(1.dp, tokens.liveRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Test Outside (320m)", style = MaterialTheme.typography.labelSmall, color = tokens.liveRed)
                            }
                        }
                    }
                }
            }

            item {
                if (statusError != null) {
                    Text(statusError.orEmpty(), color = tokens.liveRed, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                }
                Button(
                    onClick = {
                        store.submitVenueCheckIn(match.id, photoChoice, simulatedDistance)
                            .onSuccess { onBack() }
                            .onFailure { err -> statusError = err.message }
                    },
                    enabled = match.status == MatchStatus.LIVE,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.secondary, contentColor = tokens.onPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(UrjaIcons.Camera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verify Attendance & Claim +${PointsConfig.VENUE_CHECKIN_POINTS} pts", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// 8. E1.7 — Profile & Settings Screen
@Composable
fun ProfileScreen(
    store: UrjaAppStore,
    onBack: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val user = store.currentUser
    val prefs = store.notificationPrefs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        DetailTopBar(
            title = "Profile & Settings",
            subtitle = user?.passCode ?: "GUEST SESSION",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EraCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(tokens.primary, tokens.secondary))),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initials = (user?.name ?: "GU").split(" ").filter { it.isNotBlank() }.take(2)
                                .map { it.first().uppercaseChar() }.joinToString("")
                            Text(initials, style = MaterialTheme.typography.titleLarge, color = tokens.onPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user?.name ?: "Guest Explorer", style = MaterialTheme.typography.titleLarge, color = tokens.onBackground)
                            Text(user?.college ?: "Sign in to link your college", style = MaterialTheme.typography.bodyMedium, color = tokens.primary)
                            Text(
                                text = "Balance: ${formatPoints(store.pointsBalance)} pts  •  Predictions: ${store.predictions.size}  •  Vouchers: ${store.redeemedVouchers.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.onSurfaceMuted,
                            )
                        }
                    }
                }
            }

            // Intro & Accessibility controls (E1.2, E1.7)
            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Opening Movie & Motion", style = MaterialTheme.typography.titleMedium, color = tokens.primary)

                        Button(
                            onClick = { store.replayIntro() },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(UrjaIcons.Film, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Watch URJA 2027 Time-Travel Film & FPV", style = MaterialTheme.typography.labelLarge)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduced Motion", style = MaterialTheme.typography.titleMedium, color = tokens.onBackground)
                                Text("Replaces rapid intro cuts with a calm crossfade.", style = MaterialTheme.typography.bodyMedium, color = tokens.onSurfaceMuted)
                            }
                            Switch(
                                checked = store.reducedMotionEnabled,
                                onCheckedChange = { store.toggleReducedMotion(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = tokens.onPrimary, checkedTrackColor = tokens.primary),
                            )
                        }
                    }
                }
            }

            // Notification Preferences (E1.7, E3.8)
            item {
                EraCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Notification Preferences", style = MaterialTheme.typography.titleMedium, color = tokens.primary)
                        PrefSwitchRow("Match Starting Soon", prefs.matchStarting) {
                            store.updateNotificationPrefs(prefs.copy(matchStarting = it))
                        }
                        PrefSwitchRow("Official Results Posted", prefs.resultsPosted) {
                            store.updateNotificationPrefs(prefs.copy(resultsPosted = it))
                        }
                        PrefSwitchRow("Live Stream Alerts", prefs.liveStreams) {
                            store.updateNotificationPrefs(prefs.copy(liveStreams = it))
                        }
                        PrefSwitchRow("Prediction & Check-In Points Awarded", prefs.pointsAwarded) {
                            store.updateNotificationPrefs(prefs.copy(pointsAwarded = it))
                        }
                    }
                }
            }

            item {
                if (store.isSignedIn) {
                    OutlinedButton(
                        onClick = { store.signOut() },
                        border = BorderStroke(1.2.dp, tokens.liveRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Sign Out", style = MaterialTheme.typography.labelLarge, color = tokens.liveRed)
                    }
                } else {
                    Button(
                        onClick = { store.navigate(UrjaRoute.SignIn) },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.primary, contentColor = tokens.onPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Sign In / Create Athlete Pass", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalEraTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tokens.onBackground, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = tokens.onPrimary, checkedTrackColor = tokens.primary),
        )
    }
}
