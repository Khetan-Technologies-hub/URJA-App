package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.auth.GoogleSignInResult
import com.khetantechnologies.urja.auth.launchGoogleSignIn
import com.khetantechnologies.urja.model.BonusQuestionKind
import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.EventRegistration
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.PredictionBonusQuestion
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueCheckInRecord
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Firebase-backed implementation of the URJA repository contracts.
 *
 * - Auth: Google Sign-In only (via Firebase Authentication).
 * - Catalog / matches / engagement: reuses the curated demo seed data.
 * - User state: client-writable preferences only. Points, registrations, check-ins, goodies and
 *   redemptions use authenticated server callables.
 */

class FirebaseUrjaRepository :
    DemoUrjaRepository(),
    UserStateRepository,
    PredictionRepository,
    PointsRepository,
    RewardsRepository,
    ProfileRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val users get() = Firebase.firestore.collection("users")

    override suspend fun signInWithGoogle(): Result<UserProfile> {
        val googleResult = launchGoogleSignIn()
        val google = googleResult.getOrElse { return Result.failure(it) }
        return try {
            val authResult = Firebase.auth.signInWithCredential(
                GoogleAuthProvider.credential(google.idToken, google.accessToken),
            )
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-in did not return a user."))
            val uid = user.uid
            val snapshot = users.document(uid).get()
            val profileJson = snapshot.get("profileJson") as? String
            val hasStructuredProfile = (snapshot.get("name") as? String) != null
            if (!hasStructuredProfile && profileJson == null) {
                // Brand-new athlete: create the profile; the server issues any welcome points.
                val profile = UserProfile(
                    id = uid,
                    name = user.displayName ?: user.email?.substringBefore("@") ?: "Athlete",
                    email = (user.email ?: "").trim().lowercase(),
                    college = "",
                    rollNumber = "",
                    sportsOfInterest = listOf("Cricket"),
                    passCode = "URJA27-${(user.displayName ?: "ATH").uppercase().filter { it.isLetter() }.take(4).ifEmpty { "ATH" }}${(uid.hashCode() and 0xFFF) % 900 + 100}",
                )
                // Structured write through the same path used for profile edits.
                runCatching { saveProfile(profile) }
                cacheProfile(profile)
                awardWelcomeBonus()
                Result.success(profile)
            } else {
                val profile = loadProfile(uid, user.displayName, user.email)
                // Normalize older documents so every field also exists at the top level
                // (instead of only inside the profileJson string).
                runCatching { saveProfile(profile) }
                cacheProfile(profile)
                awardWelcomeBonus()
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UserStatePersistenceException) {
            Result.failure(e)
        } catch (e: Exception) {
            val message = e.message?.lowercase().orEmpty()
            if (message.contains("network") || message.contains("unable to resolve host") ||
                message.contains("timeout") || message.contains("ioexception")
            ) {
                Result.failure(IllegalStateException("No Internet. Check your connection and try again.", e))
            } else {
                Result.failure(IllegalArgumentException("Sign-in failed. Please try again.", e))
            }
        }
    }

    /** Returns the signed-in Firebase athlete, e.g. to restore a session on app launch. */
    override suspend fun restoreSession(): UserProfile? {
        val user = Firebase.auth.currentUser ?: return null
        return try {
            val profile = loadProfile(user.uid, user.displayName, user.email)
            // An incomplete profile means the athlete never finished the mandatory form.
            // Treat the session as signed-out so the Google sign-in screen is shown again.
            if (!profile.hasCompletedProfile) {
                clearCachedProfile()
                Firebase.auth.signOut()
                return null
            }
            runCatching { saveProfile(profile) }
            cacheProfile(profile)
            awardWelcomeBonus()
            profile
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline launch: use the last profile cached on this device. Only a profile that
            // was actually completed may skip the mandatory form; anything else keeps the
            // athlete signed out until they finish it online.
            val cached = readCachedProfile()
                ?.let { runCatching { json.decodeFromString<UserProfile>(it) }.getOrNull() }
            if (cached != null && cached.id == user.uid && cached.hasCompletedProfile) return cached
            Firebase.auth.signOut()
            clearCachedProfile()
            return null
        }
    }

    override suspend fun signOut() {
        clearCachedProfile()
        Firebase.auth.signOut()
    }

    private fun cacheProfile(profile: UserProfile) {
        runCatching { writeCachedProfile(json.encodeToString(profile)) }
    }

    // Older builds seeded every new document with these placeholders. Strip them so they can
    // never be mistaken for details the athlete actually entered.
    private fun cleanCollege(value: String?): String =
        value?.takeUnless { it.isBlank() || it == "URJA 2027" }.orEmpty()

    private fun cleanRoll(value: String?): String =
        value?.takeUnless { it.isBlank() || it.startsWith("URJ27-") }.orEmpty()

    override suspend fun demoUser(): UserProfile = super.demoUser()

    override val supportsLiveMatchFeed: Boolean = true

    override suspend fun getInitialMatches(): List<FestMatch> {
        if (Firebase.auth.currentUser == null) return super.getInitialMatches()
        val response = Firebase.functions("us-central1")
            .httpsCallable("getMatches")
            .invoke()
            .data<MatchesResponse>()
        return response.matches.map(FirebaseMatchRecord::toFestMatch)
    }

    override fun observeLiveMatchFeed(): Flow<List<LiveMatchFeedUpdate>> =
        Firebase.firestore.collection("liveMatchFeed").snapshots.map { snapshot ->
            snapshot.documents.map { document ->
                val matchId = document.get("matchId") as? String
                    ?: throw IllegalStateException("The live feed returned a match without an ID.")
                if (matchId != document.id) {
                    throw IllegalStateException("The live feed match ID does not match its document.")
                }
                val status = when (val value = document.get("status") as? String) {
                    "LIVE" -> MatchStatus.LIVE
                    "COMPLETED" -> MatchStatus.COMPLETED
                    else -> throw IllegalStateException(
                        "The live feed returned an invalid match status: $value.",
                    )
                }
                val scoreA = document.get("scoreA") as? String
                    ?: throw IllegalStateException("The live feed returned an invalid team A score.")
                val scoreB = document.get("scoreB") as? String
                    ?: throw IllegalStateException("The live feed returned an invalid team B score.")
                val updatedAt = document.get<Timestamp?>("updatedAt")
                    ?: throw IllegalStateException("The live feed returned an invalid update time.")
                val updatedAtMillis =
                    updatedAt.seconds * 1_000L + updatedAt.nanoseconds / 1_000_000L
                LiveMatchFeedUpdate(matchId, status, scoreA, scoreB, updatedAtMillis)
            }
        }

    override suspend fun getGoodies(): List<GoodieItem> =
        if (Firebase.auth.currentUser == null) super.getGoodies() else loadRewardsSnapshot().goodies

    private suspend fun loadProfile(uid: String, name: String?, email: String?): UserProfile {
        val snapshot = users.document(uid).get()
        val topName = snapshot.get("name") as? String
        if (topName != null) {
            // Decode the list with its concrete element type; a List<*> or Any? here makes the
            // Firebase serializer throw and turns every sign-in into a generic failure.
            val sports = runCatching {
                snapshot.get("sportsOfInterest", ListSerializer(String.serializer()))
            }.getOrNull() ?: listOf("Cricket")
            return UserProfile(
                id = uid,
                name = topName,
                email = ((snapshot.get("email") as? String) ?: email ?: "").trim().lowercase(),
                college = cleanCollege(snapshot.get("college") as? String),
                rollNumber = cleanRoll(snapshot.get("rollNumber") as? String),
                sportsOfInterest = sports,
                passCode = (snapshot.get("passCode") as? String) ?: "URJA27-${uid.takeLast(6).uppercase()}",
                branch = (snapshot.get("branch") as? String) ?: "",
                phone = (snapshot.get("phone") as? String) ?: "",
                profileComplete = (snapshot.get("profileComplete") as? Boolean) ?: false,
            )
        }
        val profileJson = snapshot.get("profileJson") as? String
        if (profileJson != null) {
            return json.decodeFromString(profileJson)
        }
        return UserProfile(
            id = uid,
            name = name ?: email?.substringBefore("@") ?: "Athlete",
            email = (email ?: "").trim().lowercase(),
            college = "",
            rollNumber = "",
            sportsOfInterest = listOf("Cricket"),
            passCode = "URJA27-${uid.takeLast(6).uppercase()}",
        )
    }

    override suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        return try {
            users.document(profile.id).set(
                mapOf(
                    "uid" to profile.id,
                    "signInMethod" to "google",
                    "name" to profile.name,
                    "email" to profile.email,
                    "college" to profile.college,
                    "rollNumber" to profile.rollNumber,
                    "branch" to profile.branch,
                    "phone" to profile.phone,
                    "sportsOfInterest" to profile.sportsOfInterest,
                    "passCode" to profile.passCode,
                    "profileComplete" to profile.profileComplete,
                ),
            )
            cacheProfile(profile)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val userStates get() = Firebase.firestore.collection("userStates")

    override suspend fun loadUserState(userId: String): UserState? {
        val snapshot = userStates.document(userId).get()
        if (snapshot.exists) {
            val stateJson = snapshot.get("json") as? String
                ?: throw IllegalStateException("User state document has no valid JSON payload.")
            return json.decodeFromString<UserState>(stateJson).withoutServerRewards(userId)
        }

        // Migrate from the legacy nested location users/{uid}/state/main.
        val legacy = users.document(userId).collection("state").document("main").get()
        if (!legacy.exists) return null
        val legacyJson = legacy.get("json") as? String
            ?: throw IllegalStateException("Legacy user state document has no valid JSON payload.")
        val state = json.decodeFromString<UserState>(legacyJson).withoutServerRewards(userId)
        saveUserState(userId, state)
        return state
    }

    override suspend fun saveUserState(userId: String, state: UserState) {
        try {
            userStates.document(userId).set(
                mapOf("json" to json.encodeToString(state.withoutServerRewards(userId))),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw UserStatePersistenceException("save", e)
        }
    }

    override suspend fun loadPredictions(): Map<String, UserPrediction> {
        val response = Firebase.functions("us-central1")
            .httpsCallable("getMyPredictions")
            .invoke()
            .data<PredictionListResponse>()
        return response.predictions.associate { prediction ->
            prediction.matchId to prediction.toUserPrediction()
        }
    }

    override suspend fun savePrediction(prediction: UserPrediction): UserPrediction {
        val response = Firebase.functions("us-central1")
            .httpsCallable("savePrediction")
            .invoke(
                PredictionRequest(
                    matchId = prediction.matchId,
                    pickedWinner = prediction.pickedWinner,
                    bonusAnswers = prediction.bonusAnswers,
                ),
            )
            .data<SavePredictionResponse>()
        return response.prediction.toUserPrediction()
    }

    override suspend fun loadPredictionLedger(): List<PointTransaction> {
        val response = Firebase.functions("us-central1")
            .httpsCallable("getMyPointLedger")
            .invoke()
            .data<PointLedgerResponse>()
        return response.transactions.filter { it.source == "PREDICTION" }.map { transaction ->
            val source = runCatching { PointSource.valueOf(transaction.source) }
                .getOrElse { throw IllegalStateException("The server returned an unsupported point source.", it) }
            PointTransaction(
                id = transaction.id,
                title = transaction.title,
                source = source,
                pointsDelta = transaction.pointsDelta,
                timestampLabel = transaction.timestampLabel,
                detail = transaction.detail,
            )
        }
    }

    override suspend fun loadRewardsSnapshot(): RewardsSnapshot {
        val response = Firebase.functions("us-central1")
            .httpsCallable("getRewardsData")
            .invoke()
            .data<RewardsSnapshotResponse>()
        return RewardsSnapshot(
            goodies = response.goodies,
            transactions = response.transactions.map { transaction ->
                val source = runCatching { PointSource.valueOf(transaction.source) }
                    .getOrElse {
                        throw IllegalStateException("The server returned an unsupported point source.", it)
                    }
                PointTransaction(
                    id = transaction.id,
                    title = transaction.title,
                    source = source,
                    pointsDelta = transaction.pointsDelta,
                    timestampLabel = transaction.timestampLabel,
                    detail = transaction.detail,
                )
            },
            registrations = response.registrations,
            checkIns = response.checkIns.associateBy { it.matchId },
            redeemedVouchers = response.redeemedVouchers,
        )
    }

    override suspend fun registerTeamForEvent(registration: EventRegistration): EventRegistration {
        val response = Firebase.functions("us-central1")
            .httpsCallable("registerTeamForEvent")
            .invoke(
                RegistrationRequest(
                    eventId = registration.eventId,
                    teamName = registration.teamName,
                    captainContact = registration.captainContact,
                    members = registration.members,
                ),
            )
            .data<RegistrationResponse>()
        return response.registration
    }

    override suspend fun submitVenueCheckIn(
        matchId: String,
        evidence: CheckInEvidence,
    ): VenueCheckInRecord {
        val response = Firebase.functions("us-central1")
            .httpsCallable("submitVenueCheckIn")
            .invoke(
                CheckInRequest(
                    matchId = matchId,
                    latitude = evidence.latitude,
                    longitude = evidence.longitude,
                    photoDataUrl = evidence.photoDataUrl,
                ),
            )
            .data<CheckInResponse>()
        return response.checkIn
    }

    override suspend fun redeemGoodie(goodieId: String, requestId: String): RedeemedVoucher {
        val response = Firebase.functions("us-central1")
            .httpsCallable("redeemGoodie")
            .invoke(RedemptionRequest(goodieId = goodieId, requestId = requestId))
            .data<RedemptionResponse>()
        return response.voucher
    }

    override suspend fun loadLeaderboards(): PointsLeaderboardSnapshot {
        val response = Firebase.functions("us-central1")
            .httpsCallable("getLeaderboards")
            .invoke()
            .data<LeaderboardsResponse>()
        return PointsLeaderboardSnapshot(
            individuals = response.individuals.map { entry ->
                LeaderboardEntry(
                    id = entry.uid,
                    name = entry.name,
                    college = entry.college,
                    points = entry.points,
                    accuracyPercent = entry.accuracyPercent,
                    isCurrentUser = entry.isCurrentUser,
                )
            },
            colleges = response.colleges.map { standing ->
                CollegeStanding(
                    college = standing.college,
                    totalPoints = standing.totalPoints,
                    participantsCount = standing.participantsCount,
                    isUserCollege = standing.isUserCollege,
                )
            },
        )
    }

    private fun PredictionRecord.toUserPrediction() = UserPrediction(
        matchId = matchId,
        pickedWinner = pickedWinner,
        bonusAnswers = bonusAnswers,
        savedAtLabel = savedAtLabel,
        isGraded = isGraded,
        pointsAwarded = pointsAwarded,
        perfectSweepEarned = perfectSweepEarned,
        gradingBreakdown = gradingBreakdown,
    )

    private suspend fun awardWelcomeBonus() {
        Firebase.functions("us-central1")
            .httpsCallable("awardWelcomeBonus")
            .invoke()
            .data<WelcomeBonusResponse>()
    }

    private fun UserState.withoutServerRewards(userId: String): UserState =
        if (userId == "demo_athlete") {
            copy(
                predictions = emptyMap(),
                transactions = transactions.filterNot { it.source == PointSource.PREDICTION },
            )
        } else {
            copy(
                registrations = emptyList(),
                predictions = emptyMap(),
                checkIns = emptyMap(),
                transactions = emptyList(),
                redeemedVouchers = emptyList(),
            )
        }
}

@Serializable
private data class PredictionRequest(
    val matchId: String,
    val pickedWinner: String,
    val bonusAnswers: Map<String, String>,
)

@Serializable
private data class MatchesResponse(val matches: List<FirebaseMatchRecord>)

@Serializable
private data class FirebaseMatchRecord(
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
    val bonusQuestions: List<FirebaseBonusQuestionRecord>,
    val lockedAtLabel: String? = null,
    val officialWinner: String? = null,
    val officialBonusAnswers: Map<String, String> = emptyMap(),
)

@Serializable
private data class FirebaseBonusQuestionRecord(
    val id: String,
    val kind: String,
    val prompt: String,
    val pointsReward: Int,
    val options: List<String>,
    val officialAnswer: String? = null,
)

private fun FirebaseMatchRecord.toFestMatch(): FestMatch {
    val matchStatus = when (status) {
        "UPCOMING" -> MatchStatus.UPCOMING
        "LIVE" -> MatchStatus.LIVE
        "COMPLETED" -> MatchStatus.COMPLETED
        else -> throw IllegalStateException("The matches service returned an invalid status: $status.")
    }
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
        status = matchStatus,
        isStreamed = isStreamed,
        streamChannel = streamChannel,
        streamViewers = streamViewers,
        lockedAtLabel = lockedAtLabel,
        officialWinner = officialWinner.takeIf { matchStatus == MatchStatus.COMPLETED },
        bonusQuestions = bonusQuestions.map { question ->
            val kind = when (question.kind) {
                "WINNING_MARGIN" -> BonusQuestionKind.WINNING_MARGIN
                "TOP_PERFORMER" -> BonusQuestionKind.TOP_PERFORMER
                else -> throw IllegalStateException(
                    "The matches service returned an invalid bonus question kind: ${question.kind}.",
                )
            }
            PredictionBonusQuestion(
                id = question.id,
                kind = kind,
                prompt = question.prompt,
                pointsReward = question.pointsReward,
                options = question.options,
                officialAnswer = question.officialAnswer.takeIf { matchStatus == MatchStatus.COMPLETED },
            )
        },
    )
}

@Serializable
private data class PredictionRecord(
    val matchId: String,
    val pickedWinner: String,
    val bonusAnswers: Map<String, String>,
    val savedAtLabel: String,
    val isGraded: Boolean = false,
    val pointsAwarded: Int = 0,
    val perfectSweepEarned: Boolean = false,
    val gradingBreakdown: List<String> = emptyList(),
)

@Serializable
private data class SavePredictionResponse(
    val prediction: PredictionRecord,
)

@Serializable
private data class PredictionListResponse(
    val predictions: List<PredictionRecord>,
)

@Serializable
private data class PointLedgerResponse(
    val transactions: List<PointLedgerTransaction>,
)

@Serializable
private data class PointLedgerTransaction(
    val id: String,
    val title: String,
    val source: String,
    val pointsDelta: Int,
    val timestampLabel: String,
    val detail: String,
)

@Serializable
private data class WelcomeBonusResponse(val awarded: Boolean)

@Serializable
private data class RewardsSnapshotResponse(
    val goodies: List<com.khetantechnologies.urja.model.GoodieItem>,
    val transactions: List<PointLedgerTransaction>,
    val registrations: List<EventRegistration>,
    val checkIns: List<VenueCheckInRecord>,
    val redeemedVouchers: List<RedeemedVoucher>,
)

@Serializable
private data class RegistrationRequest(
    val eventId: String,
    val teamName: String,
    val captainContact: String,
    val members: List<String>,
)

@Serializable
private data class RegistrationResponse(val registration: EventRegistration)

@Serializable
private data class CheckInRequest(
    val matchId: String,
    val latitude: Double,
    val longitude: Double,
    val photoDataUrl: String,
)

@Serializable
private data class CheckInResponse(val checkIn: VenueCheckInRecord)

@Serializable
private data class RedemptionRequest(val goodieId: String, val requestId: String)

@Serializable
private data class RedemptionResponse(val voucher: RedeemedVoucher)

@Serializable
private data class LeaderboardsResponse(
    val individuals: List<IndividualLeaderboardRecord>,
    val colleges: List<CollegeStandingRecord>,
)

@Serializable
private data class IndividualLeaderboardRecord(
    val uid: String,
    val name: String,
    val college: String,
    val points: Int,
    val accuracyPercent: Int,
    val isCurrentUser: Boolean,
)

@Serializable
private data class CollegeStandingRecord(
    val college: String,
    val totalPoints: Int,
    val participantsCount: Int,
    val isUserCollege: Boolean,
)
