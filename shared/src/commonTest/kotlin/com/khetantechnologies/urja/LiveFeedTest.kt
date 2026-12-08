package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.FixtureDto
import com.khetantechnologies.urja.data.FixtureListDto
import com.khetantechnologies.urja.data.LiveFeedSnapshot
import com.khetantechnologies.urja.data.LiveFeedUpdate
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.mergeLiveFeed
import com.khetantechnologies.urja.data.toFestMatches
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.offlineNoteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** #94: live scores from `liveMatchFeed`, quiet refreshes, and the offline note. */
class LiveFeedTest {

    @AfterTest
    fun cleanUp() = clearCachedProfile()

    private fun dto(id: String, status: String, officialWinner: String? = null) = FixtureDto(
        id = id,
        sport = "Football",
        stage = "League (Sample)",
        dayNumber = 1,
        dayLabel = "Day 1 · 19 Feb",
        startTimeLabel = "10:00 AM IST",
        countdownLabel = "Upcoming",
        clockOrDetail = "Ground B",
        venueId = "v_track",
        venueName = "Main Ground",
        teamA = "Sample College A",
        teamAShort = "SCA",
        teamB = "Sample College B",
        teamBShort = "SCB",
        scoreA = "0",
        scoreB = "0",
        status = status,
        isStreamed = false,
        streamChannel = "",
        streamViewers = 0,
        officialWinner = officialWinner,
    )

    private fun fixtures(vararg pairs: Pair<String, String>): List<FestMatch> =
        FixtureListDto(pairs.map { (id, status) -> dto(id, status) }).toFestMatches()

    private fun update(
        id: String,
        status: MatchStatus,
        a: String,
        b: String,
        clock: String? = null,
        at: Long? = null,
    ) = LiveFeedUpdate(id, status, a, b, clock, at)

    // --- Merge ---

    @Test
    fun feedUpdatesSetStatusScoresAndClockAndIgnoreUnknownMatches() {
        val matches = fixtures("m1" to "UPCOMING", "m2" to "LIVE")
        val merged = mergeLiveFeed(
            matches,
            listOf(
                update("m1", MatchStatus.LIVE, "1", "0", clock = "12'"),
                update("m2", MatchStatus.LIVE, "2", "2"),
                update("unknown", MatchStatus.LIVE, "9", "9"),
            ),
        )
        assertEquals(listOf("m1", "m2"), merged.map { it.id })
        assertEquals(MatchStatus.LIVE, merged[0].status)
        assertEquals("1" to "0", merged[0].scoreA to merged[0].scoreB)
        assertEquals("12'", merged[0].clockOrDetail)
        // No clock in the feed keeps the fixture's own text.
        assertEquals("Ground B", merged[1].clockOrDetail)
        assertEquals("2" to "2", merged[1].scoreA to merged[1].scoreB)
    }

    @Test
    fun aFeedThatChangesNothingKeepsTheSameList() {
        val matches = fixtures("m1" to "LIVE")
        assertSame(matches, mergeLiveFeed(matches, emptyList()))
        assertSame(matches, mergeLiveFeed(matches, listOf(update("m1", MatchStatus.LIVE, "0", "0"))))
    }

    // --- Store ---

    private class FakeServerRepo(var fixtures: () -> List<FestMatch>) : DemoUrjaRepository() {
        val feed = MutableSharedFlow<LiveFeedSnapshot>(replay = 1)
        var fetches = 0
        var listeners = 0
        var failFeed = false

        override val servesServerFixtures: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> {
            fetches++
            return fixtures()
        }
        override fun liveFeed(): Flow<LiveFeedSnapshot> =
            if (failFeed) {
                kotlinx.coroutines.flow.flow { error("permission denied") }
            } else {
                feed.onStart { listeners++ }.onCompletion { listeners-- }
            }
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = "athlete-1",
            name = "Athlete",
            email = "athlete@example.test",
            college = "Sample College",
            rollNumber = "R123",
            sportsOfInterest = listOf("Football"),
            passCode = "URJA27-TEST",
            profileComplete = true,
        )
    }

    /** The store works on its own background scope; wait (in real time) for [condition]. */
    private suspend fun eventually(message: String, condition: () -> Boolean) = withContext(Dispatchers.Default) {
        repeat(500) {
            if (condition()) return@withContext
            delay(10)
        }
        error(message)
    }

    private suspend fun serverStore(repo: FakeServerRepo): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = repo).also { store ->
            store.loadInitialData()
            assertTrue(store.restoreSession())
            eventually("Fixtures never loaded.") { store.matchesLoad == MatchesLoad.Ready }
        }
    }

    private fun UrjaAppStore.match(id: String) = matches.first { it.id == id }

    @Test
    fun aPublishedScoreAndEachStatusChangeAppearWithoutReloading() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "UPCOMING") }
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }

        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "0", "0", at = 1_000)), fromCache = false))
        eventually("UPCOMING → LIVE never showed.") { store.match("m1").status == MatchStatus.LIVE }

        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "2", "1", clock = "2nd Half 35:10", at = 2_000)), fromCache = false))
        eventually("The score never showed.") { store.match("m1").scoreA == "2" }
        assertEquals("2nd Half 35:10", store.match("m1").clockOrDetail)
        assertEquals(2_000, store.lastFeedUpdateMillis)
        assertFalse(store.liveFeedFromCache)
        // Only the first load fetched fixtures; the scores came from the feed.
        assertEquals(1, repo.fetches)
        store.stopLiveFeed()
    }

    @Test
    fun aFinishedMatchFetchesItsOfficialResultOnce() = runTest {
        var finished = false
        val repo = FakeServerRepo {
            if (finished) FixtureListDto(listOf(dto("m1", "COMPLETED", officialWinner = "Sample College A"))).toFestMatches()
            else fixtures("m1" to "LIVE")
        }
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }

        finished = true
        val done = LiveFeedSnapshot(listOf(update("m1", MatchStatus.COMPLETED, "3", "1", at = 5_000)), fromCache = false)
        repo.feed.emit(done)
        eventually("LIVE → COMPLETED never showed.") { store.match("m1").status == MatchStatus.COMPLETED }
        eventually("The official result was never fetched.") { store.match("m1").officialWinner == "Sample College A" }
        // The feed's final score is kept over the fixture's own.
        assertEquals("3" to "1", store.match("m1").scoreA to store.match("m1").scoreB)
        assertEquals(2, repo.fetches)

        // The same document again (e.g. a metadata change) doesn't fetch again.
        repo.feed.emit(done.copy(fromCache = true))
        repo.feed.emit(done)
        delay(100)
        assertEquals(2, repo.fetches)
        store.stopLiveFeed()
    }

    @Test
    fun theListenerRunsOnlyWhileAScoreScreenIsVisible() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "LIVE") }
        val store = serverStore(repo)
        assertFalse(store.isLiveFeedListening, "Nothing listens before a score screen opens.")

        // Live → Match Detail: both count, and one listener serves them.
        store.startLiveFeed()
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }
        store.stopLiveFeed()
        delay(50)
        assertTrue(store.isLiveFeedListening)
        assertEquals(1, repo.listeners)

        // The last score screen leaves.
        store.stopLiveFeed()
        eventually("The listener never stopped.") { repo.listeners == 0 }
        assertFalse(store.isLiveFeedListening)

        // An extra stop can't push the count below zero and block the next start.
        store.stopLiveFeed()
        store.startLiveFeed()
        eventually("The feed never restarted.") { repo.listeners == 1 }
        store.stopLiveFeed()
    }

    @Test
    fun signingOutStopsTheListenerAndClearsTheFeed() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "LIVE") }
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }
        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "1", "0", at = 7_000)), fromCache = true))
        eventually("The offline flag never set.") { store.liveFeedFromCache }

        store.signOut()
        eventually("The listener never stopped.") { repo.listeners == 0 }
        assertFalse(store.liveFeedFromCache)
        assertNull(store.lastFeedUpdateMillis)
    }

    @Test
    fun theDemoAthleteNeverListens() = runTest {
        clearCachedProfile()
        val repo = FakeServerRepo { error("The demo athlete must not call the server.") }
        val store = UrjaAppStore(authRepo = repo)
        store.loadInitialData()
        store.signInWithDemoAccount()
        store.startLiveFeed()
        store.refreshMatches(userInitiated = true)
        delay(100)
        assertEquals(0, repo.listeners)
        assertFalse(store.isLiveFeedListening)
        assertEquals(0, repo.fetches)
        store.stopLiveFeed()
    }

    @Test
    fun offlineKeepsTheLastScoresAndSaysWhenTheyWereUpdated() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "LIVE") }
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }

        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "1", "0", at = 9_000)), fromCache = false))
        eventually("The score never showed.") { store.match("m1").scoreA == "1" }
        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "1", "0", at = 9_000)), fromCache = true))
        eventually("The offline flag never set.") { store.liveFeedFromCache }
        assertEquals("1", store.match("m1").scoreA)
        assertEquals(9_000, store.lastFeedUpdateMillis)

        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "1", "0", at = 9_000)), fromCache = false))
        eventually("Back online never cleared the flag.") { !store.liveFeedFromCache }
        store.stopLiveFeed()
    }

    @Test
    fun aFailedListenerShowsScoresAsStaleAndARefreshRestartsIt() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "LIVE") }
        repo.failFeed = true
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("A failed listener should mark scores stale.") { store.liveFeedFromCache }

        repo.failFeed = false
        store.refreshMatches()
        eventually("The refresh never restarted the feed.") { repo.listeners == 1 }
        store.stopLiveFeed()
    }

    @Test
    fun aQuietRefreshPicksUpNewFixturesAndKeepsTheOldOnesOnFailure() = runTest {
        var list = fixtures("m1" to "UPCOMING")
        var fail = false
        val repo = FakeServerRepo { if (fail) throw IllegalStateException("offline") else list }
        val store = serverStore(repo)

        list = fixtures("m1" to "UPCOMING", "m2" to "UPCOMING")
        store.refreshMatchesNow()
        assertEquals(listOf("m1", "m2"), store.matches.map { it.id })
        assertEquals(MatchesLoad.Ready, store.matchesLoad)
        assertFalse(store.isRefreshing)

        fail = true
        store.refreshMatchesNow(userInitiated = true)
        assertEquals(listOf("m1", "m2"), store.matches.map { it.id }, "A failed refresh keeps what's on screen.")
        assertEquals(MatchesLoad.Ready, store.matchesLoad, "A failed refresh is not the full-screen error.")
        assertFalse(store.isRefreshing)
        assertTrue(store.feedbackMessage.orEmpty().startsWith("Couldn't refresh"))
    }

    @Test
    fun aRefreshDoesNotUndoANewerLiveScore() = runTest {
        val repo = FakeServerRepo { fixtures("m1" to "LIVE") }
        val store = serverStore(repo)
        store.startLiveFeed()
        eventually("The feed never started.") { repo.listeners == 1 }
        repo.feed.emit(LiveFeedSnapshot(listOf(update("m1", MatchStatus.LIVE, "4", "2", at = 1_000)), fromCache = false))
        eventually("The score never showed.") { store.match("m1").scoreA == "4" }

        // The fixtures answer still says 0–0 (fetched before the score was published).
        store.refreshMatchesNow()
        assertEquals("4" to "2", store.match("m1").scoreA to store.match("m1").scoreB)
        store.stopLiveFeed()
    }

    // --- Offline note ---

    @Test
    fun theOfflineNoteGivesTheLastUpdateTimeOrSaysScoresMayBeStale() {
        // 2027-02-19 10:00 UTC is 03:30 PM in India.
        assertEquals("Offline · last updated 03:30 PM", offlineNoteText(1_803_031_200_000) { 330 })
        assertEquals("Offline · scores may be out of date", offlineNoteText(null))
    }
}
