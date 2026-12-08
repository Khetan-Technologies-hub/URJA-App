package com.khetantechnologies.urja.util

/** Wall-clock time in milliseconds. Implemented per platform. */
expect fun currentTimeMillis(): Long

/**
 * The device's offset from UTC, in minutes, at [atMillis] (DST-aware). Used to show kickoff and
 * lock times in the viewer's local time zone.
 */
expect fun localUtcOffsetMinutes(atMillis: Long): Int
