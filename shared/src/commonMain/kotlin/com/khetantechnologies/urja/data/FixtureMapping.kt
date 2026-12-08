package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.BonusQuestionKind
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PredictionBonusQuestion
import kotlinx.serialization.Serializable

/**
 * Wire shapes of the `getMatches` callable (#93); see `MatchRecord` in `functions/src/matches.ts`.
 * The server validates every fixture, so these mirror its required fields; optional fields have
 * defaults so a newer server that adds fields, or omits optional ones, still decodes.
 */
@Serializable
data class FixtureListDto(val matches: List<FixtureDto> = emptyList())

@Serializable
data class FixtureDto(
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
    val status: String,
    val isStreamed: Boolean,
    val streamChannel: String,
    val streamViewers: Int,
    val lockedAtLabel: String? = null,
    val kickoffAt: Long? = null,
    val officialWinner: String? = null,
    val bonusQuestions: List<BonusQuestionDto> = emptyList(),
)

@Serializable
data class BonusQuestionDto(
    val id: String,
    val kind: String,
    val prompt: String,
    val pointsReward: Int,
    val options: List<String>,
    val officialAnswer: String? = null,
)

/** Maps the server's status names to [MatchStatus]; null for a status this build doesn't know. */
internal fun matchStatusOf(wire: String): MatchStatus? = when (wire) {
    "UPCOMING" -> MatchStatus.UPCOMING
    "LIVE" -> MatchStatus.LIVE
    "COMPLETED" -> MatchStatus.COMPLETED
    else -> null
}

private fun BonusQuestionDto.toModel(): PredictionBonusQuestion? {
    val kind = BonusQuestionKind.entries.firstOrNull { it.name == kind } ?: return null
    return PredictionBonusQuestion(
        id = id,
        kind = kind,
        prompt = prompt,
        pointsReward = pointsReward,
        options = options,
        officialAnswer = officialAnswer,
    )
}

/**
 * One fixture as a [FestMatch], or null when its status is unknown to this build (a fixture we
 * can't place in the schedule is skipped rather than shown wrongly). Bonus questions of an
 * unknown kind are dropped for the same reason.
 */
fun FixtureDto.toFestMatch(): FestMatch? {
    val status = matchStatusOf(status) ?: return null
    return FestMatch(
        id = id,
        sport = sport,
        stage = stage,
        dayNumber = dayNumber,
        dayLabel = dayLabel,
        startTimeLabel = startTimeLabel,
        countdownLabel = countdownLabel,
        clockOrDetail = clockOrDetail,
        venueId = venueId,
        venueName = venueName,
        teamA = teamA,
        teamAShort = teamAShort,
        teamB = teamB,
        teamBShort = teamBShort,
        scoreA = scoreA,
        scoreB = scoreB,
        status = status,
        isStreamed = isStreamed,
        streamChannel = streamChannel,
        streamViewers = streamViewers,
        lockedAtLabel = lockedAtLabel,
        officialWinner = officialWinner,
        bonusQuestions = bonusQuestions.mapNotNull { it.toModel() },
        kickoffAtMillis = kickoffAt?.takeIf { it > 0 },
    )
}

/**
 * The fixtures in schedule order: by day, then kickoff (untimed fixtures last within their day),
 * then ID so the order is stable.
 */
fun FixtureListDto.toFestMatches(): List<FestMatch> =
    matches.mapNotNull { it.toFestMatch() }
        .sortedWith(
            compareBy<FestMatch> { it.dayNumber }
                .thenBy { it.kickoffAtMillis ?: Long.MAX_VALUE }
                .thenBy { it.id },
        )
