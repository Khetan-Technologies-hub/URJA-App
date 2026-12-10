package com.khetantechnologies.urja.data

import platform.Foundation.NSUserDefaults

private const val KEY = "urja_points_cache_json"

actual fun platformPointsCache(): PointsCache = TextPointsCache(
    readText = { NSUserDefaults.standardUserDefaults.stringForKey(KEY) },
    writeText = { NSUserDefaults.standardUserDefaults.setObject(it, KEY) },
)
