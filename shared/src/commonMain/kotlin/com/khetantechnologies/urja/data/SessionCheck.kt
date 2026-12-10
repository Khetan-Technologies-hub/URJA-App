package com.khetantechnologies.urja.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** What a saved sign-in turned out to be at launch. */
enum class SessionCheck {
    /** The server accepted it. */
    VALID,

    /** The server refused it (revoked, deleted, disabled or unreadable): sign the athlete out. */
    INVALID,

    /** The server couldn't be reached in time: fall back to the profile cached on this device. */
    OFFLINE,
}

/**
 * Checks a saved sign-in by forcing a token refresh, within [timeoutMillis]. Before this, a
 * refused refresh token made Firestore retry forever and the app sat on "Loading the arena…".
 *
 * [refresh] asks the server for a fresh ID token. Only an error [isRefusal] recognises ends the
 * session; anything else (no network, server unreachable, an unknown error) keeps it and uses
 * the cached profile, so an athlete is never signed out just for being offline (phone test).
 */
suspend fun checkSession(
    timeoutMillis: Long,
    refresh: suspend () -> Unit,
    isRefusal: (Throwable) -> Boolean = ::isAuthRefusal,
): SessionCheck {
    val outcome = try {
        withTimeoutOrNull(timeoutMillis) {
            refresh()
            SessionCheck.VALID
        } ?: SessionCheck.OFFLINE
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (isRefusal(e)) SessionCheck.INVALID else SessionCheck.OFFLINE
    }
    return outcome
}

/** Firebase Auth's codes for a sign-in it will never accept again. */
private val REFUSAL_CODES = listOf(
    "INVALID_REFRESH_TOKEN",
    "USER_NOT_FOUND",
    "USER_DISABLED",
    "USER_DELETED",
    "TOKEN_EXPIRED",
    "INVALID_ID_TOKEN",
    "ERROR_USER_NOT_FOUND",
    "ERROR_USER_DISABLED",
    "ERROR_USER_TOKEN_EXPIRED",
    "ERROR_INVALID_USER_TOKEN",
)

/** Whether [error] is Firebase Auth refusing the saved sign-in (by its message or cause). */
fun isAuthRefusal(error: Throwable): Boolean {
    var current: Throwable? = error
    while (current != null) {
        val text = current.message.orEmpty() + " " + (current::class.simpleName ?: "")
        if (REFUSAL_CODES.any { text.contains(it) } || text.contains("FirebaseAuthInvalidUserException")) return true
        current = current.cause
    }
    return false
}

/** How long launch waits for the server before using the cached profile. */
const val SESSION_CHECK_TIMEOUT_MILLIS = 10_000L
