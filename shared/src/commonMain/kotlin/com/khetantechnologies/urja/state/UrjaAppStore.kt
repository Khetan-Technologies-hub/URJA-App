package com.khetantechnologies.urja.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.khetantechnologies.urja.data.AuthRepository
import com.khetantechnologies.urja.data.CheckInEvidence
import com.khetantechnologies.urja.data.CatalogRepository
import com.khetantechnologies.urja.data.UserState
import com.khetantechnologies.urja.data.UserStatePersistenceException
import com.khetantechnologies.urja.data.UserStateRepository
import com.khetantechnologies.urja.data.DefaultPredictionGrader
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.FirebaseUrjaRepository
import com.khetantechnologies.urja.data.EngagementCatalogRepository
import com.khetantechnologies.urja.data.LiveMatchFeedUpdate
import com.khetantechnologies.urja.data.MatchRepository
import com.khetantechnologies.urja.data.ProfileRepository
import com.khetantechnologies.urja.data.PredictionGrader
import com.khetantechnologies.urja.data.PredictionRepository
import com.khetantechnologies.urja.data.PointsLeaderboardSnapshot
import com.khetantechnologies.urja.data.PointsRepository
import com.khetantechnologies.urja.data.RewardsRepository
import com.khetantechnologies.urja.model.CheckInStatus
import com.khetantechnologies.urja.model.CollegeStanding
import com.khetantechnologies.urja.model.EventRegistration
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LeaderboardEntry
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.MatchStatus
import com.khetantechnologies.urja.model.NotificationPrefs
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.RegistrationStatus
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueCheckInRecord
import com.khetantechnologies.urja.model.VenueInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class PredictionPersistenceStatus {
    IDLE,
    LOADING,
    LOADED,
    SAVING,
    SAVED,
    FAILED,
}

enum class UserStatePersistenceStatus {
    IDLE,
    LOADING,
    LOADED,
    SAVING,
    SAVED,
    FAILED,
}

enum class LiveFeedConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    STALE,
}

/**
 * Central application state & typed route stack manager (E0.5, E1.6, E2–E4).
 * Uses Compose snapshot state (`mutableStateOf`) so Android & iOS recomposition is instantaneous
 * and all business logic can be tested synchronously in `commonTest`.
 */
class UrjaAppStore(
    val authRepo: AuthRepository = DemoUrjaRepository(),
    private val catalogRepo: CatalogRepository = (authRepo as? CatalogRepository) ?: DemoUrjaRepository(),
    private val matchRepo: MatchRepository = (authRepo as? MatchRepository) ?: DemoUrjaRepository(),
    private val engagementRepo: EngagementCatalogRepository =
        (authRepo as? EngagementCatalogRepository) ?: DemoUrjaRepository(),
    private val userStateRepo: UserStateRepository? = (authRepo as? UserStateRepository),
    val grader: PredictionGrader = DefaultPredictionGrader,
    private val profileRepo: ProfileRepository? = (authRepo as? ProfileRepository),
    private val predictionRepo: PredictionRepository? = (authRepo as? PredictionRepository),
    private val pointsRepo: PointsRepository? = (authRepo as? PointsRepository),
    private val rewardsRepo: RewardsRepository? = (authRepo as? RewardsRepository),
    private val storeScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private data class SaveRequest(val uid: String, val state: UserState)
    private data class PredictionSaveRequest(val uid: String, val prediction: UserPrediction)

    // CONFLATED: a single writer always saves the latest snapshot, so rapid taps cannot
    // land out of order or overwrite newer state with an older one.
    private val saveRequests = Channel<SaveRequest>(Channel.CONFLATED)
    private val predictionSaveRequests = Channel<PredictionSaveRequest>(Channel.UNLIMITED)

    init {
        userStateRepo?.let { repo ->
            storeScope.launch {
                for (request in saveRequests) {
                    updateUserStatePersistence(
                        request.uid,
                        UserStatePersistenceStatus.SAVING,
                    )
                    try {
                        repo.saveUserState(request.uid, request.state)
                        updateUserStatePersistence(
                            request.uid,
                            UserStatePersistenceStatus.SAVED,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        updateUserStatePersistence(
                            request.uid,
                            UserStatePersistenceStatus.FAILED,
                            e.message ?: "Unable to save user state.",
                        )
                    }
                }
            }
        }

        predictionRepo?.let { repo ->
            storeScope.launch {
                for (request in predictionSaveRequests) {
                    if (currentUser?.id != request.uid) continue
                    predictionPersistenceStatus = PredictionPersistenceStatus.SAVING
                    predictionPersistenceError = null
                    try {
                        val saved = repo.savePrediction(request.prediction)
                        if (currentUser?.id != request.uid) continue
                        predictions = predictions + (saved.matchId to saved)
                        predictionPersistenceStatus = PredictionPersistenceStatus.SAVED
                        feedbackMessage = "Prediction saved for ${saved.matchId}."
                        celebrationTick += 1
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (currentUser?.id != request.uid) continue
                        predictionPersistenceStatus = PredictionPersistenceStatus.FAILED
                        val error = e.message ?: "Unable to save prediction."
                        predictionPersistenceError = error
                        feedbackMessage = "Prediction could not be saved: $error"
                    }
                }
            }
        }
    }

    // Typed navigation stack (E0.5)
    var backStack by mutableStateOf<List<UrjaRoute>>(listOf(UrjaRoute.Intro))
        private set

    val currentRoute: UrjaRoute
        get() = backStack.lastOrNull() ?: UrjaRoute.Hub

    var activeEra by mutableStateOf(UrjaEra.AADI)
        private set

    // Intro & accessibility preferences (E1.2)
    var hasFinishedIntro by mutableStateOf(false)
        private set
    var reducedMotionEnabled by mutableStateOf(false)
        private set
    var notificationPrefs by mutableStateOf(NotificationPrefs())
        private set

    // Session (E1.6)
    var currentUser by mutableStateOf<UserProfile?>(null)
        private set

    var userStatePersistenceStatus by mutableStateOf(UserStatePersistenceStatus.IDLE)
        private set
    var userStatePersistenceError by mutableStateOf<String?>(null)
        private set
    var predictionPersistenceStatus by mutableStateOf(PredictionPersistenceStatus.IDLE)
        private set
    var predictionPersistenceError by mutableStateOf<String?>(null)
        private set

    val isSignedIn: Boolean
        get() = currentUser != null

    // Live fest data (populated by loadInitialData, which is suspend)
    var matches by mutableStateOf<List<FestMatch>>(emptyList())
        private set
    var isMatchDataLoading by mutableStateOf(true)
        private set
    var matchDataLoadFailed by mutableStateOf(false)
        private set
    var liveFeedConnectionState by mutableStateOf(LiveFeedConnectionState.IDLE)
        private set
    var lastLiveFeedUpdateAtMillis by mutableStateOf<Long?>(null)
        private set
    var liveTickCount by mutableIntStateOf(0)
        private set
    var lastLiveSyncLabel by mutableStateOf("Live • synced just now")
        private set
    private val completedFeedMatchIds = mutableSetOf<String>()

    // Registrations (E2.5)
    var registrations by mutableStateOf<List<EventRegistration>>(
        listOf(
            EventRegistration(
                id = "reg_seed_1",
                eventId = "ev_chess",
                eventName = "Chaturanga → Gukesh Blitz",
                teamName = "Patiala Pawns",
                captainContact = "+91 98765-43210",
                members = listOf("Arjun Gill", "Devansh Mehta", "Pranav Sood", "Kabir Sharma"),
                status = RegistrationStatus.APPROVED,
                submittedAtLabel = "Day 1 · 09:15 AM",
            ),
            EventRegistration(
                id = "reg_seed_2",
                eventId = "ev_khokho",
                eventName = "Kho-Kho Sprint Cup",
                teamName = "Patiala Pacers",
                captainContact = "+91 98765-43210",
                members = listOf(
                    "Arjun Gill",
                    "Devansh Mehta",
                    "Pranav Sood",
                    "Kabir Sharma",
                    "Ritwik Bansal",
                    "Harnoor Singh",
                    "Amanjot Kaur",
                    "Simran Bedi",
                    "Yash Chopra",
                ),
                status = RegistrationStatus.PENDING,
                submittedAtLabel = "Day 1 · 09:48 AM",
            ),
        ),
    )
        private set

    // Predictions (E4.1–E4.3)
    var predictions by mutableStateOf<Map<String, UserPrediction>>(
        mapOf(
            "m_hockey_done" to UserPrediction(
                matchId = "m_hockey_done",
                pickedWinner = "TIET Patiala",
                bonusAnswers = mapOf(
                    "q_hk_margin" to "2 Goals",
                    "q_hk_top" to "Jaskaran Sandhu (TIET)",
                ),
                savedAtLabel = "Day 1 · 09:42 AM",
                isGraded = true,
                pointsAwarded = PointsConfig.WINNER_POINTS +
                    PointsConfig.MARGIN_POINTS +
                    PointsConfig.TOP_PERFORMER_POINTS +
                    PointsConfig.PERFECT_SWEEP_BONUS,
                perfectSweepEarned = true,
                gradingBreakdown = listOf(
                    "Winner (TIET Patiala): +${PointsConfig.WINNER_POINTS} pts",
                    "Winning Margin: +${PointsConfig.MARGIN_POINTS} pts",
                    "Player of the Match: +${PointsConfig.TOP_PERFORMER_POINTS} pts",
                    "All-Correct Perfect Sweep Bonus: +${PointsConfig.PERFECT_SWEEP_BONUS} pts",
                ),
            ),
            "m_cric_live" to UserPrediction(
                matchId = "m_cric_live",
                pickedWinner = "TIET Patiala",
                bonusAnswers = mapOf(
                    "q_cric_margin" to "16–30 runs",
                    "q_cric_top" to "Kabir Sharma (TIET)",
                ),
                savedAtLabel = "Day 1 · 03:18 PM",
                isGraded = false,
                pointsAwarded = 0,
            ),
            "m_foot_done" to UserPrediction(
                matchId = "m_foot_done",
                pickedWinner = "TIET Patiala",
                bonusAnswers = mapOf(
                    "q_fd_margin" to "2 Goals",
                    "q_fd_top" to "Ravi Brar (TIET)",
                ),
                savedAtLabel = "Day 1 · 12:36 PM",
                isGraded = true,
                pointsAwarded = PointsConfig.WINNER_POINTS + PointsConfig.TOP_PERFORMER_POINTS,
                gradingBreakdown = listOf(
                    "Winner (TIET Patiala): +${PointsConfig.WINNER_POINTS} pts",
                    "Winning Margin: 0 pts (official: 1 Goal / Penalties)",
                    "First Goalscorer: +${PointsConfig.TOP_PERFORMER_POINTS} pts",
                ),
            ),
            "m_bball_up" to UserPrediction(
                matchId = "m_bball_up",
                pickedWinner = "TIET Patiala",
                bonusAnswers = mapOf(
                    "q_bb_margin" to "6–14 pts",
                    "q_bb_top" to "Devansh Mehta (TIET)",
                ),
                savedAtLabel = "Day 1 · 07:05 PM",
                isGraded = false,
                pointsAwarded = 0,
            ),
        ),
    )
        private set

    // Venue check-ins (E4.7)
    var checkIns by mutableStateOf<Map<String, VenueCheckInRecord>>(
        mapOf(
            "m_hockey_done" to VenueCheckInRecord(
                matchId = "m_hockey_done",
                venueId = "v_track",
                venueName = "Synthetic Athletics & Turf Oval",
                photoSourceLabel = "Camera · HOCKEY_STANDS.jpg",
                distanceMeters = 42,
                status = CheckInStatus.VERIFIED,
                pointsAwarded = PointsConfig.VENUE_CHECKIN_POINTS,
                note = "Geofence verified (42m) + live stadium photo approved.",
                timestampLabel = "Day 1 · 10:35 AM",
            ),
            "m_kab_live" to VenueCheckInRecord(
                matchId = "m_kab_live",
                venueId = "v_akhada",
                venueName = "Akhada & Mat Arena",
                photoSourceLabel = "Camera · AKHADA_EAST_STAND.jpg",
                distanceMeters = 96,
                status = CheckInStatus.PENDING,
                pointsAwarded = 0,
                note = "Photo submitted from the east stand — awaiting marshal review.",
                timestampLabel = "Day 1 · 06:40 PM",
            ),
        ),
    )
        private set

    // Goodies & vouchers (E4.6)
    var goodies by mutableStateOf<List<GoodieItem>>(emptyList())
        private set
    var redeemedVouchers by mutableStateOf<List<RedeemedVoucher>>(
        listOf(
            RedeemedVoucher(
                id = "vch_seed_1",
                goodieId = "g_pins",
                goodieName = "Four Eras Enamel Pin Pack",
                code = "URJA27-PINS204",
                pointsSpent = 250,
                pickupDesk = "URJA Merch Booth · Main Plaza",
                redeemedAtLabel = "Day 1 · 06:20 PM",
            ),
        ),
    )
        private set
    private var pendingRedemptionIds by mutableStateOf<Set<String>>(emptySet())
    private var redemptionRequestIds by mutableStateOf<Map<String, String>>(emptyMap())

    // Points ledger (E4.4): balance ALWAYS equals sumOf { it.pointsDelta }!
    var transactions by mutableStateOf<List<PointTransaction>>(
        listOf(
            PointTransaction(
                id = "tx_red_pins",
                title = "Redeemed · Four Eras Enamel Pin Pack",
                source = PointSource.REDEMPTION,
                pointsDelta = -250,
                timestampLabel = "Day 1 · 06:20 PM",
                detail = "Code URJA27-PINS204 • URJA Merch Booth · Main Plaza",
            ),
            PointTransaction(
                id = "tx_ft_pred",
                title = "Football Prediction Won",
                source = PointSource.PREDICTION,
                pointsDelta = PointsConfig.WINNER_POINTS + PointsConfig.TOP_PERFORMER_POINTS,
                timestampLabel = "Day 1 · 02:45 PM",
                detail = "TIET vs LNMIIT • Winner + First Goalscorer",
            ),
            PointTransaction(
                id = "tx_hk_pred",
                title = "Hockey Perfect Sweep!",
                source = PointSource.PREDICTION,
                pointsDelta = 550,
                timestampLabel = "Day 1 · 11:30 AM",
                detail = "TIET vs NITK • Winner + Margin + POTM + Sweep Bonus",
            ),
            PointTransaction(
                id = "tx_hk_att",
                title = "Venue Check-In · Turf Oval",
                source = PointSource.ATTENDANCE,
                pointsDelta = PointsConfig.VENUE_CHECKIN_POINTS,
                timestampLabel = "Day 1 · 10:35 AM",
                detail = "GPS (42m) + Live Photo Verified",
            ),
            PointTransaction(
                id = "tx_reg_khokho",
                title = "Event Registration · Kho-Kho Sprint Cup",
                source = PointSource.BONUS,
                pointsDelta = PointsConfig.REGISTRATION_BONUS,
                timestampLabel = "Day 1 · 09:48 AM",
                detail = "Team Patiala Pacers (9 members)",
            ),
            PointTransaction(
                id = "tx_reg_chess",
                title = "Event Registration · Chaturanga → Gukesh Blitz",
                source = PointSource.BONUS,
                pointsDelta = PointsConfig.REGISTRATION_BONUS,
                timestampLabel = "Day 1 · 09:15 AM",
                detail = "Team Patiala Pawns (4 members)",
            ),
            PointTransaction(
                id = "tx_welcome",
                title = "AADI Athlete Onboarding Bonus",
                source = PointSource.BONUS,
                pointsDelta = PointsConfig.SIGNUP_WELCOME_POINTS,
                timestampLabel = "Day 1 · 09:00 AM",
                detail = "Welcome to URJA 2027",
            ),
        ),
    )
        private set
    private var serverPredictionLedger by mutableStateOf<List<PointTransaction>>(emptyList())
    private var serverLeaderboards by mutableStateOf<PointsLeaderboardSnapshot?>(null)

    var feedbackMessage by mutableStateOf<String?>(null)
        private set

    // Effortless 1-tap Quick-Jump & Amusement state
    var udaanSubTabIndex by mutableIntStateOf(0)
        private set
    var vijaySubTabIndex by mutableIntStateOf(0)
        private set
    var aadiScrollToEventsTick by mutableIntStateOf(0)
        private set
    var isGlobalSearchOpen by mutableStateOf(false)
        private set
    var celebrationTick by mutableIntStateOf(0)
        private set
    var campusHypeCount by mutableIntStateOf(2847)
        private set

    // Interactive engagement states: match reminders, live stadium crowd battle, mini-game bonuses
    var starredMatchIds by mutableStateOf<Set<String>>(setOf("m_cric_live"))
        private set
    var claimedBonusIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var crowdCheerTeamA by mutableIntStateOf(1420)
        private set
    var crowdCheerTeamB by mutableIntStateOf(1195)
        private set

    private var seqCounter = 500

    // --- Async catalogue snapshot (E0.6) ---
    // Every repository read is suspend, so the store loads once and exposes plain state that
    // composables read synchronously. A real backend (Firebase, Ktor) only changes loadInitialData.
    var aadiSports by mutableStateOf<List<HeritageSport>>(emptyList())
        private set
    var virasatSports by mutableStateOf<List<HeritageSport>>(emptyList())
        private set
    var legends by mutableStateOf<List<LegendProfile>>(emptyList())
        private set
    var pastEditions by mutableStateOf<List<PastEdition>>(emptyList())
        private set
    var udaanMilestones by mutableStateOf<List<TransformationMilestone>>(emptyList())
        private set
    var futureChampions by mutableStateOf<List<FutureChampion>>(emptyList())
        private set
    var events by mutableStateOf<List<SportEvent>>(emptyList())
        private set
    var venues by mutableStateOf<List<VenueInfo>>(emptyList())
        private set
    private var seedLeaderboard by mutableStateOf<List<LeaderboardEntry>>(emptyList())

    var isDataLoaded by mutableStateOf(false)
        private set

    /** Loads every repository into snapshot state. Safe to call more than once. */
    suspend fun loadInitialData() {
        if (isDataLoaded) return
        aadiSports = catalogRepo.getAadiOriginSports()
        virasatSports = catalogRepo.getVirasatTraditionalSports()
        legends = catalogRepo.getLegends()
        pastEditions = catalogRepo.getPastEditions()
        udaanMilestones = catalogRepo.getUdaanMilestones()
        futureChampions = catalogRepo.getVijayFutureChampions()
        events = catalogRepo.getEvents()
        venues = catalogRepo.getVenues()
        refreshMatches()
        goodies = engagementRepo.getGoodies()
        seedLeaderboard = engagementRepo.getSeedLeaderboard()
        isDataLoaded = true
    }

    suspend fun refreshMatches() {
        loadMatches(preserveLastKnownOnFailure = false)
    }

    private suspend fun refreshMatchesPreservingLastKnown() {
        loadMatches(preserveLastKnownOnFailure = true)
    }

    private suspend fun loadMatches(preserveLastKnownOnFailure: Boolean) {
        isMatchDataLoading = true
        matchDataLoadFailed = false
        if (isAuthenticatedFirebaseSession && !preserveLastKnownOnFailure) {
            matches = emptyList()
        }
        try {
            matches = matchRepo.getInitialMatches()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            matchDataLoadFailed = true
            if (isAuthenticatedFirebaseSession && !preserveLastKnownOnFailure) {
                matches = emptyList()
            }
        } finally {
            isMatchDataLoading = false
        }
    }

    suspend fun collectLiveMatchFeed() {
        if (!matchRepo.supportsLiveMatchFeed) return
        if (authRepo is FirebaseUrjaRepository && currentUser?.id == "demo_athlete") return

        liveFeedConnectionState = LiveFeedConnectionState.CONNECTING
        try {
            matchRepo.observeLiveMatchFeed().collect { updates ->
                liveFeedConnectionState = LiveFeedConnectionState.CONNECTED
                lastLiveFeedUpdateAtMillis = updates
                    .maxOfOrNull(LiveMatchFeedUpdate::updatedAtMillis)
                    ?: lastLiveFeedUpdateAtMillis

                val byMatchId = updates.associateBy(LiveMatchFeedUpdate::matchId)
                val completed = updates
                    .asSequence()
                    .filter { it.status == MatchStatus.COMPLETED }
                    .map(LiveMatchFeedUpdate::matchId)
                    .filterNot(completedFeedMatchIds::contains)
                    .toSet()

                matches = matches.map { match ->
                    val update = byMatchId[match.id] ?: return@map match
                    if (match.status == MatchStatus.COMPLETED) return@map match
                    match.copy(
                        scoreA = update.scoreA,
                        scoreB = update.scoreB,
                        status = update.status,
                    )
                }

                if (completed.isNotEmpty()) {
                    refreshMatchesPreservingLastKnown()
                    if (matchDataLoadFailed) {
                        liveFeedConnectionState = LiveFeedConnectionState.STALE
                    } else {
                        completedFeedMatchIds += completed
                    }
                }
            }
            if (liveFeedConnectionState != LiveFeedConnectionState.IDLE) {
                liveFeedConnectionState = LiveFeedConnectionState.STALE
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            liveFeedConnectionState = LiveFeedConnectionState.STALE
        }
    }

    // Synchronous lookups over the loaded snapshot, for route-driven screens.
    fun sportById(sportId: String): HeritageSport? =
        (aadiSports + virasatSports).firstOrNull { it.id == sportId }

    fun legendById(legendId: String): LegendProfile? = legends.firstOrNull { it.id == legendId }

    fun venueById(venueId: String): VenueInfo? = venues.firstOrNull { it.id == venueId }

    /**
     * Exact E4.4 invariant: points balance ALWAYS equals the sum of all ledger entries.
     */
    val pointsBalance: Int
        get() = transactions.sumOf { it.pointsDelta }

    private val mustUseServerRewards: Boolean
        get() = authRepo is FirebaseUrjaRepository && currentUser?.id != "demo_athlete"

    private val isServerRewardsSession: Boolean
        get() = rewardsRepo != null && mustUseServerRewards && currentUser != null

    val isDemoSession: Boolean
        get() = authRepo !is FirebaseUrjaRepository || currentUser?.id == "demo_athlete"

    val isAuthenticatedFirebaseSession: Boolean
        get() = authRepo is FirebaseUrjaRepository &&
            currentUser != null &&
            currentUser?.id != "demo_athlete"

    val totalEarnedPoints: Int
        get() = transactions.filter { it.pointsDelta > 0 }.sumOf { it.pointsDelta }

    val nextRewardTierTarget: Int
        get() = when {
            pointsBalance < 250 -> 250
            pointsBalance < 500 -> 500
            pointsBalance < 800 -> 800
            pointsBalance < 1200 -> 1200
            else -> 1500
        }

    val nextRewardTierLabel: String
        get() = when (nextRewardTierTarget) {
            250 -> "Four Eras Pin Pack (250 pts)"
            500 -> "VIP Finals Pass (500 pts)"
            800 -> "Official URJA Jersey (800 pts)"
            1200 -> "Champion Varsity Hoodie (1,200 pts)"
            else -> "Grand Champion Legend (1,500 pts)"
        }

    val individualLeaderboard: List<LeaderboardEntry>
        get() {
            val user = currentUser
            serverLeaderboards?.let { return it.individuals }
            val me = LeaderboardEntry(
                id = user?.id ?: "guest_me",
                name = user?.name ?: "You (Guest)",
                college = user?.college ?: "TIET Patiala",
                points = if (usesServerPoints) 0 else totalEarnedPoints,
                accuracyPercent = if (usesServerPoints) 0 else computePredictionAccuracy(),
                isCurrentUser = true,
            )
            if (usesServerPoints) return listOf(me)
            return (seedLeaderboard + me).sortedByDescending { it.points }
        }

    val currentUserRank: Int
        get() = individualLeaderboard.indexOfFirst { it.isCurrentUser }.let { if (it < 0) 1 else it + 1 }

    val collegeStandings: List<CollegeStanding>
        get() {
            serverLeaderboards?.let { return it.colleges }
            val myCollege = currentUser?.college ?: "TIET Patiala"
            return individualLeaderboard
                .groupBy { it.college }
                .map { (college, entries) ->
                    CollegeStanding(
                        college = college,
                        totalPoints = entries.sumOf { it.points },
                        participantsCount = entries.size,
                        isUserCollege = college == myCollege,
                    )
                }
                .sortedByDescending { it.totalPoints }
        }

    private val usesServerPoints: Boolean
        get() = pointsRepo != null &&
            !(authRepo is FirebaseUrjaRepository && currentUser?.id == "demo_athlete")

    // --- Navigation (E0.5) ---

    fun finishIntro() {
        hasFinishedIntro = true
        backStack = if (isSignedIn) {
            listOf(UrjaRoute.Hub)
        } else {
            listOf(UrjaRoute.Welcome)
        }
    }

    fun markIntroSeen() {
        hasFinishedIntro = true
    }

    fun replayIntro() {
        backStack = backStack + UrjaRoute.Intro
    }

    fun navigate(route: UrjaRoute) {
        if (currentRoute == route) return
        backStack = backStack + route
    }

    fun replaceRoot(route: UrjaRoute) {
        backStack = listOf(route)
    }

    fun popBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack = backStack.dropLast(1)
        return true
    }

    fun selectEra(era: UrjaEra) {
        activeEra = era
        isGlobalSearchOpen = false
        if (currentRoute != UrjaRoute.Hub) {
            backStack = listOf(UrjaRoute.Hub)
        }
    }

    fun setUdaanSubTab(index: Int) {
        udaanSubTabIndex = index.coerceIn(0, 2)
    }

    fun setVijaySubTab(index: Int) {
        vijaySubTabIndex = index.coerceIn(0, 3)
    }

    fun openGlobalSearch() {
        isGlobalSearchOpen = true
    }

    fun closeGlobalSearch() {
        isGlobalSearchOpen = false
    }

    fun tapCampusHype() {
        campusHypeCount += 1
        celebrationTick += 1
    }

    fun triggerCelebration() {
        celebrationTick += 1
    }

    fun toggleStarMatch(matchId: String) {
        val wasStarred = matchId in starredMatchIds
        starredMatchIds = if (wasStarred) starredMatchIds - matchId else starredMatchIds + matchId
        val m = getMatchById(matchId)
        feedbackMessage = if (wasStarred) {
            "Removed reminder for ${m?.teamAShort ?: "match"} vs ${m?.teamBShort ?: ""}."
        } else {
            "Match alert set for ${m?.teamAShort ?: "match"} vs ${m?.teamBShort ?: ""}!"
        }
    }

    fun cheerLiveTeamA() {
        crowdCheerTeamA += 1
        campusHypeCount += 1
    }

    fun cheerLiveTeamB() {
        crowdCheerTeamB += 1
        campusHypeCount += 1
    }

    /**
     * Awards a one-time interactive fest challenge bonus (Archery Bullseye, Virasat Quiz, Daily Energy Drop)
     * while strictly preserving the E4.4 points ledger invariant.
     */
    fun claimInteractiveBonus(
        bonusId: String,
        title: String,
        detail: String,
        points: Int,
    ): Boolean {
        if (mustUseServerRewards) {
            feedbackMessage = "Interactive challenge rewards are not available until the challenge is verified by the server."
            return false
        }
        if (bonusId in claimedBonusIds || points <= 0) return false
        claimedBonusIds = claimedBonusIds + bonusId
        seqCounter++
        val tx = PointTransaction(
            id = "tx_play_$seqCounter",
            title = title,
            source = PointSource.BONUS,
            pointsDelta = points,
            timestampLabel = "Just now",
            detail = detail,
        )
        transactions = listOf(tx) + transactions
        feedbackMessage = "$title — +$points pts added to your balance!"
        celebrationTick += 1
        persistUserState()
        return true
    }

    // 1-Tap Quick-Jump Shortcuts (Effortless Fest Navigation)
    fun jumpToEvents() {
        selectEra(UrjaEra.AADI)
        aadiScrollToEventsTick += 1
    }

    fun jumpToLive() {
        udaanSubTabIndex = 0
        selectEra(UrjaEra.UDAAN)
    }

    fun jumpToSchedule() {
        udaanSubTabIndex = 0
        selectEra(UrjaEra.UDAAN)
    }

    fun jumpToVenues() {
        udaanSubTabIndex = 2
        selectEra(UrjaEra.UDAAN)
    }

    fun jumpToPredict() {
        vijaySubTabIndex = 0
        selectEra(UrjaEra.VIJAY)
    }

    fun jumpToCheckIn() {
        vijaySubTabIndex = 1
        selectEra(UrjaEra.VIJAY)
    }

    fun jumpToPoints() {
        vijaySubTabIndex = 2
        selectEra(UrjaEra.VIJAY)
    }

    fun jumpToGoodies() {
        vijaySubTabIndex = 3
        selectEra(UrjaEra.VIJAY)
    }

    // --- Mandatory Google Sign-In (E1.3 – E1.6) ---

    suspend fun signInWithGoogle(): Result<UserProfile> {
        userStatePersistenceStatus = UserStatePersistenceStatus.IDLE
        userStatePersistenceError = null
        predictionPersistenceStatus = PredictionPersistenceStatus.IDLE
        predictionPersistenceError = null
        val result = authRepo.signInWithGoogle()
        result.onSuccess { profile ->
            completeSignIn(profile, "Welcome, ${profile.name}!")
        }
        result.onFailure { error ->
            if (error is UserStatePersistenceException) {
                if (authRepo is FirebaseUrjaRepository) clearUserState()
                userStatePersistenceStatus = UserStatePersistenceStatus.FAILED
                userStatePersistenceError = error.message
            }
        }
        return result
    }

    suspend fun signInWithDemoAccount() {
        val demo = authRepo.demoUser()
        completeSignIn(demo, "Signed in with Demo Athlete Pass (${demo.name} · ${demo.college}).")
    }

    private fun completeSignIn(profile: UserProfile, toast: String) {
        hasFinishedIntro = true
        currentUser = profile
        val firebaseDemoSession = authRepo is FirebaseUrjaRepository && profile.id == "demo_athlete"
        if (authRepo is FirebaseUrjaRepository) {
            completedFeedMatchIds.clear()
            liveFeedConnectionState = LiveFeedConnectionState.IDLE
            lastLiveFeedUpdateAtMillis = null
            storeScope.launch { refreshMatches() }
        }
        if (authRepo is FirebaseUrjaRepository && !firebaseDemoSession) clearUserState()
        backStack = listOf(UrjaRoute.Hub)
        feedbackMessage = toast
        celebrationTick += 1
        userStatePersistenceError = null
        userStatePersistenceStatus = if (userStateRepo != null) {
            UserStatePersistenceStatus.LOADING
        } else {
            UserStatePersistenceStatus.IDLE
        }
        predictionPersistenceStatus = if (predictionRepo != null) {
            PredictionPersistenceStatus.LOADING
        } else {
            PredictionPersistenceStatus.IDLE
        }
        predictionPersistenceError = null
        userStateRepo?.takeUnless { firebaseDemoSession }?.let { repo ->
            storeScope.launch {
                try {
                    val st = repo.loadUserState(profile.id)
                    if (currentUser?.id != profile.id) return@launch
                    if (st != null) {
                        if (rewardsRepo == null || firebaseDemoSession) {
                            registrations = st.registrations
                            if (predictionRepo == null) predictions = st.predictions.toMap()
                            checkIns = st.checkIns.toMap()
                            transactions = st.transactions.filterNot { it.source == PointSource.PREDICTION }
                            syncPredictionLedger()
                            redeemedVouchers = st.redeemedVouchers
                        }
                        starredMatchIds = st.starredMatchIds.toSet()
                        claimedBonusIds = st.claimedBonusIds.toSet()
                    }
                    userStatePersistenceStatus = UserStatePersistenceStatus.LOADED
                    userStatePersistenceError = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    updateUserStatePersistence(
                        profile.id,
                        UserStatePersistenceStatus.FAILED,
                        e.message ?: "Unable to load user state.",
                    )
                }
            }
            rewardsRepo?.takeUnless { firebaseDemoSession }?.let { repo ->
                storeScope.launch {
                    try {
                        val snapshot = repo.loadRewardsSnapshot()
                        if (currentUser?.id != profile.id) return@launch
                        applyRewardsSnapshot(snapshot)
                        userStatePersistenceError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (currentUser?.id != profile.id) return@launch
                        feedbackMessage = "Rewards could not be loaded: ${e.message ?: "Unknown error"}"
                    }
                }
            }
        }
        predictionRepo?.takeUnless { firebaseDemoSession }?.let { repo ->
            storeScope.launch {
                try {
                    val loaded = repo.loadPredictions()
                    if (currentUser?.id != profile.id) return@launch
                    predictions = loaded
                    predictionPersistenceStatus = PredictionPersistenceStatus.LOADED
                    predictionPersistenceError = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (currentUser?.id != profile.id) return@launch
                    predictionPersistenceStatus = PredictionPersistenceStatus.FAILED
                    predictionPersistenceError = e.message ?: "Unable to load predictions."
                }
            }
        }
        pointsRepo?.takeUnless { firebaseDemoSession }?.let { repo ->
            storeScope.launch {
                try {
                    val ledger = repo.loadPredictionLedger()
                    val leaderboards = repo.loadLeaderboards()
                    if (currentUser?.id != profile.id) return@launch
                    serverPredictionLedger = ledger
                    serverLeaderboards = leaderboards
                    syncPredictionLedger()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (currentUser?.id != profile.id) return@launch
                    feedbackMessage = "Points could not be loaded: ${e.message ?: "Unknown error"}"
                }
            }
        }
    }

    private fun updateUserStatePersistence(
        uid: String,
        status: UserStatePersistenceStatus,
        error: String? = null,
    ) {
        if (currentUser?.id != uid) return
        userStatePersistenceStatus = status
        userStatePersistenceError = error
    }

    private fun clearUserState() {
        registrations = emptyList()
        predictions = emptyMap()
        checkIns = emptyMap()
        transactions = emptyList()
        serverPredictionLedger = emptyList()
        serverLeaderboards = null
        redeemedVouchers = emptyList()
        pendingRedemptionIds = emptySet()
        redemptionRequestIds = emptyMap()
        starredMatchIds = emptySet()
        claimedBonusIds = emptySet()
        predictionPersistenceStatus = PredictionPersistenceStatus.IDLE
        predictionPersistenceError = null
    }

    /** Restores a previously established session on app launch; false when no athlete is signed in. */
    suspend fun restoreSession(): Boolean {
        val profile = authRepo.restoreSession() ?: return false
        completeSignIn(profile, "Welcome back, ${profile.name}!")
        return true
    }

    fun signOut() {
        val wasFirebase = authRepo is FirebaseUrjaRepository && currentUser?.id != "demo_athlete"
        // Drop the previous athlete's data so a different account can't inherit it.
        if (wasFirebase) {
            clearUserState()
        }
        currentUser = null
        completedFeedMatchIds.clear()
        liveFeedConnectionState = LiveFeedConnectionState.IDLE
        lastLiveFeedUpdateAtMillis = null
        userStatePersistenceStatus = UserStatePersistenceStatus.IDLE
        userStatePersistenceError = null
        predictionPersistenceStatus = PredictionPersistenceStatus.IDLE
        predictionPersistenceError = null
        activeEra = UrjaEra.AADI
        backStack = listOf(UrjaRoute.Welcome)
        feedbackMessage = "Signed out safely."
        storeScope.launch { authRepo.signOut() }
    }

    /**
     * True while a signed-in athlete still has to finish the mandatory profile form.
     * Profiles saved by an earlier session carry the completed details, so a returning
     * athlete (or a new device) goes straight into the app.
     */
    val needsProfileSetup: Boolean
        get() = currentUser?.hasCompletedProfile != true

    /**
     * Saves the mandatory academic + contact details onto the Google-verified profile and
     * pushes them to the backend so the next sign-in can skip the form.
     */
    suspend fun completeProfile(
        rollNumber: String,
        branch: String,
        college: String,
        phone: String,
    ): Result<UserProfile> {
        val user = currentUser
            ?: return Result.failure(IllegalStateException("Sign in again to finish your profile."))
        val cleanRoll = rollNumber.trim()
        val cleanBranch = branch.trim()
        val cleanCollege = college.trim()
        val cleanPhone = phone.trim()
        if (cleanRoll.length < 3) {
            return Result.failure(IllegalArgumentException("Enter your roll number."))
        }
        if (cleanBranch.length < 2) {
            return Result.failure(IllegalArgumentException("Enter your branch."))
        }
        if (cleanCollege.length < 3) {
            return Result.failure(IllegalArgumentException("Enter your college name."))
        }
        if (cleanPhone.length != 10 || !cleanPhone.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit phone number."))
        }
        val updated = user.copy(
            rollNumber = cleanRoll,
            branch = cleanBranch,
            college = cleanCollege,
            phone = cleanPhone,
            profileComplete = true,
        )
        // Persist first so a backend failure keeps the athlete on the form with an error
        // instead of silently letting them in with an unsaved profile.
        val saved = profileRepo?.saveProfile(updated) ?: Result.success(Unit)
        if (saved.isFailure) {
            return Result.failure(
                saved.exceptionOrNull() ?: IllegalStateException("Could not save your profile. Try again."),
            )
        }
        currentUser = updated
        feedbackMessage = "Profile saved — welcome to URJA'27, ${updated.name.substringBefore(" ")}!"
        celebrationTick += 1
        return Result.success(updated)
    }

    // --- Settings & Preferences (E1.2, E1.7) ---

    fun toggleReducedMotion(enabled: Boolean) {
        reducedMotionEnabled = enabled
    }

    fun updateNotificationPrefs(prefs: NotificationPrefs) {
        notificationPrefs = prefs
    }

    // --- Live Simulation & Match State Progression (E0.6, E3.4) ---

    fun tickLiveMatches() {
        if (authRepo is FirebaseUrjaRepository && currentUser?.id != "demo_athlete") return
        liveTickCount++
        matches = matches.map { matchRepo.simulateLiveScoreTick(it, liveTickCount) }
        lastLiveSyncLabel = "Live • updated ${liveTickCount * 5}s ago"
    }

    fun startUpcomingMatchForDemo(matchId: String) {
        val target = matches.firstOrNull { it.id == matchId } ?: return
        if (target.status != MatchStatus.UPCOMING) return
        val started = target.copy(
            status = MatchStatus.LIVE,
            countdownLabel = "LIVE NOW",
            clockOrDetail = "1st Half / Period • Predictions now LOCKED",
            scoreA = "12",
            scoreB = "10",
            lockedAtLabel = "Locked at ${target.startTimeLabel}",
            streamViewers = 940,
        )
        matches = matches.map { if (it.id == matchId) started else it }
        feedbackMessage = "${target.teamAShort} vs ${target.teamBShort} is now LIVE! Predictions are locked."
    }

    fun finalizeMatchAndAutoGrade(
        matchId: String,
        officialWinner: String? = null,
        officialBonusAnswers: Map<String, String>? = null,
    ) {
        if (usesServerPoints) {
            feedbackMessage = "Match results and prediction points are managed by the server."
            return
        }
        val target = matches.firstOrNull { it.id == matchId } ?: return
        if (target.status == MatchStatus.COMPLETED) return

        val existingPred = predictions[matchId]
        val resolvedWinner = officialWinner ?: existingPred?.pickedWinner ?: target.teamA
        val resolvedBonus = officialBonusAnswers ?: target.bonusQuestions.associate { q ->
            q.id to (existingPred?.bonusAnswers?.get(q.id) ?: q.options.first())
        }

        val updatedQuestions = target.bonusQuestions.map { q ->
            q.copy(officialAnswer = resolvedBonus[q.id])
        }
        val finalScoreA = if (target.scoreA == "—") (if (resolvedWinner == target.teamA) "3" else "1") else target.scoreA
        val finalScoreB = if (target.scoreB == "—") (if (resolvedWinner == target.teamB) "3" else "1") else target.scoreB

        val completedMatch = target.copy(
            status = MatchStatus.COMPLETED,
            countdownLabel = "COMPLETED",
            scoreA = finalScoreA,
            scoreB = finalScoreB,
            clockOrDetail = "$resolvedWinner won • Final result official",
            officialWinner = resolvedWinner,
            lockedAtLabel = target.lockedAtLabel ?: "Locked at ${target.startTimeLabel}",
            bonusQuestions = updatedQuestions,
        )
        matches = matches.map { if (it.id == matchId) completedMatch else it }

        if (existingPred != null && !existingPred.isGraded) {
            val graded = grader.gradePrediction(
                match = completedMatch,
                prediction = existingPred,
                officialWinner = resolvedWinner,
                officialBonusAnswers = resolvedBonus,
            )
            predictions = predictions + (matchId to graded)
            if (graded.pointsAwarded > 0) {
                seqCounter++
                val tx = PointTransaction(
                    id = "tx_grade_$seqCounter",
                    title = if (graded.perfectSweepEarned) {
                        "Perfect Sweep · ${target.teamAShort} vs ${target.teamBShort}"
                    } else {
                        "Prediction Won · ${target.teamAShort} vs ${target.teamBShort}"
                    },
                    source = PointSource.PREDICTION,
                    pointsDelta = graded.pointsAwarded,
                    timestampLabel = "Just now",
                    detail = graded.gradingBreakdown.firstOrNull() ?: "Auto-graded on final result",
                )
                transactions = listOf(tx) + transactions
                feedbackMessage = "Final result posted! +${graded.pointsAwarded} prediction pts awarded automatically!"
                celebrationTick += 1
                persistUserState()
            } else {
                feedbackMessage = "Final result posted ($resolvedWinner won). Better luck on the next fixture!"
                persistUserState()
            }
        } else {
            feedbackMessage = "Final result posted: $resolvedWinner defeated ${if (resolvedWinner == target.teamA) target.teamB else target.teamA}."
        }
    }

    // --- Event Registration with Team Size Validation (E2.5) ---

    suspend fun registerTeamForEvent(
        eventId: String,
        teamName: String,
        captainContact: String,
        members: List<String>,
    ): Result<EventRegistration> {
        val event = events.firstOrNull { it.id == eventId }
            ?: return Result.failure(IllegalArgumentException("Event not found."))
        if (!event.registrationOpen) {
            return Result.failure(IllegalArgumentException("Registration deadline has passed for ${event.name}."))
        }
        val cleanTeam = teamName.trim()
        if (cleanTeam.length < 2) {
            return Result.failure(IllegalArgumentException("Enter a valid team or participant name."))
        }
        val cleanMembers = members.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanMembers.size < event.minTeamSize || cleanMembers.size > event.maxTeamSize) {
            val range = if (event.minTeamSize == event.maxTeamSize) {
                "exactly ${event.minTeamSize}"
            } else {
                "between ${event.minTeamSize} and ${event.maxTeamSize}"
            }
            return Result.failure(
                IllegalArgumentException("${event.name} requires $range member(s). You listed ${cleanMembers.size}."),
            )
        }
        if (captainContact.trim().length < 7) {
            return Result.failure(IllegalArgumentException("Enter a valid captain phone number or email."))
        }

        seqCounter++
        val registration = EventRegistration(
            id = "reg_$seqCounter",
            eventId = event.id,
            eventName = event.name,
            teamName = cleanTeam,
            captainContact = captainContact.trim(),
            members = cleanMembers,
            status = RegistrationStatus.PENDING,
            submittedAtLabel = "Submitted just now",
        )
        if (mustUseServerRewards) {
            val uid = currentUser?.id
                ?: return Result.failure(IllegalStateException("Sign in to register for events."))
            val repository = rewardsRepo
                ?: return Result.failure(IllegalStateException("Event registration is unavailable."))
            feedbackMessage = "Submitting team registration for ${event.name}."
            return try {
                val saved = repository.registerTeamForEvent(registration)
                if (currentUser?.id != uid) {
                    return Result.failure(IllegalStateException("The signed-in account changed."))
                }
                registrations = registrations.filterNot { it.eventId == eventId } + saved
                try {
                    applyRewardsSnapshot(repository.loadRewardsSnapshot())
                    feedbackMessage = "Team \"${saved.teamName}\" submitted for ${saved.eventName}! Status: Pending Review."
                } catch (refreshError: CancellationException) {
                    throw refreshError
                } catch (refreshError: Exception) {
                    feedbackMessage = "Registration saved, but rewards could not be refreshed: ${refreshError.message ?: "Unknown error"}"
                }
                celebrationTick += 1
                Result.success(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentUser?.id == uid) {
                    feedbackMessage = "Registration could not be saved: ${e.message ?: "Unknown error"}"
                }
                Result.failure(e)
            }
        }
        val alreadyRegistered = registrations.any { it.eventId == eventId }
        registrations = registrations.filterNot { it.eventId == eventId } + registration

        if (!alreadyRegistered) {
            seqCounter++
            val tx = PointTransaction(
                id = "tx_reg_$seqCounter",
                title = "Event Registration · ${event.name}",
                source = PointSource.BONUS,
                pointsDelta = PointsConfig.REGISTRATION_BONUS,
                timestampLabel = "Just now",
                detail = "Team $cleanTeam (${cleanMembers.size} members)",
            )
            transactions = listOf(tx) + transactions
        }
        feedbackMessage = "Team \"$cleanTeam\" submitted for ${event.name}! Status: Pending Review."
        celebrationTick += 1
        persistUserState()
        return Result.success(registration)
    }

    // --- Match Predictions (E4.1 – E4.3) ---

    fun savePrediction(
        matchId: String,
        pickedWinner: String,
        bonusAnswers: Map<String, String>,
    ): Result<UserPrediction> {
        val match = matches.firstOrNull { it.id == matchId }
            ?: return Result.failure(IllegalArgumentException("Match not found."))
        if (!grader.canPredict(match)) {
            return Result.failure(
                IllegalArgumentException("Predictions are locked because ${match.teamAShort} vs ${match.teamBShort} has already started."),
            )
        }
        val prediction = UserPrediction(
            matchId = matchId,
            pickedWinner = pickedWinner,
            bonusAnswers = bonusAnswers,
            savedAtLabel = "Saved before lock",
        )
        val repository = predictionRepo
        if (repository != null) {
            val uid = currentUser?.id
                ?: return Result.failure(IllegalStateException("Sign in to save predictions."))
            predictionPersistenceStatus = PredictionPersistenceStatus.SAVING
            predictionPersistenceError = null
            val queued = predictionSaveRequests.trySend(PredictionSaveRequest(uid, prediction))
            if (queued.isFailure) {
                val error = queued.exceptionOrNull() ?: IllegalStateException("Unable to queue prediction.")
                predictionPersistenceStatus = PredictionPersistenceStatus.FAILED
                predictionPersistenceError = error.message
                return Result.failure(error)
            }
            feedbackMessage = "Saving prediction for ${match.teamAShort} vs ${match.teamBShort}."
            return Result.success(prediction)
        }
        predictions = predictions + (matchId to prediction)
        feedbackMessage = "Prediction saved for ${match.teamAShort} vs ${match.teamBShort} ($pickedWinner)!"
        celebrationTick += 1
        persistUserState()
        return Result.success(prediction)
    }

    // --- Venue Attendance Check-In (E4.7) ---

    fun submitVenueCheckIn(
        matchId: String,
        photoSourceLabel: String,
        distanceMeters: Int,
    ): Result<VenueCheckInRecord> {
        if (mustUseServerRewards) {
            val message = "Use GPS and camera evidence to verify a server-backed check-in."
            feedbackMessage = message
            return Result.failure(IllegalStateException(message))
        }
        val match = matches.firstOrNull { it.id == matchId }
            ?: return Result.failure(IllegalArgumentException("Match not found."))
        if (match.status != MatchStatus.LIVE) {
            return Result.failure(IllegalArgumentException("Venue check-in is only open while a match is LIVE."))
        }
        val existing = checkIns[matchId]
        if (existing != null && existing.status == CheckInStatus.VERIFIED) {
            return Result.failure(IllegalArgumentException("You already verified attendance for this match."))
        }
        val verifiedCount = checkIns.values.count { it.status == CheckInStatus.VERIFIED }
        if (verifiedCount >= PointsConfig.MAX_CHECKINS_PER_DAY) {
            return Result.failure(IllegalArgumentException("Daily check-in limit (${PointsConfig.MAX_CHECKINS_PER_DAY}) reached."))
        }

        if (distanceMeters > PointsConfig.VENUE_GEOFENCE_METERS) {
            val declined = VenueCheckInRecord(
                matchId = matchId,
                venueId = match.venueId,
                venueName = match.venueName,
                photoSourceLabel = photoSourceLabel,
                distanceMeters = distanceMeters,
                status = CheckInStatus.DECLINED,
                pointsAwarded = 0,
                note = "Declined: ${distanceMeters}m from ${match.venueName} (must be within ${PointsConfig.VENUE_GEOFENCE_METERS}m).",
                timestampLabel = "Checked just now",
            )
            checkIns = checkIns + (matchId to declined)
            feedbackMessage = declined.note
            persistUserState()
            return Result.failure(IllegalArgumentException(declined.note))
        }

        val verified = VenueCheckInRecord(
            matchId = matchId,
            venueId = match.venueId,
            venueName = match.venueName,
            photoSourceLabel = photoSourceLabel,
            distanceMeters = distanceMeters,
            status = CheckInStatus.VERIFIED,
            pointsAwarded = PointsConfig.VENUE_CHECKIN_POINTS,
            note = "Verified inside ${match.venueName} (${distanceMeters}m) with photo proof.",
            timestampLabel = "Verified just now",
        )
        checkIns = checkIns + (matchId to verified)
        seqCounter++
        val tx = PointTransaction(
            id = "tx_att_$seqCounter",
            title = "Venue Check-In · ${match.venueName}",
            source = PointSource.ATTENDANCE,
            pointsDelta = PointsConfig.VENUE_CHECKIN_POINTS,
            timestampLabel = "Just now",
            detail = "${match.teamAShort} vs ${match.teamBShort} • GPS ${distanceMeters}m + Photo",
        )
        transactions = listOf(tx) + transactions
        feedbackMessage = "Check-in verified at ${match.venueName}! +${PointsConfig.VENUE_CHECKIN_POINTS} pts added."
        celebrationTick += 1
        persistUserState()
        return Result.success(verified)
    }

    suspend fun submitVenueCheckInWithEvidence(
        matchId: String,
        evidence: CheckInEvidence,
    ): Result<VenueCheckInRecord> {
        val repository = rewardsRepo
        val uid = currentUser?.id
        if (!isServerRewardsSession || repository == null || uid == null) {
            return Result.failure(IllegalStateException("Server-verified check-in is unavailable."))
        }
        val match = matches.firstOrNull { it.id == matchId }
            ?: return Result.failure(IllegalArgumentException("Match not found."))
        if (match.status != MatchStatus.LIVE) {
            return Result.failure(IllegalArgumentException("Venue check-in is only open while a match is LIVE."))
        }
        return try {
            val checkIn = repository.submitVenueCheckIn(matchId, evidence)
            if (currentUser?.id != uid) return Result.failure(IllegalStateException("The signed-in account changed."))
            checkIns = checkIns + (matchId to checkIn)
            if (checkIn.status == CheckInStatus.VERIFIED) {
                feedbackMessage = checkIn.note
                celebrationTick += 1
            } else {
                feedbackMessage = checkIn.note
            }
            try {
                applyRewardsSnapshot(repository.loadRewardsSnapshot())
            } catch (refreshError: CancellationException) {
                throw refreshError
            } catch (refreshError: Exception) {
                feedbackMessage = "${checkIn.note} Wallet refresh failed: ${refreshError.message ?: "Unknown error"}"
            }
            Result.success(checkIn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            feedbackMessage = "Check-in could not be verified: ${e.message ?: "Unknown error"}"
            Result.failure(e)
        }
    }

    // --- Goodies & Redemption (E4.6) ---

    fun redeemGoodie(goodieId: String): Result<RedeemedVoucher> {
        if (mustUseServerRewards) {
            val message = "Use the server redemption action for this account."
            feedbackMessage = message
            return Result.failure(IllegalStateException(message))
        }
        val item = goodies.firstOrNull { it.id == goodieId }
            ?: return Result.failure(IllegalArgumentException("Goodie not found."))
        if (item.stock <= 0) {
            val msg = "${item.name} is currently out of stock."
            feedbackMessage = msg
            return Result.failure(IllegalStateException(msg))
        }
        if (pointsBalance < item.pointsCost) {
            val deficit = item.pointsCost - pointsBalance
            val msg = "Not enough points — need $deficit more pts for ${item.name}."
            feedbackMessage = msg
            return Result.failure(IllegalStateException(msg))
        }

        seqCounter++
        val code = "URJA27-${item.id.takeLast(3).uppercase()}$seqCounter"
        val voucher = RedeemedVoucher(
            id = "vch_$seqCounter",
            goodieId = item.id,
            goodieName = item.name,
            code = code,
            pointsSpent = item.pointsCost,
            pickupDesk = item.pickupDesk,
            redeemedAtLabel = "Redeemed just now",
        )
        goodies = goodies.map {
            if (it.id == goodieId) it.copy(stock = (it.stock - 1).coerceAtLeast(0)) else it
        }
        redeemedVouchers = listOf(voucher) + redeemedVouchers
        transactions = listOf(
            PointTransaction(
                id = "tx_red_$seqCounter",
                title = "Redeemed · ${item.name}",
                source = PointSource.REDEMPTION,
                pointsDelta = -item.pointsCost,
                timestampLabel = "Just now",
                detail = "Code $code • ${item.pickupDesk}",
            ),
        ) + transactions
        feedbackMessage = "Redeemed ${item.name}! Show code $code at ${item.pickupDesk}."
        celebrationTick += 1
        persistUserState()
        return Result.success(voucher)
    }

    fun redeemGoodieForCurrentUser(goodieId: String) {
        if (!mustUseServerRewards) {
            redeemGoodie(goodieId)
            return
        }
        if (!isServerRewardsSession) {
            feedbackMessage = "Sign in to redeem goodies."
            return
        }
        val repository = rewardsRepo ?: return
        val uid = currentUser?.id ?: return
        if (goodieId in pendingRedemptionIds) return
        val requestId = redemptionRequestIds[goodieId] ?: "redeem_${goodieId}_${Random.nextLong()}"
        redemptionRequestIds = redemptionRequestIds + (goodieId to requestId)
        pendingRedemptionIds = pendingRedemptionIds + goodieId
        feedbackMessage = "Confirming points and stock for redemption."
        storeScope.launch {
            try {
                val voucher = repository.redeemGoodie(goodieId, requestId)
                if (currentUser?.id != uid) return@launch
                redemptionRequestIds = redemptionRequestIds - goodieId
                redeemedVouchers = listOf(voucher) + redeemedVouchers.filterNot { it.id == voucher.id }
                try {
                    applyRewardsSnapshot(repository.loadRewardsSnapshot())
                    feedbackMessage = "Redeemed ${voucher.goodieName}! Show code ${voucher.code} at ${voucher.pickupDesk}."
                } catch (refreshError: CancellationException) {
                    throw refreshError
                } catch (refreshError: Exception) {
                    feedbackMessage = "Redemption succeeded, but rewards could not be refreshed: ${refreshError.message ?: "Unknown error"}"
                }
                celebrationTick += 1
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentUser?.id != uid) return@launch
                try {
                    val snapshot = repository.loadRewardsSnapshot()
                    if (currentUser?.id != uid) return@launch
                    val committed = snapshot.redeemedVouchers.firstOrNull { it.id == requestId }
                    applyRewardsSnapshot(snapshot)
                    if (committed != null) {
                        redemptionRequestIds = redemptionRequestIds - goodieId
                        feedbackMessage = "Redeemed ${committed.goodieName}! Show code ${committed.code} at ${committed.pickupDesk}."
                    } else {
                        feedbackMessage = "Redemption failed: ${e.message ?: "Unknown error"}"
                    }
                } catch (refreshError: CancellationException) {
                    throw refreshError
                } catch (refreshError: Exception) {
                    feedbackMessage = "Redemption could not be confirmed: ${refreshError.message ?: "Unknown error"}"
                }
            } finally {
                pendingRedemptionIds = pendingRedemptionIds - goodieId
            }
        }
    }

    fun reportProblem(message: String) {
        feedbackMessage = message
    }

    fun dismissFeedback() {
        feedbackMessage = null
    }

    private fun persistUserState() {
        val uid = currentUser?.id ?: return
        if (userStateRepo == null) return
        saveRequests.trySend(SaveRequest(uid, snapshotUserState()))
    }

    private fun syncPredictionLedger() {
        transactions = (serverPredictionLedger + transactions.filterNot {
            it.source == PointSource.PREDICTION
        }).distinctBy { it.id }
    }

    private fun applyRewardsSnapshot(snapshot: com.khetantechnologies.urja.data.RewardsSnapshot) {
        goodies = snapshot.goodies
        registrations = snapshot.registrations
        checkIns = snapshot.checkIns
        redeemedVouchers = snapshot.redeemedVouchers
        serverPredictionLedger = snapshot.transactions.filter { it.source == PointSource.PREDICTION }
        transactions = snapshot.transactions
        syncPredictionLedger()
    }

    private fun snapshotUserState() = UserState(
        registrations = registrations,
        predictions = predictions,
        checkIns = checkIns,
        transactions = transactions,
        redeemedVouchers = redeemedVouchers,
        starredMatchIds = starredMatchIds.toList(),
        claimedBonusIds = claimedBonusIds.toList(),
    )

    fun getMatchById(matchId: String): FestMatch? = matches.firstOrNull { it.id == matchId }

    private fun computePredictionAccuracy(): Int {
        val graded = predictions.values.filter { it.isGraded }
        if (graded.isEmpty()) return 80
        val won = graded.count { it.pointsAwarded > 0 }
        return ((won * 100) / graded.size).coerceIn(0, 100)
    }
}
