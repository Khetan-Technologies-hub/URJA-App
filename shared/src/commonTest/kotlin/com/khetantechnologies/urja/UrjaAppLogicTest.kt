package com.khetantechnologies.urja

import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.data.DefaultPredictionGrader
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.NotificationCategory
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.PredictionSave
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.state.selectCheckInMatch
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.theme.UrjaWindowSizeClass
import com.khetantechnologies.urja.ui.theme.computeUrjaLayoutInfo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UrjaAppLogicTest {

    /** The repository contracts are suspend, so tests await the snapshot like the app does. */
    private suspend fun loadedStore(): UrjaAppStore = UrjaAppStore().also { it.loadInitialData() }

    @Test
    fun inAppNotificationFixturesHaveUniqueIdsAndValidMatchLinks() = runTest {
        val store = loadedStore()
        val notifications = FestShowcase.notifications

        assertEquals(notifications.size, notifications.map { it.id }.distinct().size)
        assertTrue(notifications.all { it.id.isNotBlank() })
        assertTrue(notifications.mapNotNull { it.matchId }.all { store.getMatchById(it) != null })
        assertEquals(
            setOf(
                NotificationCategory.MATCH_STARTING,
                NotificationCategory.LIVE_UPDATE,
                NotificationCategory.RESULT_POSTED,
                NotificationCategory.POINTS_AWARDED,
            ),
            notifications.map { it.category }.toSet(),
        )
        notifications.mapNotNull { it.matchId }.forEach { matchId ->
            val route = UrjaRoute.MatchDetail(matchId)
            store.navigate(route)
            assertEquals(route, store.currentRoute)
            assertTrue(store.popBack())
        }
    }

    @Test
    fun fourErasFollowEvolutionOrderAndBacklogContentCounts() = runTest {
        assertEquals(
            listOf(UrjaEra.AADI, UrjaEra.VIRASAT, UrjaEra.UDAAN, UrjaEra.VIJAY),
            UrjaEra.entries,
        )
        val store = loadedStore()
        assertTrue(store.isDataLoaded)
        assertEquals(4, store.aadiSports.size)
        assertEquals(5, store.virasatSports.size)
        assertTrue(store.legends.size >= 8, "VIRASAT Legends Wall requires at least 8 legends")
        assertTrue(store.pastEditions.size >= 4)
        assertTrue(store.events.size >= 6)
        assertTrue(store.venues.size >= 4)
        assertNotNull(store.sportById("sport_wrestling_aadi"))
        assertNotNull(store.venueById(store.venues.first().id))
    }

    @Test
    fun pointsLedgerBalanceAlwaysEqualsSumOfTransactions() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)

        // Register for an event (+50)
        val archeryEvent = store.events.first { it.id == "ev_archery" }
        val regResult = store.registerTeamForEvent(
            eventId = archeryEvent.id,
            teamName = "Dhanur Arrow",
            captainContact = "+91 9876543210",
            members = List(archeryEvent.minTeamSize) { "Athlete ${it + 1}" },
        )
        assertTrue(regResult.isSuccess)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)

        // Redeem a goodie
        val initialStock = store.goodies.first { it.id == "g_sipper" }.stock
        val vouchersBefore = store.redeemedVouchers.size
        val redeemResult = store.redeemGoodie("g_sipper")
        assertTrue(redeemResult.isSuccess)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)
        // The demo athlete arrives with the Day 1 pin voucher already in history.
        assertEquals(vouchersBefore + 1, store.redeemedVouchers.size)
        assertEquals(redeemResult.getOrThrow().id, store.redeemedVouchers.first().id)
        assertEquals(initialStock - 1, store.goodies.first { it.id == "g_sipper" }.stock)
    }

    @Test
    fun predictionLocksOnStartAndAutoGradesPerfectSweep() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()
        val balanceBefore = store.pointsBalance

        val match = store.getMatchById("m_bball_up")!!
        assertEquals(MatchStatus.UPCOMING, match.status)

        val marginQ = match.bonusQuestions[0]
        val topQ = match.bonusQuestions[1]
        val pickedMargin = marginQ.options[0]
        val pickedTop = topQ.options[0]

        val save = store.savePrediction(
            matchId = match.id,
            pickedWinner = match.teamA,
            bonusAnswers = mapOf(
                marginQ.id to pickedMargin,
                topQ.id to pickedTop,
            ),
        )
        assertIs<PredictionSave.Saved>(save)

        // Start match -> predictions lock
        store.startUpcomingMatchForDemo(match.id)
        val lockedAttempt = store.savePrediction(match.id, match.teamB, emptyMap())
        assertIs<PredictionSave.Refused>(lockedAttempt, "Locked live match must reject prediction edits")

        // Finalize match with matching official answers -> Perfect Sweep = 100 + 150 + 200 + 100 = 550 pts
        store.finalizeMatchAndAutoGrade(
            matchId = match.id,
            officialWinner = match.teamA,
            officialBonusAnswers = mapOf(
                marginQ.id to pickedMargin,
                topQ.id to pickedTop,
            ),
        )
        val graded = store.predictions[match.id]
        assertNotNull(graded)
        assertTrue(graded.isGraded)
        assertTrue(graded.perfectSweepEarned)
        assertEquals(
            PointsConfig.WINNER_POINTS + PointsConfig.MARGIN_POINTS + PointsConfig.TOP_PERFORMER_POINTS + PointsConfig.PERFECT_SWEEP_BONUS,
            graded.pointsAwarded,
        )
        assertEquals(balanceBefore + 550, store.pointsBalance)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)

        // Calling finalize again does not double-credit
        store.finalizeMatchAndAutoGrade(match.id, match.teamA)
        assertEquals(balanceBefore + 550, store.pointsBalance)
    }

    @Test
    fun predictionGraderHandlesPartialAndWrongPicks() = runTest {
        val grader = DefaultPredictionGrader
        val store = loadedStore()
        val match = store.getMatchById("m_bball_up")!!.copy(status = MatchStatus.COMPLETED)
        val officialBonus = match.bonusQuestions.associate { it.id to it.options.first() }

        val winnerOnly = grader.gradePrediction(
            match = match,
            prediction = UserPrediction(match.id, match.teamA, emptyMap(), "Saved"),
            officialWinner = match.teamA,
            officialBonusAnswers = officialBonus,
        )
        assertEquals(PointsConfig.WINNER_POINTS, winnerOnly.pointsAwarded)
        assertFalse(winnerOnly.perfectSweepEarned)

        val wrongAll = grader.gradePrediction(
            match = match,
            prediction = UserPrediction(match.id, match.teamB, emptyMap(), "Saved"),
            officialWinner = match.teamA,
            officialBonusAnswers = officialBonus,
        )
        assertEquals(0, wrongAll.pointsAwarded)
    }

    @Test
    fun venueCheckInEnforcesLiveStatusGeofenceAndSingleClaim() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()
        val balanceBefore = store.pointsBalance

        // Outside geofence -> declined
        val farAttempt = store.submitVenueCheckIn("m_cric_live", "Camera", 320)
        assertTrue(farAttempt.isFailure)
        assertEquals(CheckInStatus.DECLINED, store.checkIns["m_cric_live"]?.status)
        assertEquals(balanceBefore, store.pointsBalance)

        // Inside geofence on LIVE match -> verified +150 pts
        val nearAttempt = store.submitVenueCheckIn("m_cric_live", "Camera", 58)
        assertTrue(nearAttempt.isSuccess)
        assertEquals(CheckInStatus.VERIFIED, store.checkIns["m_cric_live"]?.status)
        assertEquals(balanceBefore + PointsConfig.VENUE_CHECKIN_POINTS, store.pointsBalance)

        // Duplicate check-in rejected
        val dupAttempt = store.submitVenueCheckIn("m_cric_live", "Camera", 40)
        assertTrue(dupAttempt.isFailure)
        assertEquals(balanceBefore + PointsConfig.VENUE_CHECKIN_POINTS, store.pointsBalance)

        // Upcoming match rejected
        val upcomingAttempt = store.submitVenueCheckIn("m_bball_up", "Camera", 40)
        assertTrue(upcomingAttempt.isFailure)
    }

    // ---- #67: every Check-In entry point targets the LIVE match ----

    /** Seed matches re-labelled with the given statuses, so each case uses real match shapes. */
    private suspend fun seedMatches(vararg statuses: Pair<String, MatchStatus>): List<FestMatch> {
        val seed = loadedStore().matches
        return statuses.map { (id, status) -> seed.first { it.id == id }.copy(status = status) }
    }

    @Test
    fun checkInMatchPicksLiveOverUpcoming() = runTest {
        val matches = seedMatches(
            "m_bball_up" to MatchStatus.UPCOMING,
            "m_cric_live" to MatchStatus.LIVE,
            "m_foot_up" to MatchStatus.UPCOMING,
        )
        assertEquals("m_cric_live", selectCheckInMatch(matches)?.id)
    }

    @Test
    fun checkInMatchIsNullWithOnlyUpcomingOnlyCompletedOrNoMatches() = runTest {
        assertNull(selectCheckInMatch(seedMatches("m_bball_up" to MatchStatus.UPCOMING, "m_foot_up" to MatchStatus.UPCOMING)))
        assertNull(selectCheckInMatch(seedMatches("m_hockey_done" to MatchStatus.COMPLETED, "m_foot_done" to MatchStatus.COMPLETED)))
        assertNull(selectCheckInMatch(emptyList()))
    }

    @Test
    fun checkInMatchUsesFirstLiveInScheduleOrder() = runTest {
        // A day-2 LIVE match listed before a day-1 LIVE match: the earlier day wins.
        val acrossDays = seedMatches(
            "m_foot_up" to MatchStatus.LIVE, // day 2
            "m_kab_live" to MatchStatus.LIVE, // day 1
        )
        assertEquals("m_kab_live", selectCheckInMatch(acrossDays)?.id)

        // Same day: list order (the order the Schedule shows) decides.
        val sameDay = seedMatches(
            "m_kab_live" to MatchStatus.LIVE, // day 1
            "m_cric_live" to MatchStatus.LIVE, // day 1
        )
        assertEquals("m_kab_live", selectCheckInMatch(sameDay)?.id)
    }

    @Test
    fun seededStoreChecksInToALiveMatchAndSubmitStillRejectsOthers() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()

        assertEquals(MatchStatus.LIVE, assertNotNull(store.checkInMatch).status)
        assertEquals("m_cric_live", store.checkInMatch?.id)
        val checkInsBefore = store.checkIns

        val upcoming = store.submitVenueCheckIn("m_bball_up", "Camera", 10)
        assertEquals("Venue check-in is only open while a match is LIVE.", upcoming.exceptionOrNull()?.message)
        val completed = store.submitVenueCheckIn("m_hockey_done", "Camera", 10)
        assertEquals("Venue check-in is only open while a match is LIVE.", completed.exceptionOrNull()?.message)
        val unknown = store.submitVenueCheckIn("m_does_not_exist", "Camera", 10)
        assertEquals("Match not found.", unknown.exceptionOrNull()?.message)
        // Rejected attempts record nothing.
        assertEquals(checkInsBefore, store.checkIns)
    }

    @Test
    fun teamRegistrationValidatesSquadSizeRules() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()

        // Kabaddi requires 7..12 players
        val tooSmall = store.registerTeamForEvent(
            eventId = "ev_kabaddi",
            teamName = "Mini Squad",
            captainContact = "9999999999",
            members = listOf("A", "B", "C"),
        )
        assertTrue(tooSmall.isFailure)

        val valid = store.registerTeamForEvent(
            eventId = "ev_kabaddi",
            teamName = "TIET Raiders",
            captainContact = "9999999999",
            members = listOf("A1", "A2", "A3", "A4", "A5", "A6", "A7"),
        )
        assertTrue(valid.isSuccess)
    }

    @Test
    fun sessionRestoreReturnsFalseWithoutCachedProfileAndSignOutClearsSession() = runTest {
        // iOS tests share persistent NSUserDefaults across cases.
        clearCachedProfile()
        val store = loadedStore()
        try {
            assertFalse(store.restoreSession())
            assertFalse(store.isSignedIn)

            store.signInWithDemoAccount()
            assertTrue(store.isSignedIn)

            store.signOut()
            assertFalse(store.isSignedIn)
            assertEquals(UrjaRoute.Welcome, store.currentRoute)
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun boomLoginCardCanAuthenticateDirectlyFromIntro() = runTest {
        val store = loadedStore()
        assertEquals(UrjaRoute.Intro, store.currentRoute)
        assertFalse(store.hasFinishedIntro)

        store.markIntroSeen()
        assertTrue(store.hasFinishedIntro)
        assertEquals(UrjaRoute.Intro, store.currentRoute)

        store.signInWithDemoAccount()
        assertTrue(store.isSignedIn)
        assertEquals(UrjaRoute.Hub, store.currentRoute)

        // Signing out returns to the emblem + login card stage
        store.signOut()
        assertFalse(store.isSignedIn)
        assertEquals(UrjaRoute.Welcome, store.currentRoute)
    }

    @Test
    fun pointsFormattingAddsCommasCleanly() {
        assertEquals("0", formatPoints(0))
        assertEquals("750", formatPoints(750))
        assertEquals("1,250", formatPoints(1250))
        assertEquals("-1,500", formatPoints(-1500))
    }

    @Test
    fun quickJumpNavigationAndFestCelebrationWorkEffortlessly() = runTest {
        val store = loadedStore()
        store.signInWithDemoAccount()
        val initialCelebrations = store.celebrationTick
        val initialHype = store.campusHypeCount

        store.jumpToVenues()
        assertEquals(UrjaEra.UDAAN, store.activeEra)
        assertEquals(2, store.udaanSubTabIndex)

        store.jumpToGoodies()
        assertEquals(UrjaEra.VIJAY, store.activeEra)
        assertEquals(3, store.vijaySubTabIndex)

        store.jumpToEvents()
        assertEquals(UrjaEra.AADI, store.activeEra)
        assertTrue(store.aadiScrollToEventsTick > 0)

        store.openGlobalSearch()
        assertTrue(store.isGlobalSearchOpen)
        store.closeGlobalSearch()
        assertFalse(store.isGlobalSearchOpen)

        store.tapCampusHype()
        assertEquals(initialHype + 1, store.campusHypeCount)
        assertEquals(initialCelebrations + 1, store.celebrationTick)

        // Match star toggle
        store.toggleStarMatch("m_bball_up")
        assertTrue("m_bball_up" in store.starredMatchIds)
        store.toggleStarMatch("m_bball_up")
        assertFalse("m_bball_up" in store.starredMatchIds)

        // Live crowd battle cheers
        val beforeA = store.crowdCheerTeamA
        store.cheerLiveTeamA()
        assertEquals(beforeA + 1, store.crowdCheerTeamA)

        // Interactive one-time challenge bonus preserves ledger invariant & blocks duplicate claim
        val balBefore = store.pointsBalance
        assertTrue(store.claimInteractiveBonus("test_bullseye", "Bullseye", "AADI Challenge", 25))
        assertEquals(balBefore + 25, store.pointsBalance)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)
        assertFalse(store.claimInteractiveBonus("test_bullseye", "Bullseye", "Duplicate", 25))
        assertEquals(balBefore + 25, store.pointsBalance)
    }

    @Test
    fun responsiveLayoutAdaptsAcrossCompactPhonePhoneTabletAndLandscape() {
        val compact = computeUrjaLayoutInfo(maxWidth = 340.dp, maxHeight = 640.dp)
        assertEquals(UrjaWindowSizeClass.COMPACT_PHONE, compact.sizeClass)
        assertFalse(compact.useNavigationRail)
        assertEquals(1, compact.twoColOnTablet)
        assertEquals(12.dp, compact.horizontalPadding)

        val phone = computeUrjaLayoutInfo(maxWidth = 412.dp, maxHeight = 915.dp)
        assertEquals(UrjaWindowSizeClass.PHONE, phone.sizeClass)
        assertFalse(phone.useNavigationRail)
        assertEquals(1, phone.catalogColumns)

        val tabletPortrait = computeUrjaLayoutInfo(maxWidth = 768.dp, maxHeight = 1024.dp)
        assertEquals(UrjaWindowSizeClass.MEDIUM_TABLET, tabletPortrait.sizeClass)
        // A tablet in portrait keeps the phone's bottom bar (#66 / #120).
        assertFalse(tabletPortrait.useNavigationRail)
        // Tablets fill the screen: no centred column with empty bands.
        assertEquals(androidx.compose.ui.unit.Dp.Infinity, tabletPortrait.contentMaxWidth)
        assertEquals(2, tabletPortrait.twoColOnTablet)
        assertEquals(2, tabletPortrait.catalogColumns)

        val tabletLandscape = computeUrjaLayoutInfo(maxWidth = 1194.dp, maxHeight = 834.dp)
        assertEquals(UrjaWindowSizeClass.EXPANDED_TABLET, tabletLandscape.sizeClass)
        assertTrue(tabletLandscape.useNavigationRail)
        assertEquals(androidx.compose.ui.unit.Dp.Infinity, tabletLandscape.contentMaxWidth)
        assertEquals(2, tabletLandscape.twoColOnTablet)
        assertEquals(3, tabletLandscape.catalogColumns)

        val landscapePhone = computeUrjaLayoutInfo(maxWidth = 800.dp, maxHeight = 380.dp)
        assertTrue(landscapePhone.isLandscape)
        assertTrue(landscapePhone.useNavigationRail)
        // Hero banner height clamps in short landscape windows so content remains visible
        assertTrue(landscapePhone.heroBannerHeight <= 170.dp)
    }
}
