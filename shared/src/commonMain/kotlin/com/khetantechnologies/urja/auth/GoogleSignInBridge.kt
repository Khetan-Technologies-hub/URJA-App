package com.khetantechnologies.urja.auth

/**
 * Implemented in Swift (see `GoogleSignInBridge.swift` in the iOS app). Kotlin passes an
 * instance of [GoogleSignInCallback]; Swift calls exactly one of its methods.
 */
interface GoogleSignInCallback {
    fun onSuccess(idToken: String, accessToken: String?)
    fun onFailure(message: String)
}

/**
 * Platform handler registered from Swift at launch. Kept as a plain callback interface so it
 * is directly implementable in Swift without cinterop.
 */
interface GoogleSignInHandler {
    fun signIn(callback: GoogleSignInCallback)
}

/**
 * Holds the Swift-implemented Google Sign-In handler. The iOS actual of
 * [launchGoogleSignIn] delegates to whatever is registered here.
 */
object GoogleSignInBridge {
    var handler: GoogleSignInHandler? = null
}