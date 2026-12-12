package com.khetantechnologies.urja

import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppleSignInTest {
    private class FakeApple(private val result: Result<UserProfile>) : DemoUrjaRepository() {
        override suspend fun signInWithApple(): Result<UserProfile> = result
    }

    private val athlete = UserProfile(
        id = "apple-1",
        name = "Asha Rao",
        email = "",
        college = "",
        rollNumber = "",
        sportsOfInterest = listOf("Cricket"),
        passCode = "URJA27-TEST",
    )

    @Test
    fun appleSignInSignsTheAthleteIn() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore(authRepo = FakeApple(Result.success(athlete)))
        val result = store.signInWithApple()
        assertTrue(result.isSuccess)
        assertTrue(store.isSignedIn)
        assertEquals("apple-1", store.currentUser?.id)
    }

    @Test
    fun appleSignInFailureLeavesTheAthleteSignedOut() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore(authRepo = FakeApple(Result.failure(IllegalStateException("Sign-in cancelled. Try again."))))
        val result = store.signInWithApple()
        assertEquals("Sign-in cancelled. Try again.", result.exceptionOrNull()?.message)
        assertFalse(store.isSignedIn)
        assertNull(store.currentUser)
    }
}
