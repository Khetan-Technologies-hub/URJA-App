package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.BoardRowDto
import com.khetantechnologies.urja.data.CollegeRowDto
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.LeaderboardsDto
import com.khetantechnologies.urja.data.LedgerEntryDto
import com.khetantechnologies.urja.data.MyRankDto
import com.khetantechnologies.urja.data.PointLedgerDto
import com.khetantechnologies.urja.data.PointsConfigDto
import com.khetantechnologies.urja.data.RankDto
import com.khetantechnologies.urja.data.RewardTierDto
import com.khetantechnologies.urja.data.UserState
import com.khetantechnologies.urja.data.UserStateRepository
import com.khetantechnologies.urja.data.CachedPoints
import com.khetantechnologies.urja.data.PointsCache
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.CheckInPhase
import com.khetantechnologies.urja.data.CheckInRepository
import com.khetantechnologies.urja.data.CheckInSnapshot
import com.khetantechnologies.urja.location.DeviceLocation
import com.khetantechnologies.urja.location.LocationFix
import com.khetantechnologies.urja.location.LocationPermission
import com.khetantechnologies.urja.state.CheckInAction
import kotlinx.coroutines.CompletableDeferred
import com.khetantechnologies.urja.data.istLedgerLabel
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Points from the server (#102): ledger, leaderboards, config, and no client credits. */
class ServerPointsTest {
    private open class ServerRepo : DemoUrjaRepository() {
        var entries = listOf(
            LedgerEntryDto("welcome", "BONUS", 100, "Welcome to URJA 2027", createdAt = "2027-02-18T12:30:00.000Z"),
        )
        var welcomeCalls = 0
        override val servesServerFixtures: Boolean get() = true
        override val servesServerPoints: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> = emptyList()
        override suspend fun awardWelcomeBonus() { welcomeCalls++ }
        override suspend fun getMyPointLedger() = PointLedgerDto(availablePoints = entries.sumOf { it.pointsDelta }, entries = entries)
        override suspend fun getLeaderboards() = LeaderboardsDto(
            individual = listOf(
                BoardRowDto(1, "Asha", "TIET", "col_tiet", 550, 1, 1),
                BoardRowDto(2, "Athlete", "TIET", "col_tiet", 150, 1, 2),
            ),
            colleges = listOf(CollegeRowDto(1, "col_tiet", "TIET", 700, 2)),
            me = MyRankDto(2, 150, "Athlete"),
        )
        override suspend fun getPointsConfig() = PointsConfigDto(
            winnerPoints = 120,
            rewardTiers = listOf(RewardTierDto(250, "Pin pack"), RewardTierDto(800, "Jersey")),
            ranks = listOf(RankDto("Rookie", 0), RankDto("Pro", 300)),
        )
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = "athlete-1", name = "Athlete", email = "a@example.test", college = "TIET", rollNumber = "R123",
            sportsOfInterest = listOf("Hockey"), passCode = "URJA27-TEST", branch = "CSE", phone = "9876543210",
            profileComplete = true,
        )
    }

    private suspend fun waitFor(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        repeat(500) {
            if (condition()) return@withContext
            delay(10)
        }
        error("Timed out.")
    }

    private suspend fun signedIn(repo: ServerRepo): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = repo).also {
            it.loadInitialData()
            assertTrue(it.restoreSession())
            waitFor { it.serverBoards != null }
        }
    }

    @Test
    fun balanceLedgerAndRanksComeFromTheServer() = runTest {
        val repo = ServerRepo()
        val store = signedIn(repo)
        assertTrue(store.usesServerPoints)
        assertTrue(store.pointsReady, "ready once the ledger arrived")
        assertEquals(1, repo.welcomeCalls)
        assertEquals(listOf("welcome"), store.transactions.map { it.id }, "no seeded transactions")
        assertEquals(100, store.pointsBalance)
        assertEquals("18 Feb · 06:00 PM", store.transactions.single().timestampLabel, "createdAt in IST")

        assertEquals(listOf("Asha", "Athlete"), store.individualLeaderboard.map { it.name })
        assertTrue(store.individualLeaderboard[1].isCurrentUser)
        assertEquals(2, store.currentUserRank)
        assertEquals(listOf("TIET" to 700), store.collegeStandings.map { it.college to it.totalPoints })

        assertEquals("Pin pack", store.nextRewardTierLabel)
        assertEquals("Rookie", store.rankName)
        assertEquals("Pro", store.nextRank?.name)
        assertEquals("+120 🪙", store.waysToEarn.first { it.second == "Correct Prediction" }.first)
        assertFalse(store.waysToEarn.any { "QR" in it.second }, "no unimplemented ways to earn")

        // A grading on the server appears after a refresh.
        repo.entries = listOf(LedgerEntryDto("prediction_m1", "PREDICTION", 250, "Prediction · A vs B", createdAt = "2027-02-19T11:00:00.000Z")) + repo.entries
        waitFor { store.matchesLoad !is com.khetantechnologies.urja.state.MatchesLoad.Loading }
        store.refreshMatchesNow(userInitiated = true)
        waitFor { store.pointsBalance == 350 }
        assertEquals(PointSource.PREDICTION, store.transactions.first().source)
    }

    /** Device state answers "nothing saved" only after the server ledger has loaded. */
    private class LateEmptyUserState : ServerRepo(), UserStateRepository {
        val ledgerLoaded = CompletableDeferred<Unit>()
        // getPointsConfig is the last points call before the store applies the ledger.
        override suspend fun getPointsConfig() = super.getPointsConfig().also { ledgerLoaded.complete(Unit) }
        override suspend fun loadUserState(userId: String): UserState? {
            ledgerLoaded.await()
            // Let the store apply the server ledger first, as happened on the phone.
            withContext(Dispatchers.Default) { delay(150) }
            return null
        }
        override suspend fun saveUserState(userId: String, state: UserState) {}
    }

    @Test
    fun anEmptyDeviceStateNeverWipesTheServerLedger() = runTest {
        clearCachedProfile()
        val repo = LateEmptyUserState()
        val store = UrjaAppStore(authRepo = repo)
        store.loadInitialData()
        assertTrue(store.restoreSession())
        waitFor { repo.ledgerLoaded.isCompleted && store.serverBoards != null }
        withContext(Dispatchers.Default) { delay(500) }
        assertEquals(100, store.pointsBalance, "the welcome credit from the server survives")
    }

    private class MemoryPointsCache : PointsCache {
        var saved: CachedPoints? = null
        override fun read(uid: String) = saved?.takeIf { it.uid == uid }
        override fun write(points: CachedPoints) { saved = points }
    }

    @Test
    fun theBalanceIsSavedShownAtOnceAndKeptOffline() = runTest {
        clearCachedProfile()
        val cache = MemoryPointsCache()
        val online = UrjaAppStore(authRepo = ServerRepo(), pointsCache = cache)
        online.loadInitialData()
        assertTrue(online.restoreSession())
        waitFor { online.serverBoards != null && cache.saved != null }
        assertEquals(100, cache.saved?.ledger?.entries?.sumOf { it.pointsDelta })

        // Next launch, server unreachable: the saved balance shows at once and stays, offline.
        clearCachedProfile()
        val offlineRepo = object : ServerRepo() {
            override suspend fun getMyPointLedger(): PointLedgerDto = throw IllegalStateException("offline")
            override suspend fun getLeaderboards(): LeaderboardsDto = throw IllegalStateException("offline")
            override suspend fun getPointsConfig(): PointsConfigDto = throw IllegalStateException("offline")
        }
        val offline = UrjaAppStore(authRepo = offlineRepo, pointsCache = cache)
        offline.loadInitialData()
        assertTrue(offline.restoreSession())
        assertTrue(offline.pointsReady, "no … while a saved balance exists")
        assertEquals(100, offline.pointsBalance)
        waitFor { offline.pointsOffline }
        assertEquals(100, offline.pointsBalance)
        assertEquals("Asha", offline.individualLeaderboard.first().name, "saved boards too")
    }

    @Test
    fun anotherAccountNeverSeesTheSavedBalance() = runTest {
        clearCachedProfile()
        val cache = MemoryPointsCache().apply {
            saved = CachedPoints("someone-else", 1L, PointLedgerDto(availablePoints = 999, entries = listOf(LedgerEntryDto("x", "BONUS", 999, "x"))))
        }
        val gate = CompletableDeferred<Unit>()
        val store = UrjaAppStore(authRepo = object : ServerRepo() {
            override suspend fun getMyPointLedger(): PointLedgerDto { gate.await(); return super.getMyPointLedger() }
        }, pointsCache = cache)
        store.loadInitialData()
        assertTrue(store.restoreSession())
        assertFalse(store.pointsReady, "nothing saved for this account: … until the server answers")
        gate.complete(Unit)
        waitFor { store.pointsReady }
        assertEquals(100, store.pointsBalance)
    }

    @Test
    fun noClientPathAddsPointsForAFirebaseAthlete() = runTest {
        val store = signedIn(ServerRepo())
        val before = store.transactions
        store.events.firstOrNull()?.let { event ->
            store.registerTeamForEvent(event.id, "Team Test", "9876543210", List(event.minTeamSize) { "Player $it" })
        }
        assertTrue(store.redeemGoodie(store.goodies.first().id).isFailure)
        val cheers = store.crowdCheerTeamA
        store.cheerLiveTeamA()
        assertEquals(cheers, store.crowdCheerTeamA)
        assertEquals(before, store.transactions)
    }

    @Test
    fun aFailedFirstLoadSaysSoAndRetryRecovers() = runTest {
        clearCachedProfile()
        var online = false
        val store = UrjaAppStore(authRepo = object : ServerRepo() {
            override suspend fun getMyPointLedger(): PointLedgerDto =
                if (online) super.getMyPointLedger() else throw IllegalStateException("offline")
        })
        store.loadInitialData()
        assertTrue(store.restoreSession())
        waitFor { store.pointsLoadFailed }
        assertFalse(store.pointsReady, "no saved copy: no balance to show")
        assertFalse(store.pointsOffline, "nothing saved, so no 'last updated' note")

        online = true
        store.retryServerPoints()
        waitFor { store.pointsReady }
        assertFalse(store.pointsLoadFailed)
        assertEquals(100, store.pointsBalance)
    }

    /** The server credits a check-in under `checkin_{matchId}`, as #85/#101 do. */
    private class CheckInServer : ServerRepo(), CheckInRepository {
        override suspend fun checkInStatus(matchId: String) = CheckInSnapshot(CheckInPhase.PENDING, 20, 150)
        override suspend fun startCheckIn(matchId: String, fix: LocationFix) = checkInStatus(matchId)
        override suspend fun claimCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot {
            entries = listOf(
                LedgerEntryDto("checkin_$matchId", "ATTENDANCE", 175, "Venue check-in · Hockey", createdAt = "2027-02-19T05:00:00.000Z"),
            ) + entries
            return CheckInSnapshot(CheckInPhase.VERIFIED, 20, 150, pointsAwarded = 175)
        }
    }

    private object GrantedLocation : DeviceLocation {
        override suspend fun permissionState() = LocationPermission.GRANTED
        override suspend fun requestPermission() = LocationPermission.GRANTED
        override suspend fun currentFix(timeoutMillis: Long) =
            LocationFix(30.34, 76.39, accuracyMeters = 12.0, takenAtMillis = 1_000, isMock = false)
        override fun openSettings() = Unit
    }

    @Test
    fun aVerifiedCheckInReloadsTheServerLedger() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore(authRepo = CheckInServer(), deviceLocation = GrantedLocation)
        store.loadInitialData()
        assertTrue(store.restoreSession())
        waitFor { store.pointsReady && store.serverBoards != null }

        store.checkInStepNow("m1", CheckInAction.CLAIM)
        assertEquals("Check-in verified! +175 pts added.", store.feedbackMessage, "the server's amount")
        // The server's own entry replaces the bridging one: its IST time, counted once.
        waitFor { store.transactions.firstOrNull()?.timestampLabel == "19 Feb · 10:30 AM" }
        assertEquals(1, store.transactions.count { it.id == "checkin_m1" })
        assertEquals(275, store.pointsBalance)
    }

    @Test
    fun theDemoAccountKeepsItsDemoLedgerAndBoard() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        assertFalse(store.usesServerPoints)
        assertTrue(store.pointsReady, "the demo ledger is always ready")
        assertTrue(store.transactions.size > 1, "demo seed ledger")
        assertTrue(store.individualLeaderboard.size > 1, "demo seed board")
        assertEquals(store.transactions.sumOf { it.pointsDelta }, store.pointsBalance)
        assertEquals("", istLedgerLabel(null))
    }
}
