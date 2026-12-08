package com.khetantechnologies.urja.util

import platform.Foundation.NSDate

// NSDate's reference date is 2001-01-01; convert to the Unix epoch (1970-01-01).
private const val NSDATE_TO_UNIX_EPOCH_SECONDS = 978307200.0

actual fun currentTimeMillis(): Long =
    ((NSDate().timeIntervalSinceReferenceDate + NSDATE_TO_UNIX_EPOCH_SECONDS) * 1000.0).toLong()


actual fun localUtcOffsetMinutes(atMillis: Long): Int {
    val date = NSDate.dateWithTimeIntervalSince1970(atMillis / 1000.0)
    return (platform.Foundation.NSTimeZone.localTimeZone.secondsFromGMTForDate(date) / 60).toInt()
}
