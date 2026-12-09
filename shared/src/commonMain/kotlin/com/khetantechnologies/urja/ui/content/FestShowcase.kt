package com.khetantechnologies.urja.ui.content

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.compositionLocalOf
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.state.defaultEraForDay
import com.khetantechnologies.urja.model.NotificationCategory

/**
 * Presentation fixtures for the surfaces the design file writes as fixed copy — key moments,
 * the passport stamps, the ticket wallet stubs, the notification feed and the rank ladder.
 *
 * Everything that exists in the domain (points, ledger, matches, goodies, check-ins) is read
 * from [com.khetantechnologies.urja.state.UrjaAppStore]; only the mockup's editorial content
 * lives here.
 */
/** The era of a fest day for screens without the store; `App` provides `store::eraForDay` (#107). */
val LocalEraForDay = compositionLocalOf<(Int) -> UrjaEra> { ::defaultEraForDay }

object FestShowcase {

    /** The icon for a key moment's `iconKey` (#107); unknown keys get a neutral icon. */
    fun keyMomentIcon(iconKey: String): ImageVector = when (iconKey) {
        "fire", "torch", "flame" -> Icons.Outlined.LocalFireDepartment
        "football", "goal", "ball", "soccer" -> Icons.Outlined.SportsSoccer
        "sprint", "run", "arrow" -> Icons.Outlined.NorthEast
        "trophy", "win" -> Icons.Outlined.EmojiEvents
        else -> Icons.Outlined.CheckCircle
    }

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
        val era: UrjaEra = UrjaEra.VIRASAT,
    )

    val ticketStubs = listOf(
        TicketStub("#URJ-4092", "Cricket Semis", "Zone B • Main Stadium", "Active • Ready for Check-In", true, "m_cric_live", UrjaEra.VIRASAT),
        TicketStub("#URJ-3814", "Basketball Finals", "Court A • Indoor Complex", "Verified +150 🪙", false, "m_bball_up", UrjaEra.UDAAN),
    )

    data class NotificationItem(
        val id: String,
        val label: String,
        val body: String,
        val timeLabel: String,
        val icon: ImageVector,
        val tone: Tone,
        val category: NotificationCategory,
        val matchId: String? = null,
    )

    enum class Tone { DARK, SUCCESS, GOLD }

    val notifications = listOf(
        NotificationItem(
            id = "kickoff-alert",
            label = "15M KICKOFF ALERT",
            body = "Football Quarter-Final 2 starts in 15 mins. Tap for match details.",
            timeLabel = "2m ago",
            icon = Icons.Outlined.Schedule,
            tone = Tone.DARK,
            category = NotificationCategory.MATCH_STARTING,
            matchId = "m_foot_up",
        ),
        NotificationItem(
            id = "live-score-update",
            label = "LIVE SCORE UPDATE",
            body = "Cricket Quarter-Final 1: TIET Patiala 164/4, PEC Chandigarh 138/6 (16.4 ov).",
            timeLabel = "now",
            icon = Icons.Outlined.LocalFireDepartment,
            tone = Tone.DARK,
            category = NotificationCategory.LIVE_UPDATE,
            matchId = "m_cric_live",
        ),
        NotificationItem(
            id = "prediction-won",
            label = "PREDICTION WON",
            body = "Your pick TIET Patiala won against LNMIIT Jaipur! +100 URJA Coins added.",
            timeLabel = "18m ago",
            icon = Icons.Outlined.EmojiEvents,
            tone = Tone.SUCCESS,
            category = NotificationCategory.RESULT_POSTED,
            matchId = "m_foot_done",
        ),
        NotificationItem(
            id = "era-stamp-unlocked",
            label = "ERA STAMP UNLOCKED",
            body = "You stamped ERA 2: VIRASAT! 1 Era left to complete your Digital Passport.",
            timeLabel = "1h ago",
            icon = Icons.Outlined.CheckCircle,
            tone = Tone.GOLD,
            category = NotificationCategory.POINTS_AWARDED,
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
}
