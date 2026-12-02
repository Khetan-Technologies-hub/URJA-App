package com.khetantechnologies.urja.data

import android.content.Context
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder

private const val PREFS = "urja_profile_cache"
private const val KEY_PROFILE = "profile_json"

private fun prefs(): android.content.SharedPreferences? {
    val context = GoogleSignInActivityHolder.activity ?: return null
    return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

actual fun readCachedProfile(): String? = prefs()?.getString(KEY_PROFILE, null)

actual fun writeCachedProfile(json: String) {
    prefs()?.edit()?.putString(KEY_PROFILE, json)?.apply()
}

actual fun clearCachedProfile() {
    prefs()?.edit()?.remove(KEY_PROFILE)?.apply()
}
