package com.khetantechnologies.urja.data

import android.content.Context
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder

private const val PREFS = "urja_fixture_cache"
private const val KEY = "fixtures_json"

private fun prefs(): android.content.SharedPreferences? =
    GoogleSignInActivityHolder.activity?.applicationContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

actual fun platformFixtureCache(): FixtureCache = TextFixtureCache(
    readText = { prefs()?.getString(KEY, null) },
    writeText = { prefs()?.edit()?.putString(KEY, it)?.apply() },
)
