package com.khetantechnologies.urja

import com.khetantechnologies.urja.auth.AppleSignInResult
import com.khetantechnologies.urja.data.AccountDeletionStrings
import com.khetantechnologies.urja.data.CachedFixtures
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.TextFixtureCache
import com.khetantechnologies.urja.data.clearCachedProfile
import com.khetantechnologies.urja.data.DeletionVerdict
import com.khetantechnologies.urja.data.SessionRevokedException
import com.khetantechnologies.urja.data.deleteAccountMessageFrom
import com.khetantechnologies.urja.data.isDefiniteRefusal
import com.khetantechnologies.urja.data.isDeleteConfirmed
import com.khetantechnologies.urja.data.verdictAfterReload
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.state.MatchesLoad
import com.khetantechnologies.urja.state.UrjaAppStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeleteAccountTest {
    private class FakeServer(var outcome: Result<Unit>) : DemoUrjaRepository() {
        var gate: CompletableDeferred<Unit>? = null
        var calls = 0
        override val servesServerFixtures: Boolean get() = true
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

        override suspend fun deleteAccount(): Result<Unit> {
            calls++
            gate?.await()
            return outcome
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

    @Test
    fun successSignsOutAndLandsOnWelcome() = runTest {
        val store = signedIn(FakeServer(Result.success(Unit)))
        assertTrue(store.canDeleteAccount)
        store.deleteAccount()
        waitUntil { store.currentUser == null && !store.isDeletingAccount }
        assertFalse(store.isSignedIn)
        assertEquals(UrjaRoute.Welcome, store.currentRoute)
        assertEquals(AccountDeletionStrings.DONE, store.feedbackMessage)
    }

    @Test
    fun failureKeepsTheAthleteSignedInAndShowsTheMessage() = runTest {
        val store = signedIn(FakeServer(Result.failure(IllegalStateException(AccountDeletionStrings.OWNER))))
        store.deleteAccount()
        waitUntil { store.feedbackMessage == AccountDeletionStrings.OWNER && !store.isDeletingAccount }
        assertTrue(store.isSignedIn)
        assertEquals("athlete-1", store.currentUser?.id)
    }

    @Test
    fun isDeletingAccountToggleAndSecondTapIsIgnored() = runTest {
        val server = FakeServer(Result.success(Unit)).also { it.gate = CompletableDeferred() }
        val store = signedIn(server)
        store.deleteAccount()
        assertTrue(store.isDeletingAccount)
        store.deleteAccount()
        server.gate!!.complete(Unit)
        waitUntil { !store.isDeletingAccount }
        assertEquals(1, server.calls)
        assertNull(store.currentUser)
    }

    @Test
    fun theDemoAccountIsNeverOfferedDeletion() = runTest {
        clearCachedProfile()
        val store = UrjaAppStore(authRepo = DemoUrjaRepository())
        store.signInWithDemoAccount()
        assertTrue(store.isSignedIn)
        assertFalse(store.canDeleteAccount)
        store.deleteAccount()
        assertFalse(store.isDeletingAccount)
        assertTrue(store.isSignedIn)
        assertTrue(DemoUrjaRepository().deleteAccount().isFailure)
    }

    @Test
    fun appleResultCarriesTheAuthorizationCode() {
        val result = AppleSignInResult("id", "nonce", authorizationCode = "code-1")
        assertEquals("code-1", result.authorizationCode)
        assertNull(AppleSignInResult("id", "nonce").authorizationCode)
    }

    @Test
    fun callableFailuresMapToClearMessages() {
        assertEquals(AccountDeletionStrings.OWNER, deleteAccountMessageFrom("FAILED_PRECONDITION", mapOf("reason" to "OWNER_CANNOT_DELETE")))
        assertEquals(AccountDeletionStrings.REAUTH, deleteAccountMessageFrom("FAILED_PRECONDITION", mapOf("reason" to "REAUTH_REQUIRED")))
        assertEquals(AccountDeletionStrings.NETWORK, deleteAccountMessageFrom("UNAVAILABLE", null))
        assertEquals(AccountDeletionStrings.GENERIC, deleteAccountMessageFrom("INTERNAL", null))
    }

    @Test
    fun clearingTheFixtureCacheForgetsTheSavedFixtures() {
        var stored: String? = null
        val cache = TextFixtureCache({ stored }, { stored = it })
        cache.write(CachedFixtures("u", 1L, emptyList()))
        assertEquals("u", cache.read("u")?.uid)
        cache.clear()
        assertNull(cache.read("u"))
    }

    @Test
    fun onlyDefiniteRefusalsReleaseTheWriteGuard() {
        assertTrue(isDefiniteRefusal("FAILED_PRECONDITION", mapOf("reason" to "OWNER_CANNOT_DELETE")))
        assertTrue(isDefiniteRefusal("FAILED_PRECONDITION", mapOf("reason" to "REAUTH_REQUIRED")))
        assertTrue(isDefiniteRefusal("UNAUTHENTICATED", null))
        assertFalse(isDefiniteRefusal("FAILED_PRECONDITION", null))
        for (code in listOf("DEADLINE_EXCEEDED", "UNAVAILABLE", "INTERNAL", "UNKNOWN")) {
            assertFalse(isDefiniteRefusal(code, null), code)
        }
    }

    @Test
    fun reloadDecidesWhetherAnAmbiguousDeletionHappened() {
        // Only user-not-found proves the account is gone.
        assertEquals(DeletionVerdict.Deleted, verdictAfterReload(IllegalStateException("ERROR_USER_NOT_FOUND")))
        assertEquals(DeletionVerdict.Deleted, verdictAfterReload(IllegalStateException("auth/user-not-found")))
        assertEquals(DeletionVerdict.Deleted, verdictAfterReload(IllegalStateException("x", IllegalStateException("USER_NOT_FOUND"))))
        // The server revokes tokens before deleting, so these can follow a partial failure.
        for (code in listOf("auth/user-token-expired", "TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN", "USER_DISABLED")) {
            val verdict = verdictAfterReload(IllegalStateException(code))
            assertEquals(DeletionVerdict.RevokedSession(AccountDeletionStrings.REVOKED), verdict, code)
        }
        assertTrue(verdictAfterReload(null) is DeletionVerdict.Retry)
        assertTrue(verdictAfterReload(IllegalStateException("network error")) is DeletionVerdict.Unconfirmed)
    }

    @Test
    fun aRevokedSessionSignsOutLocallyWithoutTheDoneMessage() = runTest {
        val message = AccountDeletionStrings.REVOKED
        val store = signedIn(FakeServer(Result.failure(SessionRevokedException(message))))
        store.deleteAccount()
        waitUntil { store.currentUser == null && !store.isDeletingAccount }
        assertEquals(message, store.feedbackMessage)
        assertEquals(UrjaRoute.Welcome, store.currentRoute)
    }

    @Test
    fun ownerRefusalFromTheDryRunShowsTheOwnerMessage() {
        val details = mapOf("reason" to "OWNER_CANNOT_DELETE")
        assertTrue(isDefiniteRefusal("FAILED_PRECONDITION", details))
        assertEquals(AccountDeletionStrings.OWNER, deleteAccountMessageFrom("FAILED_PRECONDITION", details))
    }

    @Test
    fun signOutIsBlockedWhileDeleting() = runTest {
        val server = FakeServer(Result.success(Unit)).also { it.gate = CompletableDeferred() }
        val store = signedIn(server)
        store.deleteAccount()
        store.signOut()
        assertTrue(store.isSignedIn)
        server.gate!!.complete(Unit)
        waitUntil { !store.isDeletingAccount }
    }

    @Test
    fun typedConfirmationMustSayDelete() {
        assertTrue(isDeleteConfirmed(" delete "))
        assertFalse(isDeleteConfirmed("remove"))
        assertFalse(isDeleteConfirmed(""))
    }
}
