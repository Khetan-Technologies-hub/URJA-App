package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import kotlinx.serialization.Serializable

/**
 * Points from the server (#102): the caller's ledger (`getMyPointLedger`), the leaderboards
 * (`getLeaderboards`) and the tiers, ranks and point values (`getPointsConfig`), all from
 * URJA-App#101. For a Firebase athlete these replace the device ledger and the seeded rows.
 */
interface PointsRepository {
    /** True when points come from the server; the demo repository keeps its device ledger. */
    val servesServerPoints: Boolean get() = false

    /** Credits the one-time welcome bonus on the server; safe to call on every sign-in. */
    suspend fun awardWelcomeBonus() {}

    suspend fun getMyPointLedger(): PointLedgerDto = PointLedgerDto()

    suspend fun getLeaderboards(): LeaderboardsDto = LeaderboardsDto()

    suspend fun getPointsConfig(): PointsConfigDto = PointsConfigDto()
}

@Serializable
data class LedgerEntryDto(
    val id: String = "",
    val source: String = "",
    val pointsDelta: Int = 0,
    val title: String = "",
    val detail: String? = null,
    val matchId: String? = null,
    /** ISO-8601. */
    val createdAt: String? = null,
)

@Serializable
data class PointLedgerDto(
    val availablePoints: Int = 0,
    val totalPoints: Int = 0,
    val predictionsGraded: Int = 0,
    val predictionsWon: Int = 0,
    val entries: List<LedgerEntryDto> = emptyList(),
)

@Serializable
data class BoardRowDto(
    val rank: Int = 0,
    val displayName: String = "",
    val college: String? = null,
    val collegeId: String? = null,
    val totalPoints: Int = 0,
    val predictionsWon: Int = 0,
    val predictionsGraded: Int = 0,
)

@Serializable
data class CollegeRowDto(
    val rank: Int = 0,
    val collegeId: String? = null,
    val college: String = "",
    val totalPoints: Int = 0,
    val members: Int = 0,
)

@Serializable
data class MyRankDto(val rank: Int = 0, val totalPoints: Int = 0, val displayName: String = "")

@Serializable
data class LeaderboardsDto(
    val individual: List<BoardRowDto> = emptyList(),
    val colleges: List<CollegeRowDto> = emptyList(),
    val me: MyRankDto? = null,
)

@Serializable
data class RewardTierDto(val points: Int = 0, val label: String = "")

@Serializable
data class RankDto(val name: String = "", val minPoints: Int = 0)

/** `getPointsConfig`; the defaults are the server's own defaults (URJA-App#101). */
@Serializable
data class PointsConfigDto(
    val winnerPoints: Int = 100,
    val perfectSweepBonus: Int = 100,
    val venueCheckInPoints: Int = 150,
    val welcomeBonus: Int = 100,
    val registrationBonus: Int = 50,
    val rewardTiers: List<RewardTierDto> = listOf(250, 500, 800, 1200, 1500).map { RewardTierDto(it, "$it pts") },
    val ranks: List<RankDto> = listOf(RankDto("Pack Hunter", 0), RankDto("Alpha Wolf", 2000)),
)

private fun sourceOf(value: String): PointSource = PointSource.entries.firstOrNull { it.name == value } ?: PointSource.BONUS

/**
 * "19 Feb · 04:30 PM" in IST from an ISO-8601 instant, or "" when there is none. The fest runs in
 * India, so the ledger reads in its time, whatever the phone's zone.
 */
fun istLedgerLabel(iso: String?): String {
    val millis = iso?.let { parseIsoMillis(it) } ?: return ""
    val ist = millis + 330 * 60_000L
    val days = ist.floorDiv(86_400_000L)
    val minuteOfDay = (ist - days * 86_400_000L) / 60_000L
    // Civil date from days since 1970-01-01 (Howard Hinnant's algorithm).
    val z = days + 719_468
    val era = z.floorDiv(146_097)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    val hour24 = (minuteOfDay / 60).toInt()
    val minute = (minuteOfDay % 60).toInt()
    val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
    val half = if (hour24 < 12) "AM" else "PM"
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return "$day ${months[(month - 1).toInt()]} · ${hour12.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} $half"
}

/** `2027-02-19T11:00:00.000Z` → epoch millis; null when it can't be read. */
internal fun parseIsoMillis(iso: String): Long? = runCatching { kotlin.time.Instant.parse(iso).toEpochMilliseconds() }.getOrNull()

fun LedgerEntryDto.toTransaction(): PointTransaction = PointTransaction(
    id = id,
    title = title,
    source = sourceOf(source),
    pointsDelta = pointsDelta,
    timestampLabel = istLedgerLabel(createdAt),
    detail = detail.orEmpty(),
)

private fun accuracy(won: Int, graded: Int): Int = if (graded == 0) 0 else (won * 100) / graded

/**
 * The individual board as the app's rows. The server sends no uids, so the caller's row is the
 * one at their rank with their name; when they're outside the top 100 their own row is appended.
 */
fun LeaderboardsDto.toEntries(myCollege: String?): List<LeaderboardEntry> {
    val me = me
    var mine = false
    val rows = individual.mapIndexed { index, row ->
        val isMe = !mine && me != null && row.rank == me.rank && row.displayName == me.displayName
        if (isMe) mine = true
        LeaderboardEntry(
            id = "rank_${index}_${row.rank}",
            name = row.displayName,
            college = row.college ?: row.collegeId.orEmpty(),
            points = row.totalPoints,
            accuracyPercent = accuracy(row.predictionsWon, row.predictionsGraded),
            isCurrentUser = isMe,
        )
    }
    if (me == null || mine) return rows
    return rows + LeaderboardEntry("rank_me", me.displayName, myCollege.orEmpty(), me.totalPoints, 0, isCurrentUser = true)
}

fun LeaderboardsDto.toCollegeStandings(myCollege: String?): List<CollegeStanding> = colleges.map {
    CollegeStanding(
        college = it.college,
        totalPoints = it.totalPoints,
        participantsCount = it.members,
        isUserCollege = myCollege != null && it.college.equals(myCollege, ignoreCase = true),
    )
}
