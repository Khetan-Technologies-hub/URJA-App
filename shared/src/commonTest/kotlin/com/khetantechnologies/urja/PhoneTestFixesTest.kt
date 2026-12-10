package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.SessionCheck
import com.khetantechnologies.urja.data.checkSession
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.state.defaultEraForDay
import com.khetantechnologies.urja.ui.content.FestShowcase
import com.khetantechnologies.urja.ui.content.crowdSplit
import com.khetantechnologies.urja.ui.content.eraMatchCount
import com.khetantechnologies.urja.ui.content.passportStamps
import com.khetantechnologies.urja.ui.content.showsSampleShowcase
import com.khetantechnologies.urja.ui.content.ticketStubs
import com.khetantechnologies.urja.ui.content.viewersLabel
import com.khetantechnologies.urja.ui.theme.eraSummary
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fixes from the phone test: launch with a refused sign-in, and no sample data for Firebase athletes. */
class PhoneTestFixesTest {

    @Test
    fun aRefusedSavedSignInEndsTheSessionInsteadOfHanging() = runTest {
        assertEquals(SessionCheck.VALID, checkSession(1_000, refresh = {}))
        // INVALID_REFRESH_TOKEN arrives as a plain FirebaseException with the code in its message.
        assertEquals(
            SessionCheck.INVALID,
            checkSession(1_000, refresh = { throw IllegalStateException("An internal error has occurred. [ INVALID_REFRESH_TOKEN ]") }),
        )
        assertEquals(SessionCheck.INVALID, checkSession(1_000, refresh = { throw RuntimeException("wrapped", IllegalStateException("USER_DISABLED")) }))
        // A refresh that never answers no longer blocks launch.
        assertEquals(SessionCheck.OFFLINE, checkSession(1_000, refresh = { awaitCancellation() }))
    }

    @Test
    fun beingOfflineNeverSignsTheAthleteOut() = runTest {
        // Seen on the phone: with no route to the server, launch signed the athlete out.
        for (error in listOf(
            IllegalStateException("java.net.ConnectException: failed to connect to /127.0.0.1 (port 9099): ECONNREFUSED"),
            IllegalStateException("A network error (such as timeout, interrupted connection or unreachable host) has occurred."),
            IllegalStateException("An internal error has occurred."),
        )) {
            assertEquals(SessionCheck.OFFLINE, checkSession(1_000, refresh = { throw error }), error.message)
        }
    }

    private class ServerRepo : DemoUrjaRepository() {
        override val servesServerFixtures: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> = emptyList()
        override suspend fun restoreSession(): UserProfile = UserProfile(
            id = "athlete-1", name = "Athlete", email = "a@example.test", college = "TIET", rollNumber = "R123",
            sportsOfInterest = listOf("Hockey"), passCode = "URJA27-TEST", branch = "CSE", phone = "9876543210",
            profileComplete = true,
        )
    }

    @Test
    fun aFirebaseAthleteSeesNoSampleStampsTicketsOrCrowdSplit() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore(authRepo = ServerRepo())
        store.loadInitialData()
        assertTrue(store.restoreSession())
        assertFalse(store.showsSampleShowcase)
        assertEquals(4, store.passportStamps().size)
        assertTrue(store.passportStamps().none { it.verified }, "a new account has no verified stamps")
        assertEquals("Check in at an AADI match to stamp it.", store.passportStamps().first().lockedHint)
        assertEquals("Check in at a VIRASAT match to stamp it.", store.passportStamps()[1].lockedHint)
        assertTrue(store.ticketStubs().isEmpty())
        assertNull(store.crowdSplit())
    }

    @Test
    fun theDemoAthleteKeepsTheSampleShowcase() = runTest {
        val store = UrjaAppStore()
        store.loadInitialData()
        assertTrue(store.showsSampleShowcase)
        assertEquals(FestShowcase.stamps, store.passportStamps())
        assertEquals(FestShowcase.ticketStubs, store.ticketStubs())
        assertEquals(64 to 36, store.crowdSplit())
    }

    @Test
    fun eraCountsAndViewersComeFromTheFixtures() = runTest {
        val demo = DemoUrjaRepository().getInitialMatches()
        val day1 = demo.first().copy(dayNumber = 1)
        val matches = listOf(day1, day1.copy(id = "x"), day1.copy(id = "y", dayNumber = 2))
        assertEquals(2, eraMatchCount(matches, UrjaEra.AADI, ::defaultEraForDay))
        assertEquals("The Origin • 2 Matches", eraSummary(UrjaEra.AADI, 2))
        assertEquals("The Future • 1 Match", eraSummary(UrjaEra.VIJAY, 1))
        assertEquals("1.2K", viewersLabel(day1.copy(streamViewers = 1_240)))
        assertEquals("2K", viewersLabel(day1.copy(streamViewers = 2_000)))
        assertEquals("940", viewersLabel(day1.copy(streamViewers = 940)))
        assertNull(viewersLabel(day1.copy(streamViewers = 0)), "no invented viewer count")
    }
}
