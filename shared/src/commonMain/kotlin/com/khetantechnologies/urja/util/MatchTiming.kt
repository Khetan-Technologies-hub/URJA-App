package com.khetantechnologies.urja.util

import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus

/**
 * Countdown and lock text for a match (#93), computed from the server's `kickoffAt`.
 *
 * Pure: the caller passes the current time and the viewer's UTC offset, so screens can tick the
 * countdown and tests can pin both. A match without [FestMatch.kickoffAtMillis] (demo data, or a
 * fixture the organisers haven't timed yet) keeps its stored labels.
 */
object MatchTiming {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /**
     * "LIVE NOW", "COMPLETED", or for an upcoming match "Starts in 2h 15m" / "Starts in 45m" /
     * "Starts in 3d 4h", and "Starting now" once kickoff has passed but the match isn't live yet.
     */
    fun countdownText(match: FestMatch, nowMillis: Long): String {
        val kickoff = match.kickoffAtMillis ?: return match.countdownLabel
        return when (match.status) {
            MatchStatus.LIVE -> "LIVE NOW"
            MatchStatus.COMPLETED -> "COMPLETED"
            MatchStatus.UPCOMING -> startsIn(kickoff - nowMillis)
        }
    }

    /**
     * "Locked at 03:30 PM" in the viewer's local time once predictions have closed (the match is
     * live or completed); null while the match is upcoming and still open.
     */
    fun lockedAtText(match: FestMatch, utcOffsetMinutes: Int): String? {
        val kickoff = match.kickoffAtMillis ?: return match.lockedAtLabel
        if (match.status == MatchStatus.UPCOMING) return null
        return "Locked at ${clockText(kickoff, utcOffsetMinutes)}"
    }

    /** "Starts in …" for a gap of [untilKickoffMillis]. Rounded up so it never reads 0m early. */
    fun startsIn(untilKickoffMillis: Long): String {
        if (untilKickoffMillis <= 0) return "Starting now"
        val totalMinutes = (untilKickoffMillis + MINUTE - 1) / MINUTE
        val days = totalMinutes / (DAY / MINUTE)
        val hours = (totalMinutes % (DAY / MINUTE)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> if (hours > 0) "Starts in ${days}d ${hours}h" else "Starts in ${days}d"
            hours > 0 -> if (minutes > 0) "Starts in ${hours}h ${minutes}m" else "Starts in ${hours}h"
            else -> "Starts in ${minutes}m"
        }
    }

    /** "03:30 PM" for [millis] at [utcOffsetMinutes] from UTC. */
    fun clockText(millis: Long, utcOffsetMinutes: Int): String {
        val localMinutes = (millis.floorDiv(MINUTE) + utcOffsetMinutes).mod(DAY / MINUTE)
        val hours24 = (localMinutes / 60).toInt()
        val minutes = (localMinutes % 60).toInt()
        val hours12 = (hours24 + 11) % 12 + 1
        val suffix = if (hours24 < 12) "AM" else "PM"
        return "${hours12.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')} $suffix"
    }

    /** The local calendar day of [millis] at [utcOffsetMinutes], as days since 1970-01-01. */
    fun localEpochDay(millis: Long, utcOffsetMinutes: Int): Long =
        (millis.floorDiv(MINUTE) + utcOffsetMinutes).floorDiv(DAY / MINUTE)

    /** "14 Jan" for [millis] at [utcOffsetMinutes] from UTC. */
    fun dateText(millis: Long, utcOffsetMinutes: Int): String {
        // Days since 1970-01-01 to a civil date (Howard Hinnant's days_from_civil, inverted).
        val z = localEpochDay(millis, utcOffsetMinutes) + 719_468
        val era = z.floorDiv(146_097)
        val dayOfEra = z - era * 146_097
        val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val mp = (5 * dayOfYear + 2) / 153
        val day = (dayOfYear - (153 * mp + 2) / 5 + 1).toInt()
        val month = (if (mp < 10) mp + 3 else mp - 9).toInt()
        return "$day ${MONTHS[month - 1]}"
    }

    /**
     * "05:11 PM" when [millis] falls on the same local day as [nowMillis], else "14 Jan, 05:11 PM",
     * so a time saved on an earlier fest day never reads as today's.
     */
    fun whenText(millis: Long, nowMillis: Long, utcOffsetMinutes: (Long) -> Int): String {
        val offset = utcOffsetMinutes(millis)
        val clock = clockText(millis, offset)
        val sameDay = localEpochDay(millis, offset) == localEpochDay(nowMillis, utcOffsetMinutes(nowMillis))
        return if (sameDay) clock else "${dateText(millis, offset)}, $clock"
    }

    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
}
