package com.khetantechnologies.urja

import androidx.compose.ui.unit.dp
import com.khetantechnologies.urja.data.DefaultPredictionGrader
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.DRONE_SCOUT_BONUS_ID
import com.khetantechnologies.urja.model.DRONE_SCOUT_BONUS_POINTS
import com.khetantechnologies.urja.model.DroneJourneyCatalog
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.formatPoints
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.theme.UrjaWindowSizeClass
import com.khetantechnologies.urja.ui.theme.computeUrjaLayoutInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UrjaAppLogicTest {

    @Test
    fun fourErasFollowEvolutionOrderAndBacklogContentCounts() {
        assertEquals(
            listOf(UrjaEra.AADI, UrjaEra.VIRASAT, UrjaEra.UDAAN, UrjaEra.VIJAY),
            UrjaEra.entries,
        )
        val store = UrjaAppStore()
        assertEquals(4, store.catalogRepo.getAadiOriginSports().size)
        assertEquals(5, store.catalogRepo.getVirasatTraditionalSports().size)
        assertTrue(store.catalogRepo.getLegends().size >= 8, "VIRASAT Legends Wall requires at least 8 legends")
        assertTrue(store.catalogRepo.getPastEditions().size >= 4)
        assertTrue(store.catalogRepo.getEvents().size >= 6)
        assertTrue(store.catalogRepo.getVenues().size >= 4)
    }

    @Test
    fun pointsLedgerBalanceAlwaysEqualsSumOfTransactions() {
        val store = UrjaAppStore()
        store.signInWithDemoAccount()
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)

        // Register for an event (+50)
        val archeryEvent = store.catalogRepo.getEvents().first { it.id == "ev_archery" }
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
        val redeemResult = store.redeemGoodie("g_sipper")
        assertTrue(redeemResult.isSuccess)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)
        assertEquals(1, store.redeemedVouchers.size)
        assertEquals(initialStock - 1, store.goodies.first { it.id == "g_sipper" }.stock)
    }

    @Test
    fun predictionLocksOnStartAndAutoGradesPerfectSweep() {
        val store = UrjaAppStore()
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
        assertTrue(save.isSuccess)

        // Start match -> predictions lock
        store.startUpcomingMatchForDemo(match.id)
        val lockedAttempt = store.savePrediction(match.id, match.teamB, emptyMap())
        assertTrue(lockedAttempt.isFailure, "Locked live match must reject prediction edits")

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
    fun predictionGraderHandlesPartialAndWrongPicks() {
        val grader = DefaultPredictionGrader
        val store = UrjaAppStore()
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
    fun venueCheckInEnforcesLiveStatusGeofenceAndSingleClaim() {
        val store = UrjaAppStore()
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

    @Test
    fun teamRegistrationValidatesSquadSizeRules() {
        val store = UrjaAppStore()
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
    fun guestModePromptsSignInAndResumesPendingDestination() {
        val store = UrjaAppStore()
        store.finishIntro()
        store.continueAsGuest()
        assertFalse(store.isSignedIn)

        val target = UrjaRoute.PredictMatch("m_bball_up")
        val allowed = store.requireSignedInOrPrompt(target)
        assertFalse(allowed)
        assertEquals(UrjaRoute.SignIn, store.currentRoute)

        // Signing in resumes directly to the pending prediction screen
        store.signInWithDemoAccount()
        assertTrue(store.isSignedIn)
        assertEquals(target, store.currentRoute)
    }

    @Test
    fun pointsFormattingAddsCommasCleanly() {
        assertEquals("0", formatPoints(0))
        assertEquals("750", formatPoints(750))
        assertEquals("1,250", formatPoints(1250))
        assertEquals("-1,500", formatPoints(-1500))
    }

    @Test
    fun quickJumpNavigationAndFestCelebrationWorkEffortlessly() {
        val store = UrjaAppStore()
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
        assertTrue(tabletPortrait.useNavigationRail)
        assertEquals(2, tabletPortrait.twoColOnTablet)
        assertEquals(2, tabletPortrait.catalogColumns)

        val tabletLandscape = computeUrjaLayoutInfo(maxWidth = 1194.dp, maxHeight = 834.dp)
        assertEquals(UrjaWindowSizeClass.EXPANDED_TABLET, tabletLandscape.sizeClass)
        assertTrue(tabletLandscape.useNavigationRail)
        assertEquals(2, tabletLandscape.twoColOnTablet)
        assertEquals(3, tabletLandscape.catalogColumns)

        val landscapePhone = computeUrjaLayoutInfo(maxWidth = 800.dp, maxHeight = 380.dp)
        assertTrue(landscapePhone.isLandscape)
        assertTrue(landscapePhone.useNavigationRail)
        // Hero banner height clamps in short landscape windows so content remains visible
        assertTrue(landscapePhone.heroBannerHeight <= 170.dp)
    }

    @Test
    fun interactiveDroneJourneyTelemetryAndAerialBonusWork() {
        assertEquals(6, DroneJourneyCatalog.milestones.size)
        assertEquals(5, DroneJourneyCatalog.scannableMilestones.size)

        assertEquals("ancient_avenue", DroneJourneyCatalog.resolveActiveMilestone(0.04f).id)
        assertEquals("heritage_avenue", DroneJourneyCatalog.resolveActiveMilestone(0.24f).id)
        assertEquals("metro_streets", DroneJourneyCatalog.resolveActiveMilestone(0.45f).id)
        assertEquals("olympic_boulevard", DroneJourneyCatalog.resolveActiveMilestone(0.66f).id)
        assertEquals("smart_city_2027", DroneJourneyCatalog.resolveActiveMilestone(0.84f).id)
        assertEquals("tiet_campus_finale", DroneJourneyCatalog.resolveActiveMilestone(0.99f).id)

        // Rolling City FPV chronometer progresses smoothly from 3000 BCE -> 1950s -> 2000s -> 2020s -> 2027
        assertEquals("3000 BCE", DroneJourneyCatalog.formatChronometerYear(0f))
        assertTrue(DroneJourneyCatalog.formatChronometerYear(0.08f).endsWith("BCE"))
        assertTrue(DroneJourneyCatalog.formatChronometerYear(0.25f).toInt() in 1950..1983)
        assertTrue(DroneJourneyCatalog.formatChronometerYear(0.45f).toInt() in 2000..2015)
        assertTrue(DroneJourneyCatalog.formatChronometerYear(0.65f).toInt() in 2018..2024)
        assertEquals("2027", DroneJourneyCatalog.formatChronometerYear(1f))

        // Low street-level City FPV climbs cleanly over TIET Patiala night skyline finale
        val streetAlt = DroneJourneyCatalog.computeAltitudeMeters(0.40f, hyperFov = false)
        val hyperStreetAlt = DroneJourneyCatalog.computeAltitudeMeters(0.40f, hyperFov = true)
        val finaleAlt = DroneJourneyCatalog.computeAltitudeMeters(1.0f, hyperFov = false)
        assertTrue(hyperStreetAlt < streetAlt)
        assertTrue(finaleAlt > streetAlt)

        // Speed responds cleanly to pause and 2x warp boost
        assertEquals(0, DroneJourneyCatalog.computeSpeedKmh(0.40f, isPaused = true, turboBoost = false))
        val cruise = DroneJourneyCatalog.computeSpeedKmh(0.40f, isPaused = false, turboBoost = false)
        val turbo = DroneJourneyCatalog.computeSpeedKmh(0.40f, isPaused = false, turboBoost = true)
        assertTrue(turbo > cruise)

        // Compass heading wraps neatly in [0, 359]
        assertEquals(0, DroneJourneyCatalog.computeCompassHeading(0f))
        assertTrue(DroneJourneyCatalog.computeCompassHeading(-1f) in 330..359)
        assertTrue(DroneJourneyCatalog.computeCompassHeading(1f) in 1..30)

        // Aerial scout bonus integrates with store ledger once only
        val store = UrjaAppStore()
        store.signInWithDemoAccount()
        val before = store.pointsBalance
        assertTrue(
            store.claimInteractiveBonus(
                bonusId = DRONE_SCOUT_BONUS_ID,
                title = "City FPV Evolution Scout",
                detail = "Captured 3+ real-world sports & tech eras",
                points = DRONE_SCOUT_BONUS_POINTS,
            ),
        )
        assertEquals(before + DRONE_SCOUT_BONUS_POINTS, store.pointsBalance)
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)
    }
}
