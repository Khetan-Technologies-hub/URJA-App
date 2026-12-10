package com.khetantechnologies.urja.model

import kotlinx.serialization.Serializable

/**
 * The four chronological chapters of URJA 2027 — "The Evolution of Indian Sports".
 */
enum class UrjaEra(
    val chapterNumber: Int,
    val chapterLabel: String,
    val title: String,
    val subtitle: String,
    val navLabel: String,
    val tagline: String,
) {
    AADI(
        chapterNumber = 1,
        chapterLabel = "CHAPTER I",
        title = "AADI",
        subtitle = "The Origin",
        navLabel = "AADI",
        tagline = "Where India's sporting culture began — wrestling, archery, kalaripayattu & chaturanga.",
    ),
    VIRASAT(
        chapterNumber = 2,
        chapterLabel = "CHAPTER II",
        title = "VIRASAT",
        subtitle = "The Legacy",
        navLabel = "VIRASAT",
        tagline = "Traditions passed down — kabaddi, kho-kho, mallakhamb, kushti & hockey's golden era.",
    ),
    UDAAN(
        chapterNumber = 3,
        chapterLabel = "CHAPTER III",
        title = "UDAAN",
        subtitle = "The Transformation",
        navLabel = "UDAAN",
        tagline = "From traditional fields to world arenas — schedule, live scores, venues & live streams.",
    ),
    VIJAY(
        chapterNumber = 4,
        chapterLabel = "CHAPTER IV",
        title = "VIJAY",
        subtitle = "The Future",
        navLabel = "VIJAY",
        tagline = "Next-gen champions — predictions, venue check-ins, personal points, leaderboards & goodies.",
    ),
}

/**
 * Typed route stack (E0.5). Every screen can be addressed directly by route object / ID.
 *
 * The signed-in app always has a tab root ([isTabRoot]) at the bottom of the stack. Full screens
 * replace the tab area; overlays ([isOverlay]) are drawn on top of the nearest screen below them.
 * [Intro] and [Welcome] belong to the signed-out gate and are never pushed by the signed-in app.
 */
sealed interface UrjaRoute {
    data object Intro : UrjaRoute
    data object Welcome : UrjaRoute
    data object Hub : UrjaRoute
    data object Schedule : UrjaRoute
    data object Live : UrjaRoute
    data object Rewards : UrjaRoute
    data class SportDetail(val sportId: String) : UrjaRoute
    data class LegendDetail(val legendId: String) : UrjaRoute
    data class MatchDetail(val matchId: String) : UrjaRoute
    data class VenueDetail(val venueId: String) : UrjaRoute
    data class LiveStream(val matchId: String) : UrjaRoute
    data class PredictMatch(val matchId: String) : UrjaRoute
    data class VenueCheckIn(val matchId: String) : UrjaRoute
    data object Profile : UrjaRoute
    data class EraDetail(val era: UrjaEra) : UrjaRoute
    data object ProfileEdit : UrjaRoute

    /** One of the bottom sheets: notifications, ticket stub or offline verification. */
    data class Sheet(val modal: FestModal) : UrjaRoute
}

/** True for the five bottom-tab destinations, which sit at the bottom of the stack. */
val UrjaRoute.isTabRoot: Boolean
    get() = this == UrjaRoute.Hub || this == UrjaRoute.Schedule || this == UrjaRoute.Live ||
        this == UrjaRoute.Rewards || this == UrjaRoute.Profile

/** True for popups and sheets, which are drawn over the screen below them instead of replacing it. */
val UrjaRoute.isOverlay: Boolean
    get() = this is UrjaRoute.SportDetail || this is UrjaRoute.LegendDetail ||
        this is UrjaRoute.VenueDetail || this is UrjaRoute.Sheet

/**
 * Single source of truth for all scoring & verification thresholds (E4.3).
 */
object PointsConfig {
    const val WINNER_POINTS = 100          // Required pick (lowest)
    const val MARGIN_POINTS = 150          // Optional harder question
    const val TOP_PERFORMER_POINTS = 200   // Optional hardest question
    const val PERFECT_SWEEP_BONUS = 100    // Bonus when all questions for a match are correct
    const val VENUE_CHECKIN_POINTS = 150   // Verified live stadium attendance
    const val SIGNUP_WELCOME_POINTS = 100  // Welcome bonus on account creation
    const val REGISTRATION_BONUS = 50      // Bonus on registering an event
    const val VENUE_GEOFENCE_METERS = 150  // Max allowed GPS radius for venue check-in
    const val MAX_CHECKINS_PER_DAY = 5
}

enum class SportCategory(val label: String) {
    ALL("All"),
    TRADITIONAL("Traditional"),
    MODERN("Modern"),
}

enum class MatchStatus(val label: String) {
    UPCOMING("UPCOMING"),
    LIVE("LIVE"),
    COMPLETED("FINAL"),
}

@Serializable
enum class RegistrationStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
}

@Serializable
enum class BonusQuestionKind {
    WINNING_MARGIN,
    TOP_PERFORMER,
}

@Serializable
enum class PointSource(val label: String) {
    PREDICTION("Prediction"),
    ATTENDANCE("Venue Check-In"),
    BONUS("Bonus"),
    REDEMPTION("Redemption"),
    /** Server ledger sources (#101/#102). */
    REFUND("Refund"),
    ADJUSTMENT("Adjustment"),
}

@Serializable
enum class CheckInStatus(val label: String) {
    PENDING("Pending Verification"),
    VERIFIED("Verified"),
    DECLINED("Declined"),
}

@Serializable
data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val college: String,
    val rollNumber: String,
    val sportsOfInterest: List<String>,
    val passCode: String,
    val branch: String = "",
    val phone: String = "",
    /** False until the athlete has filled the mandatory roll number / branch / college / phone form. */
    val profileComplete: Boolean = false,
    /**
     * The `colleges` document the athlete picked, or [OTHER_COLLEGE_ID]. Blank for profiles saved
     * before #105, which only have free-text [college]; those athletes are asked to pick one.
     */
    val collegeId: String = "",
) {
    /**
     * The flag alone is not enough: documents written by older builds carry placeholder values
     * such as `URJ27-XXXX` / `URJA 2027`. Those must never count as a completed profile.
     */
    val hasCompletedProfile: Boolean
        get() = profileComplete &&
            rollNumber.isNotBlank() &&
            !rollNumber.startsWith("URJ27-") &&
            branch.isNotBlank() &&
            college.isNotBlank() &&
            college != "URJA 2027" &&
            phone.length == 10 &&
            phone.all { it.isDigit() }
}

data class HeritageSport(
    val id: String,
    val era: UrjaEra,
    val name: String,
    val traditionalTitle: String,
    val period: String,
    val originRegion: String,
    val summary: String,
    val historyStory: String,
    val howItIsPlayed: String,
    val urjaFormatAndRules: List<String>,
    val iconKey: String,
    val linkedSportName: String,
)

data class SportEvent(
    val id: String,
    val name: String,
    val sport: String,
    val category: SportCategory,
    val eraLink: UrjaEra,
    val rulesSummary: String,
    val minTeamSize: Int,
    val maxTeamSize: Int,
    val scheduleLabel: String,
    val venueId: String,
    val venueName: String,
    val prizePool: String,
    val slotsTaken: Int,
    val maxSlots: Int,
    val registrationOpen: Boolean = true,
)

@Serializable
data class EventRegistration(
    val id: String,
    val eventId: String,
    val eventName: String,
    val teamName: String,
    val captainContact: String,
    val members: List<String>,
    val status: RegistrationStatus,
    val submittedAtLabel: String,
)

data class LegendProfile(
    val id: String,
    val name: String,
    val sport: String,
    val eraYears: String,
    val headline: String,
    val story: String,
    val keyStats: List<String>,
    val quote: String,
    val imageDescription: String,
    /** An https portrait from the organisers (#107); [imageDescription] is its accessibility text. */
    val imageUrl: String? = null,
    /** The era screen that lists this legend (#107); null lists it under VIRASAT, the legacy chapter. */
    val era: UrjaEra? = null,
)

data class PastEdition(
    val year: Int,
    val tagline: String,
    val championCollege: String,
    val runnerUpCollege: String,
    val collegesCount: Int,
    val athletesCount: Int,
    val highlights: List<String>,
)

data class TransformationMilestone(
    val id: String,
    val year: String,
    val title: String,
    val detail: String,
)

data class FutureChampion(
    val id: String,
    val name: String,
    val discipline: String,
    val badge: String,
    val achievement: String,
)

@Serializable
data class PredictionBonusQuestion(
    val id: String,
    val kind: BonusQuestionKind,
    val prompt: String,
    val pointsReward: Int,
    val options: List<String>,
    val officialAnswer: String? = null,
)

/** Serializable so a signed-in athlete's last fixtures can be kept on the device (offline). */
@Serializable
data class FestMatch(
    val id: String,
    val sport: String,
    val stage: String,
    val dayNumber: Int,
    val dayLabel: String,
    val startTimeLabel: String,
    val countdownLabel: String,
    val clockOrDetail: String,
    val venueId: String,
    val venueName: String,
    val teamA: String,
    val teamAShort: String,
    val teamB: String,
    val teamBShort: String,
    val scoreA: String,
    val scoreB: String,
    val status: MatchStatus,
    val isStreamed: Boolean,
    val streamChannel: String,
    val streamViewers: Int,
    val lockedAtLabel: String? = null,
    val officialWinner: String? = null,
    val bonusQuestions: List<PredictionBonusQuestion> = emptyList(),
    /**
     * Kickoff in epoch milliseconds, from the server (#93). When set, the countdown and lock
     * text are computed from it ([com.khetantechnologies.urja.util.MatchTiming]); demo matches
     * leave it null and keep [countdownLabel] / [lockedAtLabel].
     */
    val kickoffAtMillis: Long? = null,
)

@Serializable
data class UserPrediction(
    val matchId: String,
    val pickedWinner: String,
    val bonusAnswers: Map<String, String>,
    val savedAtLabel: String,
    val isGraded: Boolean = false,
    val pointsAwarded: Int = 0,
    val perfectSweepEarned: Boolean = false,
    val gradingBreakdown: List<String> = emptyList(),
)

data class VenueInfo(
    val id: String,
    val name: String,
    val campusZone: String,
    val coordinatesLabel: String,
    val sportsHosted: List<String>,
    val capacity: Int,
    /** Street address from the server (#105); demo venues carry a labelled sample address. */
    val addressText: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    /** The organisers' own map link, when they set one; otherwise built from [lat]/[lng]. */
    val mapsUrl: String? = null,
) {
    /** A map link for the venue, or null when it has no coordinates. */
    val mapLink: String?
        get() = mapsUrl?.takeIf { it.isNotBlank() }
            ?: if (lat != null && lng != null) "https://www.google.com/maps/search/?api=1&query=$lat,$lng" else null
}

/** A participating college from the server's `colleges` catalogue (#105). */
data class CollegeInfo(
    val id: String,
    val name: String,
    val shortName: String,
    val city: String,
)

/** `UserProfile.collegeId` when the athlete's college isn't in the list ("Other", spec §11 Q10). */
const val OTHER_COLLEGE_ID = "other"

@Serializable
data class VenueCheckInRecord(
    val matchId: String,
    val venueId: String,
    val venueName: String,
    val photoSourceLabel: String,
    val distanceMeters: Int,
    val status: CheckInStatus,
    val pointsAwarded: Int,
    val note: String,
    val timestampLabel: String,
)

@Serializable
data class PointTransaction(
    val id: String,
    val title: String,
    val source: PointSource,
    val pointsDelta: Int,
    val timestampLabel: String,
    val detail: String,
)

data class LeaderboardEntry(
    val id: String,
    val name: String,
    val college: String,
    val points: Int,
    val accuracyPercent: Int,
    val isCurrentUser: Boolean = false,
)

data class CollegeStanding(
    val college: String,
    val totalPoints: Int,
    val participantsCount: Int,
    val isUserCollege: Boolean = false,
)

@Serializable
data class GoodieItem(
    val id: String,
    val name: String,
    val description: String,
    val pointsCost: Int,
    val stock: Int,
    val tag: String,
    val pickupDesk: String,
)

@Serializable
data class RedeemedVoucher(
    val id: String,
    val goodieId: String,
    val goodieName: String,
    val code: String,
    val pointsSpent: Int,
    val pickupDesk: String,
    val redeemedAtLabel: String,
)

@Serializable
data class NotificationPrefs(
    val matchStarting: Boolean = true,
    val resultsPosted: Boolean = true,
    val liveStreams: Boolean = true,
    val pointsAwarded: Boolean = true,
)

enum class NotificationCategory {
    MATCH_STARTING,
    LIVE_UPDATE,
    RESULT_POSTED,
    POINTS_AWARDED,
}


fun formatPoints(value: Int): String {
    val negative = value < 0
    val digits = (if (negative) -value else value).toString()
    val sb = StringBuilder()
    var count = 0
    for (i in digits.length - 1 downTo 0) {
        sb.append(digits[i])
        count++
        if (count % 3 == 0 && i != 0) sb.append(',')
    }
    if (negative) sb.append('-')
    return sb.reverse().toString()
}
