package com.khetantechnologies.urja.model

/*
 * The organisers' fest content (#107), stored by the admin content callables (#106):
 * `festConfig/current` and `eraContent/{era}`. Demo sessions use [DemoFestContent], which is
 * labelled as sample; Firebase users see only what the server publishes.
 */

data class FestDay(val dayNumber: Int, val date: String, val era: UrjaEra)

data class FestConfig(
    val editionLabel: String,
    val hostInstitution: String,
    val festStartAtMillis: Long,
    val festEndAtMillis: Long,
    val days: List<FestDay>,
) {
    /** The era of a fest day, or null when the day isn't in the schedule. */
    fun eraForDay(dayNumber: Int): UrjaEra? = days.firstOrNull { it.dayNumber == dayNumber }?.era

    /** "FEB 18 – 22" (or "FEB 28 – MAR 2") from the first and last day's dates. */
    val datesLabel: String
        get() {
            val first = days.firstOrNull()?.date ?: return ""
            val last = days.last().date
            val (_, m1, d1) = first.split("-").map { it.toInt() }
            val (_, m2, d2) = last.split("-").map { it.toInt() }
            val start = "${MONTHS[m1 - 1]} $d1"
            return when {
                first == last -> start
                m1 == m2 -> "$start – $d2"
                else -> "$start – ${MONTHS[m2 - 1]} $d2"
            }
        }

    private companion object {
        val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
    }
}

/** What the era hero's main button does (server `primaryCta`). */
enum class PrimaryCta(val label: String) {
    TICKET("Claim Free Ticket"),
    WATCH_LIVE("Watch Live"),
    PREDICT("Predict & Win"),
    NONE(""),
}

data class KeyMomentContent(val label: String, val iconKey: String)

data class EraContent(
    val era: UrjaEra,
    val heroTitle: String,
    /** When set, the hero's venue, kickoff and live state come from this match. */
    val heroMatchId: String? = null,
    val heroVenueText: String? = null,
    val heroKickoffText: String? = null,
    val primaryCta: PrimaryCta = PrimaryCta.NONE,
    val rewardText: String? = null,
    val keyMoments: List<KeyMomentContent> = emptyList(),
)

/** The hero card as shown: [EraContent] with its hero match applied. */
data class EraHero(
    val era: UrjaEra,
    val title: String,
    val venue: String,
    val kickoff: String,
    val primary: PrimaryCta,
    val trailing: String,
    val live: Boolean,
    val matchId: String?,
)

fun EraContent.toHero(matches: List<FestMatch>): EraHero {
    val match = heroMatchId?.let { id -> matches.firstOrNull { it.id == id } }
    return EraHero(
        era = era,
        title = heroTitle,
        venue = match?.venueName ?: heroVenueText.orEmpty(),
        kickoff = match?.let { listOf(it.dayLabel, it.startTimeLabel).filter(String::isNotBlank).joinToString(", ") }
            ?: heroKickoffText.orEmpty(),
        primary = primaryCta,
        trailing = rewardText.orEmpty(),
        live = match?.status == MatchStatus.LIVE,
        matchId = match?.id,
    )
}

/** Sample fest content for the demo athlete: the values the app used to hard-code. */
object DemoFestContent {
    val config = FestConfig(
        editionLabel = "11TH EDITION (SAMPLE)",
        hostInstitution = "TIET PATIALA",
        // Feb 18 18:00 IST → Feb 22 23:59 IST, 2027.
        festStartAtMillis = 1_802_953_800_000L,
        festEndAtMillis = 1_803_320_999_000L,
        days = listOf(
            FestDay(1, "2027-02-18", UrjaEra.AADI),
            FestDay(2, "2027-02-19", UrjaEra.VIRASAT),
            FestDay(3, "2027-02-20", UrjaEra.UDAAN),
            FestDay(4, "2027-02-21", UrjaEra.VIJAY),
            FestDay(5, "2027-02-22", UrjaEra.VIJAY),
        ),
    )

    private val moments = listOf(
        KeyMomentContent("Sixer 15s", "fire"),
        KeyMomentContent("71' Goal", "football"),
        KeyMomentContent("100m Dash", "sprint"),
        KeyMomentContent("Q3 Dunk", "football"),
        KeyMomentContent("Torch Relay", "fire"),
    )

    val eras: Map<UrjaEra, EraContent> = listOf(
        EraContent(UrjaEra.AADI, "Opening Ceremony:\nThe Torch of Aadi", null, "Main Athletics Track", "Feb 18, 06:00 PM", PrimaryCta.TICKET, "+150 🪙 Check-In", moments),
        EraContent(UrjaEra.VIRASAT, "Kabaddi Nationals:\nLegacy on the Mat", null, "Main Cricket Oval", "Feb 19, 05:00 PM", PrimaryCta.TICKET, "+200 🪙 Check-In", moments),
        EraContent(UrjaEra.UDAAN, "Live Tonight:\nUDAAN Kickoff", null, "Indoor Complex", "Feb 20, 07:00 PM", PrimaryCta.WATCH_LIVE, "+100 🪙 Check-In", moments),
        EraContent(UrjaEra.VIJAY, "Finals:\nVijay Showdown", null, "Main Stadium", "Feb 22, 06:30 PM", PrimaryCta.PREDICT, "+300 🪙 Check-In", moments),
    ).associateBy { it.era }
}
