package com.khetantechnologies.urja.auth

actual val usesAppleSignIn: Boolean = false

actual suspend fun launchAppleSignIn(): Result<AppleSignInResult> =
    Result.failure(IllegalStateException("Sign in with Apple is only available on iOS"))

actual suspend fun revokeAppleToken(authorizationCode: String): Result<Unit> =
    Result.failure(IllegalStateException("Sign in with Apple is only available on iOS"))
