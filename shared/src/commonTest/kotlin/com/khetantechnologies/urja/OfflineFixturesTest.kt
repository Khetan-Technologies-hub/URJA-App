package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.CachedFixtures
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.FixtureCache
import com.khetantechnologies.urja.data.TextFixtureCache
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.components.savedFixturesNoteText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A signed-in athlete's fixtures show at once from the device, and stay when offline. */
class OfflineFixturesTest {

    private class MemoryCache : FixtureCache {
        var saved: CachedFixtures? = null
        override fun read(uid: String) = saved?.takeIf { it.uid == uid }
        override fun write(fixtures: CachedFixtures) { saved = fixtures }
    }

    private class ServerRepo(private val uid: String, var answer: suspend () -> List<FestMatch>) : DemoUrjaRepository() {
        override val servesServerFixtures: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> = answer()
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = uid, name = "Athlete", email = "a@example.test", college = "TIET", rollNumber = "R123",
            sportsOfInterest = listOf("Hockey"), passCode = "URJA27-TEST", branch = "CSE", phone = "9876543210",
            profileComplete = true,
        )
    }

    private suspend fun fixtures(): List<FestMatch> = DemoUrjaRepository().getInitialMatches().take(2)

    private suspend fun waitFor(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        repeat(500) {
            if (condition()) return@withContext
            delay(10)
        }
        error("Timed out.")
    }

    private suspend fun launch(repo: ServerRepo, cache: FixtureCache, now: Long = 1_000L): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = repo, fixtureCache = cache, nowMillis = { now }).also {
            it.loadInitialData()
            assertTrue(it.restoreSession())
        }
    }

    @Test
    fun freshFixturesAreSavedThenShownOfflineOnTheNextLaunch() = runTest {
        val cache = MemoryCache()
        val online = launch(ServerRepo("athlete-1") { fixtures() }, cache, now = 5_000L)
        waitFor { online.matchesLoad == MatchesLoad.Ready && online.matches.isNotEmpty() }
        assertNull(online.fixturesSavedAtMillis, "fresh from the server")
        assertEquals(5_000L, cache.saved?.savedAtMillis)
        assertEquals(online.matches.map { it.id }, cache.saved?.matches?.map { it.id })

        // Next launch, no connection: the saved fixtures show, labelled offline, never an error.
        val offline = launch(ServerRepo("athlete-1") { throw IllegalStateException("offline") }, cache)
        waitFor { offline.fixturesOffline }
        assertEquals(MatchesLoad.Ready, offline.matchesLoad)
        assertEquals(cache.saved?.matches?.map { it.id }, offline.matches.map { it.id })
        assertEquals(5_000L, offline.fixturesSavedAtMillis)
    }

    @Test
    fun savedFixturesShowAtOnceWhileTheServerIsAsked() = runTest {
        val cache = MemoryCache().apply { saved = CachedFixtures("athlete-1", 2_000L, fixtures().take(1)) }
        val gate = CompletableDeferred<Unit>()
        val repo = ServerRepo("athlete-1") { gate.await(); fixtures() }
        val store = launch(repo, cache, now = 9_000L)
        // Before the server answers: the saved list, not a spinner.
        assertEquals(MatchesLoad.Ready, store.matchesLoad)
        assertEquals(1, store.matches.size)
        assertEquals(2_000L, store.fixturesSavedAtMillis)
        assertFalse(store.fixturesOffline)

        gate.complete(Unit)
        waitFor { store.fixturesSavedAtMillis == null }
        assertEquals(2, store.matches.size)
        assertEquals(9_000L, cache.saved?.savedAtMillis)
    }

    @Test
    fun anotherAccountNeverSeesTheSavedFixtures() = runTest {
        val cache = MemoryCache().apply { saved = CachedFixtures("someone-else", 2_000L, fixtures()) }
        val store = launch(ServerRepo("athlete-1") { throw IllegalStateException("offline") }, cache)
        waitFor { store.matchesLoad is MatchesLoad.Error }
        assertIs<MatchesLoad.Error>(store.matchesLoad)
        assertTrue(store.matches.isEmpty())
    }

    @Test
    fun theTextCacheRoundTripsAndChecksTheAccount() = runTest {
        var stored: String? = null
        val cache = TextFixtureCache(readText = { stored }, writeText = { stored = it })
        cache.write(CachedFixtures("athlete-1", 3_000L, fixtures()))
        assertEquals(fixtures(), cache.read("athlete-1")?.matches)
        assertNull(cache.read("athlete-2"))
        stored = "not json"
        assertNull(cache.read("athlete-1"), "a damaged cache is ignored")
    }

    @Test
    fun theNoteSaysHowOldTheFixturesAre() {
        // 1_800_000_000_000 is 08:00 AM in UTC+0 (2027-01-15).
        val saved = 1_800_000_000_000L
        val laterThatDay = saved + 6 * HOUR
        assertEquals("Offline · last updated 08:00 AM", savedFixturesNoteText(saved, offline = true, nowMillis = laterThatDay) { 0 })
        assertEquals("Saved fixtures from 08:00 AM · updating…", savedFixturesNoteText(saved, offline = false, nowMillis = laterThatDay) { 0 })
    }

    @Test
    fun aCopyFromAnEarlierDayCarriesItsDate() {
        val saved = 1_800_000_000_000L // 2027-01-15 08:00 UTC
        val twoDaysLater = saved + 2 * 24 * HOUR
        assertEquals(
            "Offline · last updated 15 Jan, 08:00 AM",
            savedFixturesNoteText(saved, offline = true, nowMillis = twoDaysLater) { 0 },
        )
        // The day is the viewer's: 08:00 UTC on the 15th is 01:30 PM on the 15th in IST, and
        // 11 PM IST that night is still the same day, so no date.
        assertEquals(
            "Offline · last updated 01:30 PM",
            savedFixturesNoteText(saved, offline = true, nowMillis = saved + 9 * HOUR + 30 * MINUTE) { 330 },
        )
        // Past midnight IST it is the next day.
        assertEquals(
            "Offline · last updated 15 Jan, 01:30 PM",
            savedFixturesNoteText(saved, offline = true, nowMillis = saved + 11 * HOUR) { 330 },
        )
    }

    @Test
    fun aResumeWhileSavedFixturesShowDoesNotAskTheServerTwice() = runTest {
        val cache = MemoryCache().apply { saved = CachedFixtures("athlete-1", 2_000L, fixtures().take(1)) }
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val repo = ServerRepo("athlete-1") { calls++; gate.await(); fixtures() }
        val store = launch(repo, cache, now = 9_000L)
        waitFor { calls == 1 }
        // App resume (or a pull) while the first load is still waiting on the server.
        store.refreshMatchesNow()
        assertEquals(1, calls, "a second getMatches would discard the first answer")

        gate.complete(Unit)
        waitFor { store.fixturesSavedAtMillis == null }
        assertEquals(2, store.matches.size)
        // Once fresh, a resume refreshes as before.
        store.refreshMatchesNow()
        assertEquals(2, calls)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
