package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.CollegeInfo
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueInfo
import kotlinx.coroutines.CancellationException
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
    suspend fun signInWithApple(): Result<UserProfile>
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

    /**
     * Permanently deletes the signed-in athlete's account and data after asking them to sign in
     * again. The failure message is shown to the athlete. The demo pass can't be deleted.
     */
    suspend fun deleteAccount(): Result<Unit>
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

    /** Participating colleges for the profile form; empty means "type the college" (demo). */
    suspend fun getColleges(): List<CollegeInfo> = emptyList()

    /**
     * True when events, venues and colleges come from the server (#105). They are then loaded
     * once an athlete is signed in, and a failure never falls back to the demo catalogue.
     */
    val servesServerCatalogue: Boolean get() = false
}

interface MatchRepository {
    /**
     * The fixtures to show. A server-backed implementation throws when they can't be loaded;
     * callers must not substitute demo data for a signed-in athlete (#93).
     */
    suspend fun getInitialMatches(): List<FestMatch>

    /**
     * True when [getInitialMatches] returns the organisers' real fixtures from the server, so a
     * signed-in (non-demo) session must use it and nothing else. Demo data says false.
     */
    val servesServerFixtures: Boolean get() = false

    /**
     * Demo-only, pure transform used by the offline score ticker. A real backend pushes score
     * updates instead, which is why this one stays synchronous while [getInitialMatches] does not.
     */
    fun simulateLiveScoreTick(match: FestMatch, tickCount: Int): FestMatch

    /**
     * Live score updates for the server's fixtures (#94): a cold flow that listens while
     * collected and stops when cancelled. Each emission is the whole feed. It may throw if the
     * listener fails (e.g. permission denied). Demo data has no feed and emits nothing.
     */
    fun liveFeed(): Flow<LiveFeedSnapshot> = emptyFlow()
}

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
    suspend fun loadUserState(userId: String): UserState?
    suspend fun saveUserState(userId: String, state: UserState)
}

/**
 * A signed-in athlete's predictions on the server (#100). The server owns the lock: it accepts a
 * pick only while the match is UPCOMING and before kickoff (or `lockAt`), and checks the winner
 * and answers against the match. The demo athlete has no prediction repository.
 */
interface PredictionRepository {
    /** Creates or revises the caller's pick; returns it as the server saved it. */
    @Throws(PredictionRefusedException::class, CancellationException::class)
    suspend fun savePrediction(
        matchId: String,
        pickedWinner: String,
        bonusAnswers: Map<String, String>,
    ): UserPrediction

    /** Every pick the caller has saved, on any device. */
    suspend fun getMyPredictions(): List<UserPrediction>
}

/** The server refused or couldn't confirm a pick; [message] is what the athlete is shown. */
class PredictionRefusedException(message: String, cause: Throwable? = null) : Exception(message, cause)
