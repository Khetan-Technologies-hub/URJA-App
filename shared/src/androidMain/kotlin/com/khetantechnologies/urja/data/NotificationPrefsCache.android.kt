package com.khetantechnologies.urja.data

import android.content.Context
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder

private const val PREFS = "urja_notification_prefs"
private const val KEY_PREFS = "notification_prefs_json"

private fun prefs(): android.content.SharedPreferences? {
    val context = GoogleSignInActivityHolder.activity ?: return null
    return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

actual fun readNotificationPrefsJson(): String? = prefs()?.getString(KEY_PREFS, null)

actual fun writeNotificationPrefsJson(json: String) {
    prefs()?.edit()?.putString(KEY_PREFS, json)?.apply()
}
