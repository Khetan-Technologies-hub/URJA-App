package com.khetantechnologies.urja.auth

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

actual suspend fun launchGoogleSignIn(): Result<GoogleSignInResult> {
    val handler = GoogleSignInBridge.handler
        ?: return Result.failure(IllegalStateException("Google sign-in is unavailable. Please restart the app."))
    return suspendCancellableCoroutine { continuation ->
        handler.signIn(object : GoogleSignInCallback {
            override fun onSuccess(idToken: String, accessToken: String?) {
                if (continuation.isActive) {
                    continuation.resume(Result.success(GoogleSignInResult(idToken, accessToken)))
                }
            }

            override fun onFailure(message: String) {
                if (continuation.isActive) {
                    continuation.resume(Result.failure(IllegalStateException(message)))
                }
            }
        })
    }
}
actual suspend fun clearSignInCredentialState() {}
