package com.khetantechnologies.urja.data

import platform.Foundation.NSUserDefaults

private const val KEY_PREFS = "urja_notification_prefs_json"

actual fun readNotificationPrefsJson(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey(KEY_PREFS)

actual fun writeNotificationPrefsJson(json: String) {
    NSUserDefaults.standardUserDefaults.setObject(json, KEY_PREFS)
}
