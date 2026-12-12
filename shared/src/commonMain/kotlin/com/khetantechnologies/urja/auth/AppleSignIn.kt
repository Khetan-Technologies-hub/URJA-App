package com.khetantechnologies.urja.auth

/**
 * Result of a Sign in with Apple flow. [rawNonce] is the unhashed nonce whose SHA-256 was sent to
 * Apple; Firebase needs it to verify [idToken]. The name parts are only sent on the first sign-in.
 */
data class AppleSignInResult(
    val idToken: String,
    val rawNonce: String,
    val givenName: String? = null,
    val familyName: String? = null,
    /** One-time code Apple sends with the credential; needed to revoke the Apple token on deletion. */
    val authorizationCode: String? = null,
)

/** Launches Sign in with Apple. iOS only; Android returns a failure. */
expect suspend fun launchAppleSignIn(): Result<AppleSignInResult>

/**
 * Revokes the Sign in with Apple token for [authorizationCode] (App Store rule 5.1.1(v)).
 * iOS only; Android returns a failure.
 */
expect suspend fun revokeAppleToken(authorizationCode: String): Result<Unit>

/** True where Sign in with Apple replaces Google sign-in (iOS). */
expect val usesAppleSignIn: Boolean
