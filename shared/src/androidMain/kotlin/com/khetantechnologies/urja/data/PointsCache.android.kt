package com.khetantechnologies.urja.data

import android.content.Context
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder

private const val PREFS = "urja_points_cache"
private const val KEY = "points_json"

private fun prefs(): android.content.SharedPreferences? =
    GoogleSignInActivityHolder.activity?.applicationContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

actual fun platformPointsCache(): PointsCache = TextPointsCache(
    readText = { prefs()?.getString(KEY, null) },
    writeText = { prefs()?.edit()?.putString(KEY, it)?.apply() },
)
