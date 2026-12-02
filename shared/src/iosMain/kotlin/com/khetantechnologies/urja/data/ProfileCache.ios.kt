package com.khetantechnologies.urja.data

import platform.Foundation.NSUserDefaults

private const val KEY_PROFILE = "urja_profile_cache_json"

actual fun readCachedProfile(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey(KEY_PROFILE)

actual fun writeCachedProfile(json: String) {
    NSUserDefaults.standardUserDefaults.setObject(json, KEY_PROFILE)
}

actual fun clearCachedProfile() {
    NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY_PROFILE)
}
