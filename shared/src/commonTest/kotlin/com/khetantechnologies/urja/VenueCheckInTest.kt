package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.CheckInError
import com.khetantechnologies.urja.data.CheckInException
import com.khetantechnologies.urja.data.CheckInPhase
import com.khetantechnologies.urja.data.CheckInRepository
import com.khetantechnologies.urja.data.CheckInSnapshot
import com.khetantechnologies.urja.data.CheckInStateDto
import com.khetantechnologies.urja.data.CheckInStrings
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.checkInErrorFrom
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.toSnapshot
import com.khetantechnologies.urja.location.DeviceLocation
import com.khetantechnologies.urja.location.LocationFix
import com.khetantechnologies.urja.location.LocationPermission
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.CheckInAction
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #86: the check-in screen's states come from the server; the app never credits on its own. */
class VenueCheckInTest {
    private val fix = LocationFix(30.34, 76.39, accuracyMeters = 12.0, takenAtMillis = 1_000, isMock = false)

    private class FakeLocation(
        var permission: LocationPermission = LocationPermission.NOT_DETERMINED,
        var answer: LocationPermission = LocationPermission.GRANTED,
        var fix: LocationFix? = null,
    ) : DeviceLocation {
        var prompts = 0
        /** Runs while the platform prompt is up, as the app resuming behind it would. */
        var whilePrompting: (suspend () -> Unit)? = null
        override suspend fun permissionState() = permission
        override suspend fun requestPermission(): LocationPermission {
            prompts++
            whilePrompting?.invoke()
            permission = answer
            return answer
        }
        override suspend fun currentFix(timeoutMillis: Long) = fix
        override fun openSettings() = Unit
    }

    /** A server-backed athlete with an in-memory `getVenueCheckIn` / start / claim. */
    private class FakeServer : DemoUrjaRepository(), CheckInRepository {
        var state = CheckInSnapshot(CheckInPhase.AVAILABLE, minStayMinutes = 20, radiusMeters = 150)
        var refuseNext: CheckInError? = null
        /** When set, `getVenueCheckIn` reads its answer, then waits for this before replying. */
        var holdStatus: CompletableDeferred<Unit>? = null
        val calls = mutableListOf<String>()

        override val servesServerFixtures: Boolean get() = true
        override suspend fun restoreSession() = UserProfile(
            id = "athlete-1", name = "Athlete", email = "a@example.test", college = "Sample College",
            rollNumber = "R1", sportsOfInterest = listOf("Hockey"), passCode = "P", profileComplete = true,
        )

        private fun refusal() = refuseNext?.let { refuseNext = null; throw CheckInException(it) }

        override suspend fun checkInStatus(matchId: String): CheckInSnapshot {
            calls += "status"
            val answer = state
            holdStatus?.await()
            return answer
        }

        override suspend fun startCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot {
            calls += "start"
            refusal()
            state = CheckInSnapshot(CheckInPhase.PENDING, 20, 150, startedAtMillis = 1_000, claimableAtMillis = 1_201_000)
            return state
        }

        override suspend fun claimCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot {
            calls += "claim"
            refusal()
            state = state.copy(phase = CheckInPhase.VERIFIED, pointsAwarded = 150)
            return state
        }
    }

    private suspend fun signedIn(server: FakeServer, location: FakeLocation): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = server, deviceLocation = location).also { store ->
            store.loadInitialData()
            assertTrue(store.restoreSession())
            withContext(Dispatchers.Default) {
                repeat(500) {
                    if (store.matchesLoad != MatchesLoad.Loading) return@withContext
                    delay(10)
                }
            }
        }
    }

    private suspend fun UrjaAppStore.liveMatchId(): String = matches.first { it.status == MatchStatus.LIVE }.id

    @Test
    fun availableStartPendingClaimVerifiedWithOneLedgerEntry() = runTest {
        val server = FakeServer()
        val location = FakeLocation(fix = fix)
        val store = signedIn(server, location)
        val id = store.liveMatchId()

        store.refreshCheckInNow(id)
        assertEquals(CheckInPhase.AVAILABLE, store.checkInState(id).snapshot?.phase)
        assertEquals(20, store.checkInState(id).snapshot?.minStayMinutes)

        store.checkInStepNow(id, CheckInAction.START)
        assertEquals(1, location.prompts, "The first Start shows the platform prompt.")
        val pending = assertIs<CheckInSnapshot>(store.checkInState(id).snapshot)
        assertEquals(CheckInPhase.PENDING, pending.phase)
        assertEquals(1_201_000, pending.claimableAtMillis)
        val balanceBefore = store.pointsBalance
        assertTrue(store.transactions.none { it.id == "checkin_$id" }, "Nothing is credited before the server verifies.")

        store.checkInStepNow(id, CheckInAction.CLAIM)
        assertEquals(CheckInPhase.VERIFIED, store.checkInState(id).snapshot?.phase)
        val entries = store.transactions.filter { it.id == "checkin_$id" }
        assertEquals(1, entries.size)
        assertEquals(PointSource.ATTENDANCE, entries.single().source)
        assertEquals(150, entries.single().pointsDelta)
        assertEquals(balanceBefore + 150, store.pointsBalance)

        // Reopening the screen (or a restart) reads VERIFIED again; the entry isn't duplicated.
        store.refreshCheckInNow(id)
        store.refreshCheckInNow(id)
        assertEquals(1, store.transactions.count { it.id == "checkin_$id" })
        assertEquals(listOf("status", "start", "claim", "status", "status"), server.calls)
        assertEquals(1, location.prompts, "Permission is asked only once.")
    }

    @Test
    fun deniedPermissionShowsSettingsAndSendsNothing() = runTest {
        val server = FakeServer()
        val location = FakeLocation(answer = LocationPermission.DENIED, fix = fix)
        val store = signedIn(server, location)
        val id = store.liveMatchId()

        store.checkInStepNow(id, CheckInAction.START)
        assertEquals(CheckInError.PermissionDenied, store.checkInState(id).error)
        assertNull(store.checkInState(id).busy)
        assertTrue("start" !in server.calls)
        assertEquals(CheckInStrings.PERMISSION_DENIED, CheckInStrings.message(CheckInError.PermissionDenied))

        // A permanently denied permission isn't prompted again: only Settings can change it.
        store.checkInStepNow(id, CheckInAction.START)
        assertEquals(1, location.prompts)
    }

    @Test
    fun resumingBehindThePermissionPromptKeepsStartBusy() = runTest {
        val server = FakeServer()
        val location = FakeLocation(fix = fix)
        val store = signedIn(server, location)
        val id = store.liveMatchId()
        store.refreshCheckInNow(id)

        // The system prompt pauses the app; closing it resumes the app, and the screen re-reads.
        var busyAfterResume: CheckInAction? = null
        location.whilePrompting = {
            store.refreshCheckInNow(id)
            busyAfterResume = store.checkInState(id).busy
        }
        store.checkInStepNow(id, CheckInAction.START)

        assertEquals(CheckInAction.START, busyAfterResume, "Start stays busy (and disabled) until its own answer.")
        assertEquals(CheckInPhase.PENDING, store.checkInState(id).snapshot?.phase)
        assertNull(store.checkInState(id).busy)
    }

    @Test
    fun aStatusReadThatAnswersAfterAStepDoesNotUndoIt() = runTest {
        val server = FakeServer()
        val store = signedIn(server, FakeLocation(permission = LocationPermission.GRANTED, fix = fix))
        val id = store.liveMatchId()
        store.refreshCheckInNow(id)

        // A resume read goes out while the server still says AVAILABLE, and answers late.
        val gate = CompletableDeferred<Unit>()
        server.holdStatus = gate
        val lateRead = launch { store.refreshCheckInNow(id) }
        runCurrent()
        server.holdStatus = null

        store.checkInStepNow(id, CheckInAction.START)
        assertEquals(CheckInPhase.PENDING, store.checkInState(id).snapshot?.phase)

        gate.complete(Unit)
        lateRead.join()
        assertEquals(CheckInPhase.PENDING, store.checkInState(id).snapshot?.phase, "The stale AVAILABLE is dropped.")
        assertEquals(false, store.checkInState(id).loading)
    }

    @Test
    fun noFixIsLocationUnavailableWithRetry() = runTest {
        val server = FakeServer()
        val store = signedIn(server, FakeLocation(permission = LocationPermission.GRANTED, fix = null))
        val id = store.liveMatchId()
        store.checkInStepNow(id, CheckInAction.START)
        assertEquals(CheckInError.LocationUnavailable, store.checkInState(id).error)
        assertTrue(CheckInStrings.canRetry(CheckInError.LocationUnavailable))
        assertTrue("start" !in server.calls)
    }

    @Test
    fun aServerRefusalKeepsTheStateAndShowsItsReason() = runTest {
        val server = FakeServer()
        val store = signedIn(server, FakeLocation(permission = LocationPermission.GRANTED, fix = fix))
        val id = store.liveMatchId()
        store.refreshCheckInNow(id)

        server.refuseNext = CheckInError.Refused("OUTSIDE_RADIUS", distanceMeters = 420, radiusMeters = 150)
        store.checkInStepNow(id, CheckInAction.START)
        val error = store.checkInState(id).error
        assertEquals(CheckInError.Refused("OUTSIDE_RADIUS", 420, 150), error)
        assertEquals("You're 420 m from the venue. Check-in works within 150 m.", CheckInStrings.message(error!!))
        assertEquals(CheckInPhase.AVAILABLE, store.checkInState(id).snapshot?.phase)
        assertTrue(store.transactions.none { it.id == "checkin_$id" })
    }

    @Test
    fun everyReasonCodeHasItsOwnMessage() {
        val reasons = listOf(
            "NOT_LIVE", "NOT_OPEN", "ALREADY_VERIFIED", "NO_START", "TOO_EARLY", "WINDOW_EXPIRED",
            "DAILY_LIMIT", "OUTSIDE_RADIUS", "INACCURATE_FIX", "STALE_FIX", "MOCK_LOCATION", "INVALID_FIX",
        )
        val messages = reasons.map { CheckInStrings.message(CheckInError.Refused(it)) }
        assertEquals(reasons.size, messages.toSet().size, "Each reason reads differently.")
        assertTrue(messages.none { it == CheckInStrings.UNKNOWN })
    }

    @Test
    fun callableErrorsMapByReasonThenByCode() {
        assertEquals(
            CheckInError.Refused("OUTSIDE_RADIUS", 420, 150),
            checkInErrorFrom("FAILED_PRECONDITION", mapOf("reason" to "OUTSIDE_RADIUS", "distanceMeters" to 420, "radiusMeters" to 150.0)),
        )
        assertEquals(CheckInError.Refused("DAILY_LIMIT"), checkInErrorFrom("RESOURCE_EXHAUSTED", mapOf("reason" to "DAILY_LIMIT")))
        assertEquals(CheckInError.Network, checkInErrorFrom("UNAVAILABLE", null))
        assertEquals(CheckInError.NotSignedIn, checkInErrorFrom("UNAUTHENTICATED", null))
        assertEquals(CheckInError.Unknown, checkInErrorFrom("INVALID_ARGUMENT", null))
    }

    @Test
    fun unknownServerStatesAreClosedAndTheCountdownReads() {
        assertEquals(CheckInPhase.NOT_OPEN, CheckInStateDto("SOMETHING_NEW").toSnapshot().phase)
        assertEquals(CheckInPhase.EXPIRED, CheckInStateDto("EXPIRED").toSnapshot().phase)
        assertEquals("4m 09s", CheckInStrings.countdown(248_100))
        assertEquals("1h 05m", CheckInStrings.countdown(3_900_000))
        assertEquals("0m 00s", CheckInStrings.countdown(-5))
        assertEquals("Stay at least 20 min to earn +150.", CheckInStrings.minStay(20))
    }

    @Test
    fun signingOutClearsCheckInState() = runTest {
        val server = FakeServer()
        val store = signedIn(server, FakeLocation(permission = LocationPermission.GRANTED, fix = fix))
        val id = store.liveMatchId()
        store.refreshCheckInNow(id)
        assertTrue(store.checkInViews.isNotEmpty())
        store.signOut()
        assertTrue(store.checkInViews.isEmpty())
    }
}
