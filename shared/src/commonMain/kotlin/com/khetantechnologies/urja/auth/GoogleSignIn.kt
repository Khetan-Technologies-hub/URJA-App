package com.khetantechnologies.urja.auth

/**
 * Platform-specific result of a Google Sign-In flow: the ID token (and optional access token)
 * that Firebase Authentication needs to create a session.
 */
data class GoogleSignInResult(
    val idToken: String,
    val accessToken: String? = null,
)

/**
 * Launches the native Google Sign-In sheet and returns the resulting credential. Implemented
 * per platform (Credential Manager on Android). Returns a failure when the user cancels or
 * the platform cannot complete the flow.
 */
expect suspend fun launchGoogleSignIn(): Result<GoogleSignInResult>

/** Forgets the saved Google credential selection after the account is gone. No-op on iOS. */
expect suspend fun clearSignInCredentialState()
