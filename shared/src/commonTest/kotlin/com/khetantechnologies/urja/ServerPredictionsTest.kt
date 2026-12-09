package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.PredictionDto
import com.khetantechnologies.urja.data.PredictionRefusedException
import com.khetantechnologies.urja.data.PredictionRepository
import com.khetantechnologies.urja.data.SAVED_ON_SERVER_LABEL
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.predictionRefusalMessage
import com.khetantechnologies.urja.data.toUserPrediction
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.PredictionSave
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.ui.screens.PREDICTIONS_LOAD_ERROR
import com.khetantechnologies.urja.ui.screens.predictionStatusText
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

/** #100: a signed-in athlete's predictions are saved, locked and loaded by the server. */
class ServerPredictionsTest {

    /** A server-backed athlete whose predictions go through a fake `savePrediction`. */
    private class FakeServer : DemoUrjaRepository(), PredictionRepository {
        val saved = mutableMapOf<String, UserPrediction>()
        val calls = mutableListOf<Triple<String, String, Map<String, String>>>()
        var refusal: String? = null
        var loadFails = false
        var gate: CompletableDeferred<Unit>? = null

        override val servesServerFixtures: Boolean get() = true
        override suspend fun getInitialMatches(): List<FestMatch> =
            super.getInitialMatches().filter { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.LIVE }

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

        override suspend fun savePrediction(
            matchId: String,
            pickedWinner: String,
            bonusAnswers: Map<String, String>,
        ): UserPrediction {
            calls += Triple(matchId, pickedWinner, bonusAnswers)
            gate?.await()
            refusal?.let { throw PredictionRefusedException(it) }
            return PredictionDto(matchId, pickedWinner, bonusAnswers, "2027-02-20T04:00:00.000Z").toUserPrediction()
                .also { saved[matchId] = it }
        }

        override suspend fun getMyPredictions(): List<UserPrediction> {
            if (loadFails) throw IllegalStateException("offline")
            return saved.values.toList()
        }
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        repeat(500) {
            if (condition()) return@withContext
            delay(10)
        }
        error("Condition never became true.")
    }

    private suspend fun signedIn(server: FakeServer): UrjaAppStore {
        clearCachedProfile()
        return UrjaAppStore(authRepo = server).also { store ->
            store.loadInitialData()
            assertTrue(store.restoreSession())
            waitUntil { store.matchesLoad != MatchesLoad.Loading }
        }
    }

    private fun UrjaAppStore.upcoming(): FestMatch = matches.first { it.status == MatchStatus.UPCOMING }

    @Test
    fun aSignedInAthleteStartsWithTheServersPicksNotTheDemoSeed() = runTest {
        val server = FakeServer()
        server.saved["m_elsewhere"] = PredictionDto("m_elsewhere", "Team X").toUserPrediction()
        val store = signedIn(server)
        waitUntil { store.predictions.keys == setOf("m_elsewhere") }
        assertEquals(SAVED_ON_SERVER_LABEL, store.predictions.getValue("m_elsewhere").savedAtLabel)
        assertFalse(store.predictionsLoadFailed)
    }

    @Test
    fun aPickShowsAsSavedOnlyAfterTheServerConfirms() = runTest {
        val server = FakeServer()
        val store = signedIn(server)
        val match = store.upcoming()
        server.gate = CompletableDeferred()

        assertEquals(PredictionSave.Sending, store.savePrediction(match.id, match.teamA, emptyMap()))
        waitUntil { server.calls.isNotEmpty() }
        assertEquals(match.teamA, store.pendingPredictions[match.id])
        assertNull(store.predictions[match.id])
        // A second tap while the first is in flight sends nothing.
        assertEquals(PredictionSave.Busy, store.savePrediction(match.id, match.teamB, emptyMap()))
        assertEquals(
            "Saving ${match.teamA}…",
            predictionStatusText(match.teamA, store.pendingPredictions[match.id], null, null),
        )

        server.gate?.complete(Unit)
        waitUntil { store.predictions[match.id] != null }
        assertEquals(match.teamA, store.predictions.getValue(match.id).pickedWinner)
        assertTrue(store.pendingPredictions.isEmpty())
        assertEquals(1, server.calls.size)
    }

    @Test
    fun aRefusalShowsTheServersReasonAndKeepsTheLastConfirmedPick() = runTest {
        val server = FakeServer()
        val store = signedIn(server)
        val match = store.upcoming()
        store.savePrediction(match.id, match.teamA, emptyMap())
        waitUntil { store.predictions[match.id] != null }

        server.refusal = "Predictions are locked: kickoff has passed."
        store.savePrediction(match.id, match.teamB, emptyMap())
        waitUntil { store.predictionErrors[match.id] != null }
        assertEquals(match.teamA, store.predictions.getValue(match.id).pickedWinner)
        assertEquals("Predictions are locked: kickoff has passed.", store.feedbackMessage)
        assertEquals(
            "Not saved: Predictions are locked: kickoff has passed. Your pick is still ${match.teamA}.",
            predictionStatusText(match.teamA, null, SAVED_ON_SERVER_LABEL, store.predictionErrors[match.id]),
        )
    }

    @Test
    fun aStartedMatchIsRefusedBeforeCallingTheServer() = runTest {
        val server = FakeServer()
        val store = signedIn(server)
        val live = store.matches.first { it.status == MatchStatus.LIVE }
        assertIs<PredictionSave.Refused>(store.savePrediction(live.id, live.teamA, emptyMap()))
        assertTrue(server.calls.isEmpty())
    }

    @Test
    fun picksSurviveAReinstallBecauseTheyComeFromTheServer() = runTest {
        val server = FakeServer()
        val first = signedIn(server)
        val match = first.upcoming()
        first.savePrediction(match.id, match.teamB, emptyMap())
        waitUntil { first.predictions[match.id] != null }

        // A fresh store on the same account (another device, or after reinstall).
        val second = signedIn(server)
        waitUntil { second.predictions[match.id] != null }
        assertEquals(match.teamB, second.predictions.getValue(match.id).pickedWinner)
    }

    @Test
    fun aFailedLoadShowsNoPicksAndRetriesOnRefresh() = runTest {
        val server = FakeServer()
        server.saved["m_x"] = PredictionDto("m_x", "Team X").toUserPrediction()
        server.loadFails = true
        val store = signedIn(server)
        waitUntil { store.predictionsLoadFailed }
        assertTrue(store.predictions.isEmpty())
        // The empty card says the pick couldn't load, rather than inviting a first pick.
        assertEquals(
            PREDICTIONS_LOAD_ERROR,
            predictionStatusText(null, null, null, null, store.predictionsLoadFailed),
        )

        server.loadFails = false
        store.refreshMatches(userInitiated = true)
        waitUntil { !store.predictionsLoadFailed }
        assertEquals(setOf("m_x"), store.predictions.keys)
        assertEquals(
            "Locked: Team X • $SAVED_ON_SERVER_LABEL",
            predictionStatusText("Team X", null, SAVED_ON_SERVER_LABEL, null, store.predictionsLoadFailed),
        )
    }

    @Test
    fun refusalMessagesUseTheServersTextOnlyWhenItExplains() {
        assertEquals("Predictions are locked.", predictionRefusalMessage("FAILED_PRECONDITION", "Predictions are locked."))
        assertEquals("The winner must be one of the two teams.", predictionRefusalMessage("INVALID_ARGUMENT", "The winner must be one of the two teams."))
        assertEquals("No Internet. Your prediction wasn't saved. Try again.", predictionRefusalMessage("UNAVAILABLE", "io"))
        assertEquals("Your prediction wasn't saved. Try again.", predictionRefusalMessage("INTERNAL", "stack trace"))
    }
}
