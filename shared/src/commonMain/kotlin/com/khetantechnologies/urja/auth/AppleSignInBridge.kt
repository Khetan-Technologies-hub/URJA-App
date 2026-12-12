package com.khetantechnologies.urja.auth

/**
 * Implemented in Swift (see `AppleSignInBridge.swift` in the iOS app). Swift calls exactly one
 * of these methods.
 */
interface AppleSignInCallback {
    fun onSuccess(idToken: String, rawNonce: String, givenName: String?, familyName: String?, authorizationCode: String?)
    fun onFailure(message: String)
}

/** Result of [AppleSignInHandler.revokeAppleToken]; Swift calls exactly one method. */
interface AppleRevokeCallback {
    fun onRevoked()
    fun onRevokeFailed(message: String)
}

/** Platform handler registered from Swift at launch. */
interface AppleSignInHandler {
    fun signInWithApple(callback: AppleSignInCallback)

    /** Selector is unique on purpose: Kotlin/Native rejects duplicate ObjC selectors. */
    fun revokeAppleToken(authorizationCode: String, revokeCallback: AppleRevokeCallback)
}

/** Holds the Swift-implemented Apple handler used by the iOS actual of [launchAppleSignIn]. */
object AppleSignInBridge {
    var handler: AppleSignInHandler? = null
}
