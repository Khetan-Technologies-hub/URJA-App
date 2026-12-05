package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.UserState
import com.khetantechnologies.urja.data.UserStateRepository
import com.khetantechnologies.urja.state.UrjaAppStore
import com.khetantechnologies.urja.state.UserStatePersistenceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeUserStateRepository(
    private val load: suspend (String) -> UserState? = { null },
    private val save: suspend (String, UserState) -> Unit = { _, _ -> },
) : UserStateRepository {
    var loadCalls = 0
        private set
    var saveCalls = 0
        private set

    override suspend fun loadUserState(userId: String): UserState? {
        loadCalls += 1
        return load(userId)
    }

    override suspend fun saveUserState(userId: String, state: UserState) {
        saveCalls += 1
        save(userId, state)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class UserStatePersistenceTest {

    private fun store(
        repository: UserStateRepository,
        scope: CoroutineScope,
    ) = UrjaAppStore(userStateRepo = repository, storeScope = scope)

    @Test
    fun missingStateIsReportedAsSuccessfulLoad() = runTest {
        val repository = FakeUserStateRepository()
        val store = store(repository, backgroundScope)

        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(1, repository.loadCalls)
        assertEquals(UserStatePersistenceStatus.LOADED, store.userStatePersistenceStatus)
        assertNull(store.userStatePersistenceError)
    }

    @Test
    fun loadedStateIsAppliedToTheStore() = runTest {
        val repository = FakeUserStateRepository(
            load = { UserState(starredMatchIds = listOf("saved-match")) },
        )
        val store = store(repository, backgroundScope)

        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(setOf("saved-match"), store.starredMatchIds)
        assertEquals(UserStatePersistenceStatus.LOADED, store.userStatePersistenceStatus)
    }

    @Test
    fun readFailureIsExposedInsteadOfTreatedAsMissingState() = runTest {
        val repository = FakeUserStateRepository(
            load = { throw IllegalStateException("read failed") },
        )
        val store = store(repository, backgroundScope)

        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(UserStatePersistenceStatus.FAILED, store.userStatePersistenceStatus)
        assertEquals("read failed", store.userStatePersistenceError)
    }

    @Test
    fun cancellationIsNotConvertedToPersistenceFailure() = runTest {
        val repository = FakeUserStateRepository(
            load = { throw CancellationException("cancelled") },
        )
        val store = store(repository, backgroundScope)

        store.signInWithDemoAccount()
        runCurrent()

        assertEquals(UserStatePersistenceStatus.LOADING, store.userStatePersistenceStatus)
        assertNull(store.userStatePersistenceError)
    }

    @Test
    fun failedWriteDoesNotStopLaterQueuedWrites() = runTest {
        var failNextWrite = true
        val repository = FakeUserStateRepository(
            save = { _, _ ->
                if (failNextWrite) {
                    failNextWrite = false
                    throw IllegalStateException("write failed")
                }
            },
        )
        val store = store(repository, backgroundScope)

        store.signInWithDemoAccount()
        runCurrent()
        store.claimInteractiveBonus("first", "First", "Test write", 1)
        runCurrent()

        assertEquals(UserStatePersistenceStatus.FAILED, store.userStatePersistenceStatus)
        assertEquals("write failed", store.userStatePersistenceError)
        assertEquals(1, repository.saveCalls)

        store.claimInteractiveBonus("second", "Second", "Retry write", 1)
        runCurrent()

        assertEquals(2, repository.saveCalls)
        assertEquals(UserStatePersistenceStatus.SAVED, store.userStatePersistenceStatus)
        assertNull(store.userStatePersistenceError)
        assertTrue(store.claimedBonusIds.contains("second"))
    }
}
