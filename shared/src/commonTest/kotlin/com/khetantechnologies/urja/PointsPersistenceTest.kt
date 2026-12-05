package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.PointsLeaderboardSnapshot
import com.khetantechnologies.urja.data.PointsRepository
import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class ServerPointsRepository : PointsRepository {
    val ledger = listOf(
        PointTransaction(
            id = "prediction_match-1",
            title = "Prediction · TIET vs GNDU",
            source = PointSource.PREDICTION,
            pointsDelta = 250,
            timestampLabel = "Final result posted",
            detail = "Winner: +100 pts",
        ),
    )
    val leaderboards = PointsLeaderboardSnapshot(
        individuals = listOf(
            LeaderboardEntry(
                id = "firebase-user",
                name = "Signed-in Athlete",
                college = "TIET Patiala",
                points = 250,
                accuracyPercent = 100,
                isCurrentUser = true,
            ),
        ),
        colleges = listOf(
            CollegeStanding(
                college = "TIET Patiala",
                totalPoints = 250,
                participantsCount = 1,
                isUserCollege = true,
            ),
        ),
    )

    override suspend fun loadPredictionLedger() = ledger

    override suspend fun loadLeaderboards() = leaderboards
}

private class SignedInDemoRepository : DemoUrjaRepository() {
    override suspend fun demoUser(): UserProfile = super.demoUser().copy(id = "firebase-user")
}

@OptIn(ExperimentalCoroutinesApi::class)
class PointsPersistenceTest {

    @Test
    fun serverPointsReplaceClientPredictionAwardsAndLeaderboardSeeds() = runTest {
        val pointsRepository = ServerPointsRepository()
        val store = UrjaAppStore(
            authRepo = SignedInDemoRepository(),
            pointsRepo = pointsRepository,
            storeScope = backgroundScope,
        )
        store.loadInitialData()
        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(pointsRepository.ledger, store.transactions.filter { it.source == PointSource.PREDICTION })
        assertEquals(350, store.pointsBalance)
        assertEquals(pointsRepository.leaderboards.individuals, store.individualLeaderboard)
        assertEquals(pointsRepository.leaderboards.colleges, store.collegeStandings)
        assertTrue(store.individualLeaderboard.none { it.id == "u_1" })

        val match = store.getMatchById("m_bball_up")!!
        assertTrue(store.savePrediction(match.id, match.teamA, emptyMap()).isSuccess)
        store.finalizeMatchAndAutoGrade(match.id, match.teamA)

        assertEquals(MatchStatus.UPCOMING, store.getMatchById(match.id)?.status)
        assertFalse(store.predictions[match.id]!!.isGraded)
        assertTrue(store.feedbackMessage!!.contains("managed by the server"))
    }
}
