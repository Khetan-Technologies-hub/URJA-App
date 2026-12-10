package com.khetantechnologies.urja.ui.content

import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.UrjaAppStore

/*
 * The design file's sample engagement content (passport stamps, ticket stubs, crowd split, hype)
 * is for the demo athlete only. A signed-in Firebase athlete sees real values, or nothing, never
 * invented ones: a new account must not show verified check-ins or tickets it never had.
 */

/** True for the demo athlete, who keeps the sample showcase. */
val UrjaAppStore.showsSampleShowcase: Boolean
    get() = !isServerSession

/**
 * The 4-Era passport. A Firebase athlete has no stamps until stamps are recorded on the server, so
 * each era shows how to earn it instead of a sample venue marked verified.
 */
fun UrjaAppStore.passportStamps(): List<FestShowcase.PassportStamp> =
    if (showsSampleShowcase) {
        FestShowcase.stamps
    } else {
        UrjaEra.entries.map { era ->
            FestShowcase.PassportStamp(
                era = era,
                venue = "",
                verified = false,
                lockedHint = "Check in at ${article(era.title)} ${era.title} match to stamp it.",
            )
        }
    }

/** "an" before a vowel sound (AADI), "a" otherwise (VIRASAT). */
private fun article(word: String): String = if (word.firstOrNull()?.uppercaseChar()?.let { it in "AEIOU" } == true) "an" else "a"

/** Ticket stubs: the demo athlete's samples; none for a Firebase athlete until ticketing exists. */
fun UrjaAppStore.ticketStubs(): List<FestShowcase.TicketStub> =
    if (showsSampleShowcase) FestShowcase.ticketStubs else emptyList()

/** The crowd's pick split (home %, away %), or null when there's no real data to show. */
fun UrjaAppStore.crowdSplit(): Pair<Int, Int>? =
    if (showsSampleShowcase) FestShowcase.HOME_PICK_PERCENT to FestShowcase.AWAY_PICK_PERCENT else null

/** How many loaded fixtures fall in [era]'s fest days, by the app's day → era rule [eraForDay]. */
fun eraMatchCount(matches: List<FestMatch>, era: UrjaEra, eraForDay: (Int) -> UrjaEra): Int =
    matches.count { eraForDay(it.dayNumber) == era }

/** "1.2K", "940" or null: the match's own viewer count, never an invented one. */
fun viewersLabel(match: FestMatch): String? = match.streamViewers.takeIf { it > 0 }?.let { viewers ->
    if (viewers >= 1000) {
        val tenths = viewers / 100
        if (tenths % 10 == 0) "${tenths / 10}K" else "${tenths / 10}.${tenths % 10}K"
    } else {
        viewers.toString()
    }
}
