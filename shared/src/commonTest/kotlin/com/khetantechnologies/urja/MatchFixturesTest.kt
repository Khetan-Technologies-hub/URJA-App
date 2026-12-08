package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.BonusQuestionDto
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.FirebaseEmulators
import com.khetantechnologies.urja.data.FixtureDto
import com.khetantechnologies.urja.data.FixtureListDto
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.toFestMatch
import com.khetantechnologies.urja.data.toFestMatches
import com.khetantechnologies.urja.model.BonusQuestionKind
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.util.MatchTiming
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #93: server fixtures, their mapping, the countdown, and the no-demo-fallback rule. */
class MatchFixturesTest {

    // --- Mapping ---

    private fun dto(
        id: String,
        status: String = "UPCOMING",
        dayNumber: Int = 1,
        kickoffAt: Long? = null,
        bonusKinds: List<String> = listOf("WINNING_MARGIN", "TOP_PERFORMER"),
    ) = FixtureDto(
        id = id,
        sport = "Hockey",
        stage = "Semi-final (Sample)",
        dayNumber = dayNumber,
        dayLabel = "Day $dayNumber · 19 Feb",
        startTimeLabel = "10:00 AM IST",
        countdownLabel = "Upcoming",
        clockOrDetail = "Field A",
        venueId = "v_track",
        venueName = "Turf Oval",
        teamA = "Sample College A",
        teamAShort = "SCA",
        teamB = "Sample College B",
        teamBShort = "SCB",
        scoreA = "—",
        scoreB = "—",
        status = status,
        isStreamed = false,
        streamChannel = "",
        streamViewers = 0,
        kickoffAt = kickoffAt,
        bonusQuestions = bonusKinds.mapIndexed { index, kind ->
            BonusQuestionDto("q$index", kind, "Prompt $index", 150, listOf("A", "B"))
        },
    )

    @Test
    fun aFixtureMapsToAFestMatch() {
        val match = assertNotNull(dto("sample_1", status = "LIVE", kickoffAt = 1_800_000_000_000).toFestMatch())
        assertEquals("sample_1", match.id)
        assertEquals(MatchStatus.LIVE, match.status)
        assertEquals("Sample College A", match.teamA)
        assertEquals(1_800_000_000_000, match.kickoffAtMillis)
        assertEquals(listOf(BonusQuestionKind.WINNING_MARGIN, BonusQuestionKind.TOP_PERFORMER), match.bonusQuestions.map { it.kind })
        assertEquals(MatchStatus.COMPLETED, dto("done", status = "COMPLETED").toFestMatch()?.status)
        assertNull(dto("untimed").toFestMatch()?.kickoffAtMillis)
    }

    @Test
    fun unknownStatusesAndBonusKindsAreSkippedNotGuessed() {
        assertNull(dto("x", status = "POSTPONED").toFestMatch())
        val match = assertNotNull(dto("y", bonusKinds = listOf("WINNING_MARGIN", "FIRST_SCORER")).toFestMatch())
        assertEquals(listOf("q0"), match.bonusQuestions.map { it.id })
    }

    @Test
    fun fixturesAreOrderedByDayThenKickoffWithUntimedLast() {
        val list = FixtureListDto(
            listOf(
                dto("d2_early", dayNumber = 2, kickoffAt = 1_000),
                dto("d1_untimed", dayNumber = 1),
                dto("d1_late", dayNumber = 1, kickoffAt = 9_000),
                dto("d1_early", dayNumber = 1, kickoffAt = 2_000),
                dto("bad", status = "?"),
            ),
        )
        assertEquals(listOf("d1_early", "d1_late", "d1_untimed", "d2_early"), list.toFestMatches().map { it.id })
    }

    // --- Countdown ---

    private val minute = 60_000L
    private val hour = 60 * minute

    @Test
    fun startsInReadsInDaysHoursAndMinutes() {
        assertEquals("Starts in 45m", MatchTiming.startsIn(45 * minute))
        assertEquals("Starts in 1m", MatchTiming.startsIn(10_000))
        assertEquals("Starts in 2h 15m", MatchTiming.startsIn(2 * hour + 15 * minute))
        assertEquals("Starts in 18h", MatchTiming.startsIn(18 * hour))
        assertEquals("Starts in 3d 4h", MatchTiming.startsIn(76 * hour))
        assertEquals("Starts in 2d", MatchTiming.startsIn(48 * hour))
        assertEquals("Starting now", MatchTiming.startsIn(0))
        assertEquals("Starting now", MatchTiming.startsIn(-5 * minute))
    }

    @Test
    fun countdownComesFromKickoffAtAndFallsBackToTheStoredLabel() {
        val kickoff = 1_800_000_000_000
        val upcoming = assertNotNull(dto("u", kickoffAt = kickoff).toFestMatch())
        assertEquals("Starts in 2h 15m", MatchTiming.countdownText(upcoming, kickoff - 2 * hour - 15 * minute))
        assertEquals("LIVE NOW", MatchTiming.countdownText(upcoming.copy(status = MatchStatus.LIVE), kickoff + minute))
        assertEquals("COMPLETED", MatchTiming.countdownText(upcoming.copy(status = MatchStatus.COMPLETED), kickoff))

        val untimed = upcoming.copy(kickoffAtMillis = null, countdownLabel = "Day 3 Feature", lockedAtLabel = "Locked at 10:00 AM")
        assertEquals("Day 3 Feature", MatchTiming.countdownText(untimed, kickoff))
        assertEquals("Locked at 10:00 AM", MatchTiming.lockedAtText(untimed, 330))
    }

    @Test
    fun lockedAtIsLocalKickoffTimeOnceTheMatchHasStarted() {
        // 2027-02-19 10:00 UTC is 03:30 PM in India (UTC+5:30) and 05:00 AM in New York (UTC-5).
        val kickoff = 1_803_031_200_000
        val live = assertNotNull(dto("l", status = "LIVE", kickoffAt = kickoff).toFestMatch())
        assertEquals("Locked at 03:30 PM", MatchTiming.lockedAtText(live, 330))
        assertEquals("Locked at 05:00 AM", MatchTiming.lockedAtText(live, -300))
        assertEquals("12:00 AM", MatchTiming.clockText(0, 0))
        assertEquals("12:30 PM", MatchTiming.clockText(12 * hour + 30 * minute, 0))
        assertNull(MatchTiming.lockedAtText(live.copy(status = MatchStatus.UPCOMING), 330))
    }

    // --- Store: server session vs demo ---

    private class FakeServerRepo(var fixtures: suspend () -> List<FestMatch>) : DemoUrjaRepository() {
        override val servesServerFixtures: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> = fixtures()
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = "athlete-1",
            name = "Athlete",
            email = "athlete@example.test",
            college = "Sample College",
            rollNumber = "R123",
            sportsOfInterest = listOf("Hockey"),
            passCode = "URJA27-TEST",
            profileComplete = true,
        )
    }

    private val serverFixtures = FixtureListDto(
        listOf(dto("sample_live", status = "LIVE", kickoffAt = 1_000), dto("sample_next", kickoffAt = 5_000)),
    ).toFestMatches()

    /** Server loads run on the store's own scope; wait (in real time) for them to settle. */
    private suspend fun UrjaAppStore.awaitMatchesSettled() = withContext(Dispatchers.Default) {
        repeat(500) {
            if (matchesLoad != MatchesLoad.Loading) return@withContext
            delay(10)
        }
        error("Matches never finished loading.")
    }

    private suspend fun serverStore(repo: FakeServerRepo): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = repo).also {
            it.loadInitialData()
            assertTrue(it.matches.isEmpty(), "A server-backed store has no matches before sign-in.")
            assertTrue(it.restoreSession())
            it.awaitMatchesSettled()
        }
    }

    @Test
    fun aSignedInAthleteSeesExactlyTheServerFixtures() = runTest {
        val store = serverStore(FakeServerRepo { serverFixtures })
        assertTrue(store.isServerSession)
        assertEquals(MatchesLoad.Ready, store.matchesLoad)
        assertEquals(listOf("sample_live", "sample_next"), store.matches.map { it.id })
        assertEquals("sample_next", store.nextPredictableMatch?.id)
    }

    @Test
    fun aFailedLoadShowsAnErrorAndNeverDemoMatchesThenRetryRecovers() = runTest {
        var fail = true
        val repo = FakeServerRepo { if (fail) throw IllegalStateException("offline") else serverFixtures }
        val store = serverStore(repo)

        val error = assertIs<MatchesLoad.Error>(store.matchesLoad)
        assertTrue(error.message.isNotBlank())
        assertTrue(store.matches.isEmpty())
        assertNull(store.nextPredictableMatch)

        fail = false
        store.loadMatches()
        assertEquals(MatchesLoad.Ready, store.matchesLoad)
        assertEquals(listOf("sample_live", "sample_next"), store.matches.map { it.id })
    }

    @Test
    fun anEmptyServerListIsEmptyNotDemo() = runTest {
        val store = serverStore(FakeServerRepo { emptyList() })
        assertEquals(MatchesLoad.Ready, store.matchesLoad)
        assertTrue(store.matches.isEmpty())
    }

    @Test
    fun theDemoAccountKeepsDemoMatchesOnAServerBackedStore() = runTest {
        clearCachedProfile()
        try {
            val store = UrjaAppStore(authRepo = FakeServerRepo { error("The demo athlete must not call the server.") })
            store.loadInitialData()
            store.signInWithDemoAccount()
            assertFalse(store.isServerSession)
            assertEquals(MatchesLoad.Ready, store.matchesLoad)
            assertEquals(DemoUrjaRepository().getInitialMatches().map { it.id }, store.matches.map { it.id })
        } finally {
            clearCachedProfile()
        }
    }

    @Test
    fun signingOutClearsTheServerFixtures() = runTest {
        val store = serverStore(FakeServerRepo { serverFixtures })
        store.signOut()
        assertTrue(store.matches.isEmpty())
        assertEquals(MatchesLoad.Idle, store.matchesLoad)
        assertFalse(store.isServerSession)
        clearCachedProfile()
    }

    @Test
    fun demoOnlyMatchActionsDoNothingForAServerSession() = runTest {
        val store = serverStore(FakeServerRepo { serverFixtures })
        val before = store.matches

        store.startUpcomingMatchForDemo("sample_next")
        store.finalizeMatchAndAutoGrade("sample_live")
        store.tickLiveMatches()

        assertEquals(before, store.matches)
        assertEquals(0, store.liveTickCount)
        assertTrue(store.transactions.none { it.id.startsWith("tx_grade_") })
        clearCachedProfile()
    }

    // --- Emulators ---

    @Test
    fun onlyADebugBuildWithAHostUsesTheEmulators() {
        assertNull(FirebaseEmulators.hostFor(isDebugBuild = false, configuredHost = "10.0.2.2"))
        assertNull(FirebaseEmulators.hostFor(isDebugBuild = true, configuredHost = null))
        assertNull(FirebaseEmulators.hostFor(isDebugBuild = true, configuredHost = "  "))
        assertEquals("10.0.2.2", FirebaseEmulators.hostFor(isDebugBuild = true, configuredHost = " 10.0.2.2 "))
    }
}
