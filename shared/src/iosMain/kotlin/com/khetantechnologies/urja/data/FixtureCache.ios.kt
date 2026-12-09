package com.khetantechnologies.urja.data

import platform.Foundation.NSUserDefaults

private const val KEY = "urja_fixture_cache_json"

actual fun platformFixtureCache(): FixtureCache = TextFixtureCache(
    readText = { NSUserDefaults.standardUserDefaults.stringForKey(KEY) },
    writeText = { NSUserDefaults.standardUserDefaults.setObject(it, KEY) },
)
