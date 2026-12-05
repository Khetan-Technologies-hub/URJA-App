package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.PredictionRepository
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.state.PredictionPersistenceStatus
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PredictionPersistenceTest {

    private class FakePredictionRepository(
        var stored: Map<String, UserPrediction> = emptyMap(),
        var saveError: Exception? = null,
    ) : PredictionRepository {
        val saved = mutableListOf<UserPrediction>()

        override suspend fun loadPredictions(): Map<String, UserPrediction> = stored

        override suspend fun savePrediction(prediction: UserPrediction): UserPrediction {
            saveError?.let { throw it }
            saved += prediction
            return prediction.copy(savedAtLabel = "Saved")
        }
    }

    @Test
    fun signedInStoreLoadsServerPredictionsAndPersistsEditsThroughRepository() = runTest {
        val existing = UserPrediction(
            matchId = "m_bball_up",
            pickedWinner = "TIET Patiala",
            bonusAnswers = emptyMap(),
            savedAtLabel = "Saved",
        )
        val repository = FakePredictionRepository(stored = mapOf(existing.matchId to existing))
        val store = UrjaAppStore(
            authRepo = DemoUrjaRepository(),
            predictionRepo = repository,
            storeScope = backgroundScope,
        )
        store.loadInitialData()
        val match = store.getMatchById("m_bball_up")!!
        assertFalse(store.savePrediction(match.id, match.teamA, emptyMap()).isSuccess)

        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(existing, store.predictions[existing.matchId])
        assertEquals(PredictionPersistenceStatus.LOADED, store.predictionPersistenceStatus)

        val result = store.savePrediction(match.id, match.teamB, emptyMap())
        assertTrue(result.isSuccess)
        assertEquals("TIET Patiala", store.predictions[match.id]?.pickedWinner)

        runCurrent()
        assertEquals(match.teamB, repository.saved.single().pickedWinner)
        assertEquals(match.teamB, store.predictions[match.id]?.pickedWinner)
        assertEquals(PredictionPersistenceStatus.SAVED, store.predictionPersistenceStatus)
    }

    @Test
    fun failedServerSaveDoesNotReplacePersistedPrediction() = runTest {
        val existing = UserPrediction(
            matchId = "m_bball_up",
            pickedWinner = "TIET Patiala",
            bonusAnswers = emptyMap(),
            savedAtLabel = "Saved",
        )
        val repository = FakePredictionRepository(
            stored = mapOf(existing.matchId to existing),
            saveError = IllegalStateException("Match has started."),
        )
        val store = UrjaAppStore(
            authRepo = DemoUrjaRepository(),
            predictionRepo = repository,
            storeScope = backgroundScope,
        )
        store.loadInitialData()
        store.signInWithDemoAccount()
        runCurrent()

        val match = store.getMatchById(existing.matchId)!!
        store.savePrediction(match.id, match.teamB, emptyMap())
        runCurrent()

        assertEquals(existing, store.predictions[match.id])
        assertEquals(PredictionPersistenceStatus.FAILED, store.predictionPersistenceStatus)
        assertEquals("Match has started.", store.predictionPersistenceError)
        assertFalse(repository.saved.isNotEmpty())
    }
}
