package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.EventRegistration
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueCheckInRecord
import com.khetantechnologies.urja.model.VenueInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Clean domain repository contracts (E0.6).
 *
 * Every method that reaches a backend is `suspend`, so an asynchronous implementation
 * (Firebase Auth / Firestore, Ktor, a REST API) drops in behind these interfaces without
 * changing a single screen. The store loads these once and publishes the result as Compose
 * snapshot state; the UI never awaits a repository directly.
 *
 * The only synchronous members are the ones that are pure by nature: the reference lists on
 * [AuthRepository], the demo live-score simulation on [MatchRepository], and [PredictionGrader]
 * (deterministic rules, no I/O).
 */
interface AuthRepository {
    val participatingColleges: List<String>
    val sportsInterests: List<String>

    suspend fun signInWithGoogle(): Result<UserProfile>
    suspend fun demoUser(): UserProfile

    /**
     * Restores a previously established session on app launch, or null when no athlete is
     * signed in. Defaults to "no session" so repositories that don't persist auth (demo)
     * can override it.
     */
    suspend fun restoreSession(): UserProfile? = null

    /**
     * Tears down the current session on this device. Defaults to no-op.
     */
    suspend fun signOut() {}
}

interface CatalogRepository {
    suspend fun getAadiOriginSports(): List<HeritageSport>
    suspend fun getVirasatTraditionalSports(): List<HeritageSport>
    suspend fun getSportById(id: String): HeritageSport?
    suspend fun getLegends(): List<LegendProfile>
    suspend fun getLegendById(id: String): LegendProfile?
    suspend fun getPastEditions(): List<PastEdition>
    suspend fun getUdaanMilestones(): List<TransformationMilestone>
    suspend fun getVijayFutureChampions(): List<FutureChampion>
    suspend fun getEvents(): List<SportEvent>
    suspend fun getVenues(): List<VenueInfo>
    suspend fun getVenueById(id: String): VenueInfo?
}

interface MatchRepository {
    suspend fun getInitialMatches(): List<FestMatch>

    val supportsLiveMatchFeed: Boolean
        get() = false

    fun observeLiveMatchFeed(): Flow<List<LiveMatchFeedUpdate>> = emptyFlow()

    /**
     * Demo-only, pure transform used by the offline score ticker. A real backend pushes score
     * updates instead, which is why this one stays synchronous while [getInitialMatches] does not.
     */
    fun simulateLiveScoreTick(match: FestMatch, tickCount: Int): FestMatch
}

data class LiveMatchFeedUpdate(
    val matchId: String,
    val status: MatchStatus,
    val scoreA: String,
    val scoreB: String,
    val updatedAtMillis: Long,
)

/** Pure prediction rules — no I/O, no suspending. */
interface PredictionGrader {
    fun canPredict(match: FestMatch): Boolean
    fun gradePrediction(
        match: FestMatch,
        prediction: UserPrediction,
        officialWinner: String,
        officialBonusAnswers: Map<String, String>,
    ): UserPrediction
}

interface EngagementCatalogRepository {
    suspend fun getGoodies(): List<GoodieItem>
    suspend fun getSeedLeaderboard(): List<LeaderboardEntry>
}

/**
 * Persists a signed-in athlete's mutable state (registrations, predictions, points, check-ins, ...)
 * to a backend so it survives reinstalls and syncs across devices.
 */
interface UserStateRepository {
    /** Returns null only when neither the current nor any supported legacy state document exists. */
    suspend fun loadUserState(userId: String): UserState?

    /** Propagates persistence failures; implementations must not swallow coroutine cancellation. */
    suspend fun saveUserState(userId: String, state: UserState)
}

/** Server-authoritative prediction persistence for the signed-in athlete. */
interface PredictionRepository {
    suspend fun loadPredictions(): Map<String, UserPrediction>

    suspend fun savePrediction(prediction: UserPrediction): UserPrediction
}

data class PointsLeaderboardSnapshot(
    val individuals: List<LeaderboardEntry>,
    val colleges: List<CollegeStanding>,
)

/** Server-owned prediction awards and leaderboard totals for a signed-in athlete. */
interface PointsRepository {
    suspend fun loadPredictionLedger(): List<PointTransaction>
    suspend fun loadLeaderboards(): PointsLeaderboardSnapshot
}

data class CheckInEvidence(
    val latitude: Double,
    val longitude: Double,
    val photoDataUrl: String,
)

data class RewardsSnapshot(
    val goodies: List<GoodieItem>,
    val transactions: List<PointTransaction>,
    val registrations: List<EventRegistration>,
    val checkIns: Map<String, VenueCheckInRecord>,
    val redeemedVouchers: List<RedeemedVoucher>,
)

/** Server-owned wallet, registration, attendance and redemption operations. */
interface RewardsRepository {
    suspend fun loadRewardsSnapshot(): RewardsSnapshot
    suspend fun registerTeamForEvent(registration: EventRegistration): EventRegistration
    suspend fun submitVenueCheckIn(matchId: String, evidence: CheckInEvidence): VenueCheckInRecord
    suspend fun redeemGoodie(goodieId: String, requestId: String): RedeemedVoucher
}
