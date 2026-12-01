package com.khetantechnologies.urja.ui.content

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.ui.graphics.vector.ImageVector
import com.khetantechnologies.urja.model.UrjaEra

/**
 * Presentation fixtures for the surfaces the design file writes as fixed copy — key moments,
 * the passport stamps, the ticket wallet stubs, the notification feed and the rank ladder.
 *
 * Everything that exists in the domain (points, ledger, matches, goodies, check-ins) is read
 * from [com.khetantechnologies.urja.state.UrjaAppStore]; only the mockup's editorial content
 * lives here.
 */
object FestShowcase {

    val edition = "11TH EDITION • TIET"

    /** Matches carry a day, not an era; the four fest days walk the four eras in order. */
    fun eraForDay(dayNumber: Int): UrjaEra = when (dayNumber) {
        1 -> UrjaEra.AADI
        2 -> UrjaEra.VIRASAT
        3 -> UrjaEra.UDAAN
        else -> UrjaEra.VIJAY
    }

    data class KeyMoment(val label: String, val icon: ImageVector)

    val keyMoments = listOf(
        KeyMoment("Sixer 15s", Icons.Outlined.LocalFireDepartment),
        KeyMoment("71' Goal", Icons.Outlined.SportsSoccer),
        KeyMoment("100m Dash", Icons.Outlined.NorthEast),
        KeyMoment("Q3 Dunk", Icons.Outlined.SportsSoccer),
        KeyMoment("Torch Relay", Icons.Outlined.LocalFireDepartment),
    )

    data class PassportStamp(
        val era: UrjaEra,
        val venue: String,
        val verified: Boolean,
        val lockedHint: String? = null,
    )

    val stamps = listOf(
        PassportStamp(UrjaEra.AADI, "Kabaddi Arena", verified = true),
        PassportStamp(UrjaEra.VIRASAT, "Main Cricket Oval", verified = true),
        PassportStamp(UrjaEra.UDAAN, "Indoor Complex", verified = true),
        PassportStamp(
            era = UrjaEra.VIJAY,
            venue = "",
            verified = false,
            lockedHint = "Attend 1 Era 4 match offline to unlock +300 🪙 Bonus",
        ),
    )

    data class TicketStub(
        val code: String,
        val title: String,
        val where: String,
        val statusLabel: String,
        val active: Boolean,
        val matchId: String,
    )

    val ticketStubs = listOf(
        TicketStub("#URJ-4092", "Cricket Semis", "Zone B • Main Stadium", "Active • Ready for Check-In", true, "m_cric_live"),
        TicketStub("#URJ-3814", "Basketball Finals", "Court A • Indoor Complex", "Verified +150 🪙", false, "m_bball_up"),
    )

    data class NotificationItem(
        val label: String,
        val body: String,
        val timeLabel: String,
        val icon: ImageVector,
        val tone: Tone,
    )

    enum class Tone { DARK, SUCCESS, GOLD }

    val notifications = listOf(
        NotificationItem(
            label = "15M KICKOFF ALERT",
            body = "Football Semis starts in 15 mins at Ground 2 — Tap for Arena Map route.",
            timeLabel = "2m ago",
            icon = Icons.Outlined.Schedule,
            tone = Tone.DARK,
        ),
        NotificationItem(
            label = "PREDICTION WON",
            body = "Your pick TIET Wolves won! +100 URJA Coins added to your wallet.",
            timeLabel = "18m ago",
            icon = Icons.Outlined.EmojiEvents,
            tone = Tone.SUCCESS,
        ),
        NotificationItem(
            label = "ERA STAMP UNLOCKED",
            body = "You stamped ERA 2: VIRASAT! 1 Era left to complete your Digital Passport.",
            timeLabel = "1h ago",
            icon = Icons.Outlined.CheckCircle,
            tone = Tone.GOLD,
        ),
    )

    /** Rank ladder written in the banner: 1,450 coins sits 550 short of Alpha Wolf. */
    const val RANK_NAME = "Pack Hunter"
    const val RANK_TIER_LABEL = "PACK HUNTER • TIER 2"
    const val NEXT_RANK_NAME = "Alpha Wolf"
    const val NEXT_RANK_POINTS = 2_000

    data class EarnRule(val points: String, val label: String)

    val waysToEarn = listOf(
        EarnRule("+150 🪙", "Offline Match Check-In"),
        EarnRule("+100 🪙", "Correct Prediction"),
        EarnRule("+50 🪙", "Fun-Zone QR Checkpoint"),
    )

    /** Crowd split shown under the prediction card; matches the cheers seeded in the store. */
    const val HOME_PICK_PERCENT = 64
    const val AWAY_PICK_PERCENT = 36

    const val HYPE_PERCENT = 78
    const val STREAM_VIEWERS = "1.2K"

    /**
     * Editorial hero card on Arena Hub. Venue and kickoff are separate fields: the card sets the
     * venue as the eyebrow and the kickoff in tabular mono, so neither has to be sliced back out
     * of a joined string.
     */
    data class HeroCard(
        val era: UrjaEra,
        val title: String,
        val venue: String,
        val kickoff: String,
        val primary: String,
        val trailing: String,
        val live: Boolean,
    ) {
        /** The joined form, for any surface that still wants one line. */
        val meta: String get() = "$venue • $kickoff"
    }

    val heroes = listOf(
        HeroCard(
            era = UrjaEra.AADI,
            title = "Opening Ceremony:\nThe Torch of Aadi",
            venue = "Main Athletics Track",
            kickoff = "Nov 26, 06:00 PM",
            primary = "Claim Free Ticket",
            trailing = "+150 🪙 Check-In",
            live = false,
        ),
        HeroCard(
            era = UrjaEra.VIRASAT,
            title = "Inter-Varsity\nBasketball Finals",
            venue = "Indoor Sports Complex",
            kickoff = "Live Q3",
            primary = "Watch Live",
            trailing = "64 - 59",
            live = true,
        ),
    )
}
