package com.khetantechnologies.urja.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserPrediction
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
import com.khetantechnologies.urja.ui.components.PillTag
import com.khetantechnologies.urja.ui.components.SectionHeader
import com.khetantechnologies.urja.ui.components.UrjaIcons
import com.khetantechnologies.urja.ui.components.VijayDailyEnergyDropCard
import com.khetantechnologies.urja.ui.theme.LocalEraTokens
import com.khetantechnologies.urja.ui.theme.LocalUrjaLayoutInfo
import com.khetantechnologies.urja.ui.theme.adaptiveGridItems

private enum class VijaySection(val label: String) {
    PREDICT("Predict"),
    CHECK_IN("Check-In"),
    POINTS("Points & Ranks"),
    GOODIES("Goodies"),
}

/**
 * Chapter IV: VIJAY — The Future (E4.1 – E4.7)
 * Next-Gen Champions spotlight, Match Predictions (Locking + Auto-Grading),
 * Live Venue Photo/GPS Check-In, Personal Points Table, Individual & College Leaderboards
 * (with pinned user row), and Goodies Redemption Store.
 */
@Composable
fun VijayTabScreen(
    store: UrjaAppStore,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    val futureStars = remember { store.catalogRepo.getVijayFutureChampions() }
    val activeSection = VijaySection.entries.getOrElse(store.vijaySubTabIndex) { VijaySection.PREDICT }
    var leaderboardMode by remember { mutableStateOf("Individual") }

    val openMatches = store.matches.filter { it.status == MatchStatus.UPCOMING }
    val liveMatches = store.matches.filter { it.status == MatchStatus.LIVE }
    val completedMatches = store.matches.filter { it.status == MatchStatus.COMPLETED }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = layout.horizontalPadding,
                end = layout.horizontalPadding,
                top = 12.dp,
                bottom = if (activeSection == VijaySection.POINTS) 92.dp else 20.dp,
            ),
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
                    era = UrjaEra.VIJAY,
                    pointsBalance = store.pointsBalance,
                    isGuest = !store.isSignedIn,
                    onPointsClick = { store.setVijaySubTab(2) },
                    onProfileClick = { store.navigate(UrjaRoute.Profile) },
                )
            }

            item {
                KineticEraMarquee(era = UrjaEra.VIJAY)
            }

            // Interactive Spinning Daily Energy Drop Orb (+75 pts!)
            item {
                VijayDailyEnergyDropCard(store = store)
            }

            // Next-Gen Champions Spotlight (Neeraj Chopra, Gukesh, Chess Olympiad, Asian Games, URJA Stars)
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(futureStars, key = { it.id }) { star ->
                        FutureChampionCard(star)
                    }
                }
            }

            // VIJAY Sub-navigation
            item {
                FilterChipsBar(
                    options = VijaySection.entries.map { it.label },
                    selected = activeSection.label,
                    onSelect = { lbl ->
                        val idx = VijaySection.entries.indexOfFirst { it.label == lbl }
                        if (idx >= 0) store.setVijaySubTab(idx)
                    },
                )
            }

            when (activeSection) {
                VijaySection.PREDICT -> {
                    item {
                        SectionHeader(
                            title = "Open Match Predictions (${openMatches.size})",
                            subtitle = "Winner +${PointsConfig.WINNER_POINTS} • Margin +${PointsConfig.MARGIN_POINTS} • MVP +${PointsConfig.TOP_PERFORMER_POINTS} • Sweep +${PointsConfig.PERFECT_SWEEP_BONUS}",
                        )
                    }

                    if (openMatches.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "All matches have started or finished",
                                message = "Check your locked & graded predictions below.",
                            )
                        }
                    } else {
                        adaptiveGridItems(
                            items = openMatches,
                            columns = layout.twoColOnTablet,
                            keyPrefix = "vijay_open_pred",
                        ) { match ->
                            PredictionMatchCard(
                                match = match,
                                existing = store.predictions[match.id],
                                onQuickPickWinner = { winner ->
                                    if (store.requireSignedInOrPrompt(UrjaRoute.PredictMatch(match.id))) {
                                        val existingBonus = store.predictions[match.id]?.bonusAnswers ?: emptyMap()
                                        store.savePrediction(match.id, winner, existingBonus)
                                    }
                                },
                                onPredictClick = {
                                    if (store.requireSignedInOrPrompt(UrjaRoute.PredictMatch(match.id))) {
                                        store.navigate(UrjaRoute.PredictMatch(match.id))
                                    }
                                },
                                onSimulateStart = { store.startUpcomingMatchForDemo(match.id) },
                                onSimulateResult = { store.finalizeMatchAndAutoGrade(match.id) },
                            )
                        }
                    }

                    // Locked Live Matches (E4.2)
                    if (liveMatches.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            SectionHeader(
                                title = "Locked · Match In Progress (${liveMatches.size})",
                                subtitle = "Predictions lock automatically once a match starts",
                            )
                        }
                        items(liveMatches, key = { it.id }) { match ->
                            PredictionMatchCard(
                                match = match,
                                existing = store.predictions[match.id],
                                onPredictClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                                onSimulateStart = null,
                                onSimulateResult = { store.finalizeMatchAndAutoGrade(match.id) },
                            )
                        }
                    }

                    // My Graded Prediction History (E4.2, E4.3)
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeader(
                            title = "Settled & Graded Results (${completedMatches.size})",
                            subtitle = "Points are awarded automatically when official results are posted",
                        )
                    }
                    items(completedMatches, key = { it.id }) { match ->
                        PredictionMatchCard(
                            match = match,
                            existing = store.predictions[match.id],
                            onPredictClick = { store.navigate(UrjaRoute.MatchDetail(match.id)) },
                            onSimulateStart = null,
                            onSimulateResult = null,
                        )
                    }
                }

                VijaySection.CHECK_IN -> {
                    item {
                        SectionHeader(
                            title = "Live Venue Check-In (+${PointsConfig.VENUE_CHECKIN_POINTS} pts)",
                            subtitle = "Available only for LIVE matches • Verified by live photo + campus GPS",
                        )
                    }

                    if (liveMatches.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No matches currently LIVE",
                                message = "Venue check-in unlocks the moment a match kicks off.",
                            )
                        }
                    } else {
                        items(liveMatches, key = { it.id }) { match ->
                            val checkIn = store.checkIns[match.id]
                            EraCard(highlightBorder = checkIn?.status == CheckInStatus.VERIFIED) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MatchStatusBadge(status = MatchStatus.LIVE)
                                        PillTag(
                                            text = checkIn?.status?.label?.uppercase() ?: "+${PointsConfig.VENUE_CHECKIN_POINTS} PTS",
                                            color = when (checkIn?.status) {
                                                CheckInStatus.VERIFIED -> tokens.success
                                                CheckInStatus.DECLINED -> tokens.liveRed
                                                else -> tokens.primary
                                            },
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${match.teamA} vs ${match.teamB}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.onBackground,
                                    )
                                    Text(
                                        text = "${match.sport}  •  ${match.venueName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.onSurfaceMuted,
                                    )
                                    if (checkIn != null) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = checkIn.note,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (checkIn.status == CheckInStatus.VERIFIED) tokens.success else tokens.liveRed,
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            if (store.requireSignedInOrPrompt(UrjaRoute.VenueCheckIn(match.id))) {
                                                store.navigate(UrjaRoute.VenueCheckIn(match.id))
                                            }
                                        },
                                        enabled = checkIn?.status != CheckInStatus.VERIFIED,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tokens.secondary,
                                            contentColor = tokens.onPrimary,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(UrjaIcons.Camera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (checkIn?.status == CheckInStatus.VERIFIED) {
                                                "Attendance Verified ✓"
                                            } else {
                                                "I'm at the Match — Verify Photo & GPS"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (store.checkIns.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Your Check-In Log",
                                subtitle = "One verified check-in per match • Up to ${PointsConfig.MAX_CHECKINS_PER_DAY}/day",
                            )
                        }
                        items(store.checkIns.values.toList(), key = { it.matchId }) { rec ->
                            EraCard {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = rec.venueName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = tokens.onBackground,
                                        )
                                        PillTag(
                                            text = if (rec.status == CheckInStatus.VERIFIED) "+${rec.pointsAwarded} pts" else rec.status.label,
                                            color = if (rec.status == CheckInStatus.VERIFIED) tokens.success else tokens.liveRed,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${rec.photoSourceLabel}  •  ${rec.distanceMeters}m  •  ${rec.timestampLabel}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = tokens.onSurfaceMuted,
                                    )
                                }
                            }
                        }
                    }
                }

                VijaySection.POINTS -> {
                    // Personal Points Table + Progress toward next reward tier (E4.4)
                    item {
                        val tierProgress = (store.pointsBalance.toFloat() / store.nextRewardTierTarget.toFloat()).coerceIn(0f, 1f)
                        EraCard(highlightBorder = true) {
                            Column(
                                modifier = Modifier
                                    .background(Brush.linearGradient(listOf(tokens.surfaceElevated, tokens.surface)))
                                    .padding(18.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "PERSONAL POINTS BALANCE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.primary,
                                        )
                                        Text(
                                            text = "${formatPoints(store.pointsBalance)} pts",
                                            style = MaterialTheme.typography.headlineLarge,
                                            color = tokens.onBackground,
                                        )
                                    }
                                    Button(
                                        onClick = { store.setVijaySubTab(3) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tokens.secondary,
                                            contentColor = tokens.onPrimary,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Redeem →", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Next tier: ${store.nextRewardTierLabel}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = tokens.onSurfaceMuted,
                                    )
                                    Text(
                                        text = "${(tierProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.secondary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { tierProgress },
                                    color = tokens.secondary,
                                    trackColor = tokens.background,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                            }
                        }
                    }

                    // Leaderboard Toggle: Individual vs College-wise (E4.5)
                    item {
                        SectionHeader(
                            title = "URJA 2027 Leaderboards",
                            subtitle = "Top 3 highlighted • Updates live as predictions & check-ins land",
                        )
                    }

                    item {
                        FilterChipsBar(
                            options = listOf("Individual", "College-wise"),
                            selected = leaderboardMode,
                            onSelect = { leaderboardMode = it },
                        )
                    }

                    if (leaderboardMode == "Individual") {
                        itemsIndexed(store.individualLeaderboard, key = { _, item -> item.id }) { idx, entry ->
                            IndividualLeaderboardRow(rank = idx + 1, entry = entry)
                        }
                    } else {
                        itemsIndexed(store.collegeStandings, key = { _, item -> item.college }) { idx, standing ->
                            CollegeLeaderboardRow(rank = idx + 1, standing = standing)
                        }
                    }

                    // Itemized Points Ledger (E4.4)
                    item {
                        Spacer(Modifier.height(4.dp))
                        SectionHeader(
                            title = "Points Ledger (${store.transactions.size} entries)",
                            subtitle = "Balance (${formatPoints(store.pointsBalance)} pts) equals the exact sum of all entries",
                        )
                    }

                    items(store.transactions, key = { it.id }) { tx ->
                        PointsLedgerRow(tx = tx)
                    }
                }

                VijaySection.GOODIES -> {
                    item {
                        SectionHeader(
                            title = "URJA Goodies Store",
                            subtitle = "Available Balance: ${formatPoints(store.pointsBalance)} pts • Pick up at campus desk with code",
                        )
                    }

                    if (store.redeemedVouchers.isNotEmpty()) {
                        item {
                            Text(
                                text = "YOUR REDEEMED CODES (${store.redeemedVouchers.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.secondary,
                            )
                        }
                        items(store.redeemedVouchers, key = { it.id }) { voucher ->
                            RedeemedVoucherCard(voucher = voucher)
                        }
                    }

                    adaptiveGridItems(
                        items = store.goodies,
                        columns = layout.catalogColumns,
                        keyPrefix = "vijay_goodies",
                    ) { item ->
                        GoodieCatalogCard(
                            item = item,
                            userBalance = store.pointsBalance,
                            onRedeem = {
                                if (store.requireSignedInOrPrompt()) {
                                    store.redeemGoodie(item.id)
                                }
                            },
                        )
                    }
                }
            }
        }

        // E4.5: Pinned user rank bar always visible while browsing Leaderboards
        if (activeSection == VijaySection.POINTS) {
            val myRank = store.currentUserRank
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
                color = tokens.surfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, tokens.primary),
                shadowElevation = 10.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = tokens.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "#$myRank",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.onPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = store.currentUser?.name ?: "You (Guest)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.onBackground,
                            )
                            Text(
                                text = "${store.currentUser?.college ?: "TIET Patiala"}  •  Your pinned rank",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.onSurfaceMuted,
                            )
                        }
                    }
                    Text(
                        text = "${formatPoints(store.totalEarnedPoints)} pts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = tokens.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FutureChampionCard(star: FutureChampion) {
    val tokens = LocalEraTokens.current
    val layout = LocalUrjaLayoutInfo.current
    Surface(
        modifier = Modifier.width(layout.compactCarouselCardWidth),
        color = tokens.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            PillTag(text = star.badge, color = tokens.secondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = star.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.onBackground,
            )
            Text(
                text = star.discipline,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = star.achievement,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = tokens.onSurfaceMuted,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun PredictionMatchCard(
    match: FestMatch,
    existing: UserPrediction?,
    onPredictClick: () -> Unit,
    onSimulateStart: (() -> Unit)?,
    onSimulateResult: (() -> Unit)?,
    onQuickPickWinner: ((String) -> Unit)? = null,
) {
    val tokens = LocalEraTokens.current
    val isLocked = match.status != MatchStatus.UPCOMING

    EraCard(highlightBorder = existing != null) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${match.sport.uppercase()}  •  ${match.stage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.primary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isLocked) {
                        Icon(
                            imageVector = UrjaIcons.Lock,
                            contentDescription = "Locked",
                            tint = tokens.warning,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    MatchStatusBadge(status = match.status)
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "${match.teamA}  vs  ${match.teamB}",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onBackground,
            )
            Text(
                text = if (isLocked) {
                    "${match.lockedAtLabel ?: "Locked"}  •  ${match.clockOrDetail}"
                } else {
                    "${match.dayLabel}  •  ${match.startTimeLabel}  •  ${match.venueName}"
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                color = tokens.onSurfaceMuted,
            )

            if (existing != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (existing.isGraded && existing.pointsAwarded > 0) tokens.success else tokens.border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(11.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Your Pick: ${existing.pickedWinner}",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.onBackground,
                            )
                            if (existing.isGraded) {
                                PillTag(
                                    text = if (existing.perfectSweepEarned) "SWEEP +${existing.pointsAwarded} pts" else "+${existing.pointsAwarded} pts",
                                    color = if (existing.pointsAwarded > 0) tokens.success else tokens.onSurfaceMuted,
                                )
                            } else {
                                PillTag(
                                    text = if (isLocked) "LOCKED" else "EDITABLE",
                                    color = if (isLocked) tokens.warning else tokens.secondary,
                                )
                            }
                        }
                        if (existing.isGraded) {
                            Spacer(Modifier.height(4.dp))
                            existing.gradingBreakdown.forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = tokens.onSurfaceMuted,
                                )
                            }
                        } else if (existing.bonusAnswers.isNotEmpty()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${existing.bonusAnswers.size} bonus pick(s) saved • ${existing.savedAtLabel}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = tokens.onSurfaceMuted,
                            )
                        }
                    }
                }
            }

            // 1-Tap Inline Quick-Pick Winner Buttons for effortless instant predicting!
            if (!isLocked && onQuickPickWinner != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "1-TAP QUICK PICK WINNER (+${PointsConfig.WINNER_POINTS} PTS)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.secondary,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(match.teamA to match.teamAShort, match.teamB to match.teamBShort).forEach { (team, shortName) ->
                        val picked = existing?.pickedWinner == team
                        Surface(
                            color = if (picked) tokens.primary else tokens.surfaceElevated,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(
                                if (picked) 1.5.dp else 1.dp,
                                if (picked) tokens.secondary else tokens.border,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onQuickPickWinner(team) },
                        ) {
                            Text(
                                text = if (picked) "✓ $shortName Picked" else "Pick $shortName",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = if (picked) tokens.onPrimary else tokens.onBackground,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isLocked) {
                    Button(
                        onClick = onPredictClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.primary,
                            contentColor = tokens.onPrimary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(UrjaIcons.Target, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (existing != null) "+350 Bonus Picks" else "Full Predict (+550)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (onSimulateStart != null) {
                    OutlinedButton(
                        onClick = onSimulateStart,
                        border = BorderStroke(1.dp, tokens.border),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Demo Lock", style = MaterialTheme.typography.labelLarge, color = tokens.warning)
                    }
                }
                if (onSimulateResult != null && match.status != MatchStatus.COMPLETED) {
                    OutlinedButton(
                        onClick = onSimulateResult,
                        border = BorderStroke(1.dp, tokens.secondary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = if (isLocked) Modifier.fillMaxWidth() else Modifier,
                    ) {
                        Text(
                            text = if (isLocked) "Simulate Final Result & Auto-Grade" else "Settle",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndividualLeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
) {
    val tokens = LocalEraTokens.current
    val podiumColor = when (rank) {
        1 -> Color(0xFFFFD60A)
        2 -> Color(0xFFD8DEE9)
        3 -> Color(0xFFE09F5A)
        else -> tokens.onSurfaceMuted
    }
    EraCard(highlightBorder = entry.isCurrentUser || rank <= 3) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = if (rank <= 3) podiumColor else tokens.surfaceElevated,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (rank <= 3) Color(0xFF0A0A0D) else tokens.onBackground,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (entry.isCurrentUser) tokens.primary else tokens.onBackground,
                        )
                        if (entry.isCurrentUser) {
                            PillTag(text = "YOU", color = tokens.secondary)
                        }
                    }
                    Text(
                        text = "${entry.college}  •  ${entry.accuracyPercent}% prediction accuracy",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tokens.onSurfaceMuted,
                    )
                }
            }
            Text(
                text = "${formatPoints(entry.points)} pts",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (rank == 1) podiumColor else tokens.primary,
            )
        }
    }
}

@Composable
private fun CollegeLeaderboardRow(
    rank: Int,
    standing: CollegeStanding,
) {
    val tokens = LocalEraTokens.current
    EraCard(highlightBorder = standing.isUserCollege || rank == 1) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (rank == 1) Color(0xFFFFD60A) else tokens.primary,
                    modifier = Modifier.width(38.dp),
                )
                Column {
                    Text(
                        text = standing.college + if (standing.isUserCollege) "  (Your College)" else "",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.onBackground,
                    )
                    Text(
                        text = "${standing.participantsCount} ranked fan(s)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tokens.onSurfaceMuted,
                    )
                }
            }
            Text(
                text = "${formatPoints(standing.totalPoints)} pts",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = tokens.secondary,
            )
        }
    }
}

@Composable
private fun PointsLedgerRow(tx: PointTransaction) {
    val tokens = LocalEraTokens.current
    val positive = tx.pointsDelta >= 0
    val deltaColor = if (positive) tokens.success else tokens.liveRed

    EraCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PillTag(
                        text = tx.source.label.uppercase(),
                        color = when (tx.source) {
                            PointSource.PREDICTION -> tokens.primary
                            PointSource.ATTENDANCE -> tokens.secondary
                            PointSource.BONUS -> tokens.warning
                            PointSource.REDEMPTION -> tokens.liveRed
                        },
                    )
                    Text(
                        text = tx.timestampLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        color = tokens.onSurfaceMuted,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.onBackground,
                )
                Text(
                    text = tx.detail,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tokens.onSurfaceMuted,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "${if (positive) "+" else ""}${formatPoints(tx.pointsDelta)}",
                style = MaterialTheme.typography.titleLarge,
                color = deltaColor,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun GoodieCatalogCard(
    item: GoodieItem,
    userBalance: Int,
    onRedeem: () -> Unit,
) {
    val tokens = LocalEraTokens.current
    val canAfford = userBalance >= item.pointsCost && item.stock > 0

    EraCard(highlightBorder = canAfford) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillTag(text = item.tag, color = tokens.secondary)
                Text(
                    text = if (item.stock > 0) "${item.stock} left in stock" else "OUT OF STOCK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.stock > 0) tokens.onSurfaceMuted else tokens.liveRed,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onBackground,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onSurfaceMuted,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pickup: ${item.pickupDesk}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.primary,
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = tokens.border.copy(alpha = 0.5f))
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatPoints(item.pointsCost)} pts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.primary,
                )
                Button(
                    onClick = onRedeem,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canAfford) tokens.primary else tokens.surfaceElevated,
                        contentColor = if (canAfford) tokens.onPrimary else tokens.onSurfaceMuted,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(UrjaIcons.Gift, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            item.stock <= 0 -> "Sold Out"
                            canAfford -> "Redeem Now"
                            else -> "Need ${formatPoints(item.pointsCost - userBalance)} more"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun RedeemedVoucherCard(voucher: RedeemedVoucher) {
    val tokens = LocalEraTokens.current
    EraCard(highlightBorder = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Deterministic mini QR pattern generated from voucher code (E4.6)
            MiniQrMatrix(code = voucher.code, modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REDEEMED VOUCHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.secondary,
                )
                Text(
                    text = voucher.goodieName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.onBackground,
                )
                Text(
                    text = "Code: ${voucher.code}",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.primary,
                )
                Text(
                    text = "${voucher.pickupDesk}  •  ${voucher.redeemedAtLabel}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tokens.onSurfaceMuted,
                )
            }
        }
    }
}

@Composable
private fun MiniQrMatrix(
    code: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val grid = 7
            val cell = size.width / grid
            val hash = code.hashCode()
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val corner = (r < 2 && c < 2) || (r < 2 && c >= grid - 2) || (r >= grid - 2 && c < 2)
                    val bit = ((hash shr ((r * grid + c) % 28)) and 1) == 1
                    if (corner || bit) {
                        drawRect(
                            color = Color(0xFF0A0A12),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell - 0.5f, cell - 0.5f),
                        )
                    }
                }
            }
        }
    }
}
