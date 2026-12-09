package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.UserPrediction
import kotlinx.serialization.Serializable

/** Request body of the `savePrediction` callable (#100). No uid: the server takes it from Auth. */
@Serializable
data class SavePredictionRequest(
    val matchId: String,
    val pickedWinner: String,
    val bonusAnswers: Map<String, String> = emptyMap(),
)

/** One prediction as `savePrediction` and `getMyPredictions` return it. */
@Serializable
data class PredictionDto(
    val matchId: String,
    val pickedWinner: String,
    val bonusAnswers: Map<String, String> = emptyMap(),
    /** ISO-8601 server time of the last save. */
    val savedAt: String? = null,
)

@Serializable
data class SavePredictionResponse(val prediction: PredictionDto)

@Serializable
data class PredictionListDto(val predictions: List<PredictionDto> = emptyList())

/** The label shown under a saved pick. Grading fields stay at their defaults until #101 grades it. */
fun PredictionDto.toUserPrediction(): UserPrediction = UserPrediction(
    matchId = matchId,
    pickedWinner = pickedWinner,
    bonusAnswers = bonusAnswers,
    savedAtLabel = SAVED_ON_SERVER_LABEL,
)

const val SAVED_ON_SERVER_LABEL = "Saved to your account"

/**
 * What the athlete reads when a save fails. The server's own text is used for refusals it explains
 * (locked, not one of the teams, unknown answer); anything else gets a plain retry message.
 */
fun predictionRefusalMessage(code: String, serverMessage: String?): String = when (code) {
    "FAILED_PRECONDITION", "INVALID_ARGUMENT", "NOT_FOUND" ->
        serverMessage?.takeIf { it.isNotBlank() } ?: "The server didn't accept this prediction."
    "UNAUTHENTICATED" -> "Your session has ended. Sign in again to save predictions."
    "UNAVAILABLE", "DEADLINE_EXCEEDED" -> "No Internet. Your prediction wasn't saved. Try again."
    else -> "Your prediction wasn't saved. Try again."
}
