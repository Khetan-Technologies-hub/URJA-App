package com.khetantechnologies.urja.data

/**
 * Last profile fetched from or saved to the backend, stored on this device.
 *
 * A completed athlete can then reopen the app offline without being sent back to the profile
 * form, while an athlete whose profile was never completed still fails the completeness check.
 */
expect fun readCachedProfile(): String?

expect fun writeCachedProfile(json: String)

expect fun clearCachedProfile()
