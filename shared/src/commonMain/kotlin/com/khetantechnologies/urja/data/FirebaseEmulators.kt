package com.khetantechnologies.urja.data

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.functions.functions

/**
 * Points Auth, Firestore and Cloud Functions at the local Firebase emulators (#93).
 *
 * Debug builds only, and only when a host is configured: Android reads it from
 * `urja.emulatorHost` in `local.properties` (BuildConfig), iOS from the `URJA_EMULATOR_HOST`
 * scheme environment variable inside `#if DEBUG`. A release build never connects, whatever host
 * is passed (see [hostFor]). The ports match `firebase.json`.
 *
 * Call [connect] once, right after Firebase is configured and before anything reads or writes.
 */
object FirebaseEmulators {
    const val AUTH_PORT = 9099
    const val FIRESTORE_PORT = 8080
    const val FUNCTIONS_PORT = 5001

    /** The emulator host this process is connected to, or null when it uses the real backend. */
    var connectedHost: String? = null
        private set

    /** The host to use: only in a debug build, and only when one is configured. */
    fun hostFor(isDebugBuild: Boolean, configuredHost: String?): String? =
        configuredHost?.trim()?.takeIf { isDebugBuild && it.isNotEmpty() }

    fun connect(isDebugBuild: Boolean, configuredHost: String?) {
        val host = hostFor(isDebugBuild, configuredHost) ?: return
        if (connectedHost != null) return
        Firebase.auth.useEmulator(host, AUTH_PORT)
        Firebase.firestore.useEmulator(host, FIRESTORE_PORT)
        Firebase.functions.useEmulator(host, FUNCTIONS_PORT)
        connectedHost = host
    }
}
