package com.khetantechnologies.urja.data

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

/**
 * Clean domain repository contracts (E0.6).
 * UI screens depend only on these contracts and the state store so M4 can swap in
 * real Ktor / Firebase / backend APIs with zero screen rewrites.
 */
interface AuthRepository {
    val participatingColleges: List<String>
    val sportsInterests: List<String>
    fun signUp(
        name: String,
        email: String,
        password: String,
        college: String,
        rollNumber: String,
        sports: List<String>,
    ): Result<UserProfile>

    fun signIn(email: String, password: String): Result<UserProfile>
    fun demoUser(): UserProfile
}

interface CatalogRepository {
    fun getAadiOriginSports(): List<HeritageSport>
    fun getVirasatTraditionalSports(): List<HeritageSport>
    fun getSportById(id: String): HeritageSport?
    fun getLegends(): List<LegendProfile>
    fun getLegendById(id: String): LegendProfile?
    fun getPastEditions(): List<PastEdition>
    fun getUdaanMilestones(): List<TransformationMilestone>
    fun getVijayFutureChampions(): List<FutureChampion>
    fun getEvents(): List<SportEvent>
    fun getVenues(): List<VenueInfo>
    fun getVenueById(id: String): VenueInfo?
}

interface MatchRepository {
    fun getInitialMatches(): List<FestMatch>
    fun simulateLiveScoreTick(match: FestMatch, tickCount: Int): FestMatch
}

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
    fun getGoodies(): List<GoodieItem>
    fun getSeedLeaderboard(): List<LeaderboardEntry>
}
