package com.khetantechnologies.urja.util

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun localUtcOffsetMinutes(atMillis: Long): Int =
    java.util.TimeZone.getDefault().getOffset(atMillis) / 60_000
