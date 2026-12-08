package com.khetantechnologies.urja.util

import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
// `localTimeZone` is declared in Foundation's NSExtendedTimeZone category, which Kotlin/Native
// exposes as an extension on NSTimeZone's companion: it needs its own import.
import platform.Foundation.localTimeZone

// NSDate's reference date is 2001-01-01; convert to the Unix epoch (1970-01-01).
private const val NSDATE_TO_UNIX_EPOCH_SECONDS = 978307200.0

actual fun currentTimeMillis(): Long =
    ((NSDate().timeIntervalSinceReferenceDate + NSDATE_TO_UNIX_EPOCH_SECONDS) * 1000.0).toLong()

actual fun localUtcOffsetMinutes(atMillis: Long): Int {
    // The designated initializer, so no category extension is needed for the date.
    val date = NSDate(timeIntervalSinceReferenceDate = atMillis / 1000.0 - NSDATE_TO_UNIX_EPOCH_SECONDS)
    return (NSTimeZone.localTimeZone.secondsFromGMTForDate(date) / 60).toInt()
}
