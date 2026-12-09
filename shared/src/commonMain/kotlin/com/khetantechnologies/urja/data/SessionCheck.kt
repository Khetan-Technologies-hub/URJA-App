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
 * [refresh] asks the server for a fresh ID token; [isNetworkError] tells a connection problem
 * (keep the session, offline) from a refusal (end it).
 */
suspend fun checkSession(
    timeoutMillis: Long,
    refresh: suspend () -> Unit,
    isNetworkError: (Throwable) -> Boolean,
): SessionCheck {
    val outcome = try {
        withTimeoutOrNull(timeoutMillis) {
            refresh()
            SessionCheck.VALID
        } ?: SessionCheck.OFFLINE
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (isNetworkError(e)) SessionCheck.OFFLINE else SessionCheck.INVALID
    }
    return outcome
}

/** How long launch waits for the server before using the cached profile. */
const val SESSION_CHECK_TIMEOUT_MILLIS = 10_000L
