package com.khetantechnologies.urja.navigation

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Where the platform hosts drop incoming links: `urja://` URLs and notification taps, on Android
 * (`MainActivity`) and iOS (`ContentView` / `AppDelegate`; `DeepLinkInbox.shared` from Swift).
 *
 * Only the latest link is kept until the app reads it, so a link that arrives before the UI is up
 * (a cold start) is still opened, and an older unread link is replaced by a newer one.
 */
object DeepLinkInbox {
    private val pending = Channel<String>(Channel.CONFLATED)

    /** Links in arrival order; each is delivered once. Collected by `App`. */
    val links: Flow<String> = pending.receiveAsFlow()

    fun offer(uri: String) {
        pending.trySend(uri)
    }
}
