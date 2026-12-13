package com.khetantechnologies.urja.auth

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

actual val usesAppleSignIn: Boolean = true

actual suspend fun launchAppleSignIn(): Result<AppleSignInResult> {
    val handler = AppleSignInBridge.handler
        ?: return Result.failure(IllegalStateException("Apple sign-in is unavailable. Please restart the app."))
    return suspendCancellableCoroutine { continuation ->
        handler.signInWithApple(object : AppleSignInCallback {
            override fun onSuccess(idToken: String, rawNonce: String, givenName: String?, familyName: String?, authorizationCode: String?) {
                if (continuation.isActive) {
                    continuation.resume(Result.success(AppleSignInResult(idToken, rawNonce, givenName, familyName, authorizationCode)))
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

actual suspend fun revokeAppleToken(authorizationCode: String): Result<Unit> {
    val handler = AppleSignInBridge.handler
        ?: return Result.failure(IllegalStateException("Apple sign-in is unavailable. Please restart the app."))
    return suspendCancellableCoroutine { continuation ->
        handler.revokeAppleToken(authorizationCode, object : AppleRevokeCallback {
            override fun onRevoked() {
                if (continuation.isActive) continuation.resume(Result.success(Unit))
            }

            override fun onRevokeFailed(message: String) {
                if (continuation.isActive) continuation.resume(Result.failure(IllegalStateException(message)))
            }
        })
    }
}
