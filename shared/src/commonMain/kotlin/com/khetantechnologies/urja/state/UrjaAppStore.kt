package com.khetantechnologies.urja.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.khetantechnologies.urja.data.AccountDeletionStrings
import com.khetantechnologies.urja.data.AuthRepository
import com.khetantechnologies.urja.data.SessionRevokedException
import com.khetantechnologies.urja.data.CachedFixtures
import com.khetantechnologies.urja.data.FixtureCache
import com.khetantechnologies.urja.data.NoFixtureCache
import com.khetantechnologies.urja.data.platformFixtureCache
import com.khetantechnologies.urja.data.CachedPoints
import com.khetantechnologies.urja.util.currentTimeMillis
import com.khetantechnologies.urja.data.CatalogRepository
import com.khetantechnologies.urja.model.CollegeInfo
import com.khetantechnologies.urja.model.OTHER_COLLEGE_ID
import com.khetantechnologies.urja.data.FestContentRepository
import com.khetantechnologies.urja.util.currentTimeMillis
import com.khetantechnologies.urja.model.EraContent
import com.khetantechnologies.urja.model.EraHero
import com.khetantechnologies.urja.model.FestConfig
import com.khetantechnologies.urja.model.toHero
import com.khetantechnologies.urja.data.NoPointsCache
import com.khetantechnologies.urja.data.PointsCache
import com.khetantechnologies.urja.data.platformPointsCache
import com.khetantechnologies.urja.data.LeaderboardsDto
import com.khetantechnologies.urja.data.PointsConfigDto
import com.khetantechnologies.urja.data.PointsRepository
import com.khetantechnologies.urja.data.RankDto
import com.khetantechnologies.urja.data.RewardTierDto
import com.khetantechnologies.urja.data.toCollegeStandings
import com.khetantechnologies.urja.data.toEntries
import com.khetantechnologies.urja.data.toTransaction
import com.khetantechnologies.urja.data.UserState
import com.khetantechnologies.urja.data.UserStateRepository
import com.khetantechnologies.urja.data.DefaultPredictionGrader
import com.khetantechnologies.urja.data.DemoUrjaRepository
import com.khetantechnologies.urja.data.FirebaseUrjaRepository
import com.khetantechnologies.urja.data.EngagementCatalogRepository
import com.khetantechnologies.urja.data.MatchRepository
import com.khetantechnologies.urja.data.ProfileRepository
import com.khetantechnologies.urja.data.PredictionGrader
import com.khetantechnologies.urja.data.CheckInError
import com.khetantechnologies.urja.data.CheckInException
import com.khetantechnologies.urja.data.CheckInPhase
import com.khetantechnologies.urja.data.CheckInRepository
import com.khetantechnologies.urja.data.CheckInSnapshot
import com.khetantechnologies.urja.data.CheckInStrings
import com.khetantechnologies.urja.data.PredictionRefusedException
import com.khetantechnologies.urja.data.PredictionRepository
import com.khetantechnologies.urja.location.DeviceLocation
import com.khetantechnologies.urja.location.LocationPermission
import com.khetantechnologies.urja.location.platformDeviceLocation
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
import com.khetantechnologies.urja.notifications.loadNotificationPrefs
import com.khetantechnologies.urja.notifications.persistNotificationPrefs
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.RegistrationStatus
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.FestTab
import com.khetantechnologies.urja.model.isTabRoot
import com.khetantechnologies.urja.navigation.UrjaDeepLink
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.model.VenueInfo
import kotlinx.coroutines.CancellationException
import com.khetantechnologies.urja.data.LiveFeedSnapshot
import com.khetantechnologies.urja.data.LiveFeedUpdate
import com.khetantechnologies.urja.data.mergeLiveFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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
    /** Matches for the demo athlete, who never sees server fixtures (#93). */
    private val demoMatchRepo: MatchRepository = DemoUrjaRepository(),
    /** Server predictions for signed-in athletes (#100); the demo athlete saves on the device. */
    private val predictionRepo: PredictionRepository? = (authRepo as? PredictionRepository),
    /** Venue check-in on the server (#86); the demo athlete has none and can't check in. */
    private val checkInRepo: CheckInRepository? = (authRepo as? CheckInRepository),
    /** One GPS fix per check-in step (#86). */
    private val deviceLocation: DeviceLocation = platformDeviceLocation(),
    /** Wall-clock time, replaceable in tests (#107 content refresh). */
    private val nowMillis: () -> Long = ::currentTimeMillis,
    /** A signed-in athlete's last points on this device: instant balance and offline use. */
    private val pointsCache: PointsCache =
        if (authRepo is FirebaseUrjaRepository) platformPointsCache() else NoPointsCache,
    /** A signed-in athlete's last fixtures on this device: instant launch and offline use. */
    private val fixtureCache: FixtureCache =
        if (authRepo is FirebaseUrjaRepository) platformFixtureCache() else NoFixtureCache,
) {
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private data class SaveRequest(val uid: String, val state: UserState)

    // CONFLATED: a single writer always saves the latest snapshot, so rapid taps cannot
    // land out of order or overwrite newer state with an older one.
    private val saveRequests = Channel<SaveRequest>(Channel.CONFLATED)

    init {
        val repo = userStateRepo
        if (repo != null) {
            storeScope.launch {
                for (request in saveRequests) {
                    repo.saveUserState(request.uid, request.state)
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
    var notificationPrefs by mutableStateOf(loadNotificationPrefs())
        private set

    // Session (E1.6)
    var currentUser by mutableStateOf<UserProfile?>(null)
        private set

    val isSignedIn: Boolean
        get() = currentUser != null

    // Live fest data. Matches belong to the session (#93): a signed-in athlete gets the server's
    // fixtures, the demo athlete gets demo matches, and a signed-out app has none.
    var matches by mutableStateOf<List<FestMatch>>(emptyList())
        private set

    /** Where the current session's matches stand; screens show loading / error / empty from it. */
    var matchesLoad by mutableStateOf<MatchesLoad>(MatchesLoad.Idle)
        private set

    /**
     * True while a real (non-demo) athlete is signed in on a server-backed store. Such a session
     * only ever sees server fixtures, and the demo-only match actions do nothing in it.
     */
    var isServerSession by mutableStateOf(false)
        private set

    // Bumped on every load and on sign-out, so a slow response for an old session is dropped.
    private var matchesGeneration = 0
    var liveTickCount by mutableIntStateOf(0)
        private set
    var lastLiveSyncLabel by mutableStateOf("Live • synced just now")
        private set

    // Live feed (#94): the server's live scores, listened to only while a score screen is visible.
    private var liveFeedUsers = 0
    private var liveFeedJob: Job? = null
    /** The feed's latest documents, re-applied after a fixtures fetch so a newer score isn't lost. */
    private var latestFeed: List<LiveFeedUpdate> = emptyList()
    /** Matches whose COMPLETED feed update already triggered a re-fetch of the official result. */
    private var resultFetchedIds: Set<String> = emptySet()

    /**
     * True while the live feed is answering from the device cache because the server can't be
     * reached (or the listener failed), so scores may be stale. Screens show [lastFeedUpdateMillis].
     */
    var liveFeedFromCache by mutableStateOf(false)
        private set

    /** The newest `updatedAt` in the live feed, in epoch millis; null before any update. */
    var lastFeedUpdateMillis by mutableStateOf<Long?>(null)
        private set

    /** True while a quiet fixtures refresh (pull-to-refresh, app resume) is in flight. */
    var isRefreshing by mutableStateOf(false)
        private set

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

    /** Picks sent to the server and not answered yet, by match ID (#100). */
    var pendingPredictions by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** The server's reason for the last refused pick, by match ID; cleared by the next save. */
    var predictionErrors by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** True when a server session couldn't load the athlete's saved picks; pull-to-refresh retries. */
    var predictionsLoadFailed by mutableStateOf(false)
        private set

    private val pointsRepo: PointsRepository = (authRepo as? PointsRepository) ?: DemoUrjaRepository()

    /**
     * A Firebase athlete's balance, ledger and ranks come only from the server (#102); no client
     * path adds or removes their points. The demo athlete keeps the device ledger.
     */
    val usesServerPoints: Boolean
        get() = isServerSession && pointsRepo.servesServerPoints

    /** The server's leaderboards (#102); `null` until loaded or for the demo athlete. */
    var serverBoards by mutableStateOf<LeaderboardsDto?>(null)
        private set

    /** False while a Firebase athlete's ledger hasn't arrived yet; the UI then shows "…", not 0. */
    var pointsLoaded by mutableStateOf(false)
        private set

    /**
     * When the points on screen were saved on this device, while they are the saved copy: at
     * launch until the server answers, and after a load fails (offline). Null once fresh.
     */
    var pointsSavedAtMillis by mutableStateOf<Long?>(null)
        private set

    /** True when the server couldn't be reached and the saved points are showing. */
    var pointsOffline by mutableStateOf(false)
        private set

    /**
     * True when the server couldn't be reached and nothing is saved on this device, so there is
     * no balance to show at all. The Rewards screen then says so and offers [retryServerPoints].
     */
    var pointsLoadFailed by mutableStateOf(false)
        private set

    /** Bumped by every [loadServerPoints]; only the newest load's answer is applied. */
    private var pointsLoadGeneration = 0

    /** Asks the server again for a Firebase athlete's points (the Retry after a failed load). */
    fun retryServerPoints() {
        if (!usesServerPoints) return
        pointsLoadFailed = false
        storeScope.launch { loadServerPoints() }
    }

    /** Shows the athlete's saved points, if any, while the server is asked. */
    private fun showSavedPoints(uid: String) {
        val saved = pointsCache.read(uid) ?: return
        transactions = saved.ledger.entries.map { it.toTransaction() }
        saved.boards?.let { serverBoards = it }
        saved.config?.let { pointsConfig = it }
        pointsLoaded = true
        pointsSavedAtMillis = saved.savedAtMillis
        pointsOffline = false
    }

    /** Whether [pointsBalance] can be shown: always for the demo athlete, once loaded otherwise. */
    val pointsReady: Boolean
        get() = !usesServerPoints || pointsLoaded

    /** Reward tiers, ranks and point values: the server's config, or the same defaults offline. */
    var pointsConfig by mutableStateOf(PointsConfigDto())
        private set

    /** A server session saves picks through [predictionRepo], never into the device's user state. */
    private val usesServerPredictions: Boolean
        get() = isServerSession && predictionRepo != null

    // Venue check-ins (#86): what the server reports for each match opened on the check-in screen.
    var checkInViews by mutableStateOf<Map<String, CheckInView>>(emptyMap())
        private set

    /** How many Start/Claim steps each match has begun, so a slower status read can't undo one. */
    private val checkInSteps = mutableMapOf<String, Long>()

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
    /** `festConfig/current` (#107): countdown, edition and day → era. Null until published. */
    var festConfig by mutableStateOf<FestConfig?>(null)
        private set

    /** Era hero content (#107), by era. Empty for Firebase users until published. */
    var eraContent by mutableStateOf<Map<UrjaEra, EraContent>>(emptyMap())
        private set

    private val contentRepo: FestContentRepository =
        (catalogRepo as? FestContentRepository) ?: DemoUrjaRepository()
    private var contentGeneration = 0

    /** When the server content last loaded (0 = never), so a resume reloads it at most every 15 minutes. */
    private var contentLoadedAtMillis = 0L

    /** The era of a fest day: from the published config, else the four days walk the four eras. */
    fun eraForDay(dayNumber: Int): UrjaEra = festConfig?.eraForDay(dayNumber) ?: defaultEraForDay(dayNumber)

    /** The hero card for [era], with its hero match applied; null when there is no content. */
    fun eraHero(era: UrjaEra): EraHero? = eraContent[era]?.toHero(matches)

    /**
     * Where an era hero's "Predict & Win" goes (#107): its own match while it can still be
     * predicted, else the next match open for predictions; null when none is open.
     */
    fun predictMatchIdFor(hero: EraHero): String? =
        hero.matchId?.let { id -> matches.firstOrNull { it.id == id } }?.takeIf { grader.canPredict(it) }?.id
            ?: nextPredictableMatch?.id

    /**
     * The legends an era screen lists, by the organisers' `era` (#107). A legend without an era
     * belongs to VIRASAT, the legacy chapter.
     */
    fun legendsFor(era: UrjaEra): List<LegendProfile> =
        legends.filter { (it.era ?: UrjaEra.VIRASAT) == era }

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

    /** Participating colleges for the profile form (#105); empty for the demo catalogue. */
    var colleges by mutableStateOf<List<CollegeInfo>>(emptyList())
        private set

    /** The server catalogue's load state; `IDLE` when the catalogue is the demo one (#105). */
    var catalogueLoad by mutableStateOf(CatalogueLoad.IDLE)
        private set
    private var catalogueGeneration = 0
    private val demoCatalogue: CatalogRepository = DemoUrjaRepository()
    private var seedLeaderboard by mutableStateOf<List<LeaderboardEntry>>(emptyList())

    var isDataLoaded by mutableStateOf(false)
        private set

    /** Loads every repository into snapshot state. Safe to call more than once. */
    suspend fun loadInitialData() {
        if (isDataLoaded) return
        // Server content is read after sign-in (the rules require it); Firebase users never see
        // the sample content meanwhile (#107).
        if (!contentRepo.servesServerContent) applyContent(contentRepo, catalogRepo)
        // Likewise the server catalogue: until an athlete is signed in nothing is shown, and
        // Firebase users never see the demo catalogue (#105).
        if (!catalogRepo.servesServerCatalogue) {
            events = catalogRepo.getEvents()
            venues = catalogRepo.getVenues()
            colleges = catalogRepo.getColleges()
        }
        // A demo-only store has its matches before sign-in (links opened at launch resolve against
        // them). A server-backed store loads them when a session starts, never demo data first.
        if (!matchRepo.servesServerFixtures && currentUser == null) {
            matches = matchRepo.getInitialMatches()
            matchesLoad = MatchesLoad.Ready
        }
        goodies = engagementRepo.getGoodies()
        seedLeaderboard = engagementRepo.getSeedLeaderboard()
        isDataLoaded = true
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

    val totalEarnedPoints: Int
        get() = transactions.filter { it.pointsDelta > 0 }.sumOf { it.pointsDelta }

    val nextRewardTierTarget: Int
        get() = if (usesServerPoints) serverTier().points else when {
            pointsBalance < 250 -> 250
            pointsBalance < 500 -> 500
            pointsBalance < 800 -> 800
            pointsBalance < 1200 -> 1200
            else -> 1500
        }

    val nextRewardTierLabel: String
        get() = if (usesServerPoints) serverTier().label else when (nextRewardTierTarget) {
            250 -> "Four Eras Pin Pack (250 pts)"
            500 -> "VIP Finals Pass (500 pts)"
            800 -> "Official URJA Jersey (800 pts)"
            1200 -> "Champion Varsity Hoodie (1,200 pts)"
            else -> "Grand Champion Legend (1,500 pts)"
        }

    private fun serverTier(): RewardTierDto {
        val tiers = pointsConfig.rewardTiers.sortedBy { it.points }.ifEmpty { listOf(RewardTierDto(0, "")) }
        return tiers.firstOrNull { pointsBalance < it.points } ?: tiers.last()
    }

    /** The rank ladder from `config/points` (demo: the same defaults), by the current balance. */
    private val ranks: List<RankDto>
        get() = pointsConfig.ranks.sortedBy { it.minPoints }.ifEmpty { listOf(RankDto("Athlete", 0)) }

    val rankName: String
        get() = ranks.lastOrNull { pointsBalance >= it.minPoints }?.name ?: ranks.first().name

    /** "PACK HUNTER • TIER 1": the rank and its place on the ladder. */
    val rankTierLabel: String
        get() = "${rankName.uppercase()} • TIER ${ranks.indexOfFirst { it.name == rankName } + 1}"

    /** The next rank up, or null at the top. */
    val nextRank: RankDto?
        get() = ranks.firstOrNull { it.minPoints > pointsBalance }

    /** "Ways to earn" from the configured point values; nothing the server doesn't award. */
    val waysToEarn: List<Pair<String, String>>
        get() = listOf(
            "+${pointsConfig.venueCheckInPoints} 🪙" to "Offline Match Check-In",
            "+${pointsConfig.winnerPoints} 🪙" to "Correct Prediction",
            "+${pointsConfig.perfectSweepBonus} 🪙" to "Perfect Sweep Bonus",
        )

    val individualLeaderboard: List<LeaderboardEntry>
        get() {
            if (usesServerPoints) return serverBoards?.toEntries(currentUser?.college).orEmpty()
            val user = currentUser
            val me = LeaderboardEntry(
                id = user?.id ?: "guest_me",
                name = user?.name ?: "You (Guest)",
                college = user?.college ?: "TIET Patiala",
                points = totalEarnedPoints,
                accuracyPercent = computePredictionAccuracy(),
                isCurrentUser = true,
            )
            return (seedLeaderboard + me).sortedByDescending { it.points }
        }

    val currentUserRank: Int
        get() = if (usesServerPoints) serverBoards?.me?.rank ?: 0 else individualLeaderboard.indexOfFirst { it.isCurrentUser }.let { if (it < 0) 1 else it + 1 }

    val collegeStandings: List<CollegeStanding>
        get() {
            if (usesServerPoints) return serverBoards?.toCollegeStandings(currentUser?.college).orEmpty()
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

    /** A route asked for while signed out (a notification tap), opened by the next sign-in. */
    var pendingRoute by mutableStateOf<UrjaRoute?>(null)
        private set

    /** The bottom tab the stack is rooted on; detail screens opened on top don't change it. */
    val selectedTab: FestTab
        get() = FestTab.of(backStack.firstOrNull()?.takeIf { it.isTabRoot } ?: UrjaRoute.Hub)

    /** False only at Home with nothing open, where system back leaves the app. */
    val canGoBack: Boolean
        get() = backStack.size > 1 || currentRoute != UrjaRoute.Hub

    /**
     * Pushes [route] on top of the stack. A tab route selects that tab instead. When the stack has
     * no tab at its root (for example a route opened before Home was ever shown), Home is placed
     * underneath so back always has somewhere to return to.
     */
    fun navigate(route: UrjaRoute) {
        if (currentRoute == route) return
        if (route.isTabRoot) {
            replaceRoot(route)
            return
        }
        val base = if (backStack.firstOrNull()?.isTabRoot == true) backStack else listOf(UrjaRoute.Hub)
        backStack = base + route
    }

    fun replaceRoot(route: UrjaRoute) {
        backStack = listOf(route)
    }

    /** Closes the top route and opens [route] in its place, e.g. Era detail → Predict. */
    fun replaceTop(route: UrjaRoute) {
        if (backStack.size > 1) backStack = backStack.dropLast(1)
        navigate(route)
    }

    fun selectTab(tab: FestTab) {
        if (backStack == listOf(tab.route)) return
        replaceRoot(tab.route)
    }

    fun popBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack = backStack.dropLast(1)
        return true
    }

    /**
     * System back: closes the most recently opened route. At a tab other than Home it returns to
     * Home. Returns false at Home with nothing open, so the platform can leave the app.
     */
    fun handleBack(): Boolean {
        if (popBack()) return true
        if (currentRoute != UrjaRoute.Hub) {
            replaceRoot(UrjaRoute.Hub)
            return true
        }
        return false
    }

    /** Opens [route] now when signed in; otherwise holds it until the next sign-in completes. */
    fun openWhenSignedIn(route: UrjaRoute) {
        if (isSignedIn) {
            pendingRoute = null
            navigate(knownOrHome(route))
        } else {
            pendingRoute = route
        }
    }

    /**
     * Opens an `urja://` link or notification link (ticket #80). A link that doesn't parse opens
     * Home; a valid one opens now when signed in, or right after the next sign-in.
     */
    fun openDeepLink(uri: String) {
        openWhenSignedIn(UrjaDeepLink.parse(uri) ?: UrjaRoute.Hub)
    }

    /**
     * Venue, sport and legend popups have no "not found" state, so a route to an ID the loaded
     * data doesn't have opens Home instead of an invisible popup. Match screens keep their own
     * "Match not found." state, so match routes pass through.
     */
    private fun knownOrHome(route: UrjaRoute): UrjaRoute {
        val known = when (route) {
            is UrjaRoute.VenueDetail -> venues.any { it.id == route.venueId }
            is UrjaRoute.SportDetail -> (aadiSports + virasatSports).any { it.id == route.sportId }
            is UrjaRoute.LegendDetail -> legends.any { it.id == route.legendId }
            else -> true
        }
        return if (known) route else UrjaRoute.Hub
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
        if (usesServerPoints) return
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
        // Device-only counters: never shown as real numbers to a Firebase athlete (#102).
        if (usesServerPoints) return
        crowdCheerTeamA += 1
        campusHypeCount += 1
    }

    fun cheerLiveTeamB() {
        if (usesServerPoints) return
        crowdCheerTeamB += 1
        campusHypeCount += 1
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
        val result = authRepo.signInWithGoogle()
        result.onSuccess { profile ->
            completeSignIn(profile, "Welcome, ${profile.name}!")
        }
        return result
    }

    suspend fun signInWithApple(): Result<UserProfile> {
        val result = authRepo.signInWithApple()
        result.onSuccess { profile ->
            completeSignIn(profile, "Welcome, ${profile.name}!")
        }
        return result
    }

    suspend fun signInWithDemoAccount() {
        val demo = authRepo.demoUser()
        completeSignIn(demo, "Signed in with Demo Athlete Pass (${demo.name} · ${demo.college}).", isDemo = true)
        // Demo data is local and instant, so it is in place before this returns.
        loadMatches()
    }

    /**
     * When the fixtures on screen were saved on this device, while they are the saved copy: at
     * launch until the server answers, and after a load fails (offline). Null once fresh.
     */
    var fixturesSavedAtMillis by mutableStateOf<Long?>(null)
        private set

    /** True when the server couldn't be reached and the saved fixtures are showing. */
    var fixturesOffline by mutableStateOf(false)
        private set

    /** Shows the athlete's saved fixtures, if any, while the server is asked (server session). */
    private fun showSavedFixtures(uid: String): Boolean {
        val saved = fixtureCache.read(uid) ?: return false
        matches = saved.matches
        matchesLoad = MatchesLoad.Ready
        fixturesSavedAtMillis = saved.savedAtMillis
        fixturesOffline = false
        return true
    }

    /** Fresh fixtures from the server: show them and keep a copy for next time and offline. */
    private fun acceptServerFixtures(fresh: List<FestMatch>) {
        matches = withLatestFeed(fresh)
        matchesLoad = MatchesLoad.Ready
        fixturesSavedAtMillis = null
        fixturesOffline = false
        val uid = currentUser?.id ?: return
        if (isServerSession) fixtureCache.write(CachedFixtures(uid, nowMillis(), fresh))
    }

    /**
     * The generation of the [loadMatches] call still waiting for the server, or null. While saved
     * fixtures show, the list is already [MatchesLoad.Ready], so this (not [matchesLoad]) is how a
     * quiet refresh knows a first load is running and leaves it alone.
     */
    private var loadingGeneration: Int? = null

    /**
     * Loads the session's matches (#93). A server session calls the server and, on failure or an
     * empty list, shows that state: it never falls back to demo matches. Also the Retry action.
     */
    suspend fun loadMatches() {
        if (currentUser == null) return
        val generation = ++matchesGeneration
        loadingGeneration = generation
        val source = if (isServerSession) matchRepo else demoMatchRepo
        // Saved fixtures stay on screen while the server is asked; otherwise show the spinner.
        val showingSaved = isServerSession && fixturesSavedAtMillis != null && matches.isNotEmpty()
        if (!showingSaved) matchesLoad = MatchesLoad.Loading
        val result = try {
            Result.success(source.getInitialMatches())
        } catch (e: CancellationException) {
            if (loadingGeneration == generation) loadingGeneration = null
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (loadingGeneration == generation) loadingGeneration = null
        if (generation != matchesGeneration) return
        result
            .onSuccess {
                if (isServerSession) {
                    acceptServerFixtures(it)
                } else {
                    matches = withLatestFeed(it)
                    matchesLoad = MatchesLoad.Ready
                }
            }
            .onFailure {
                if (showingSaved) {
                    // Offline: keep the saved fixtures, labelled with when they were saved.
                    fixturesOffline = true
                } else {
                    matches = emptyList()
                    matchesLoad = MatchesLoad.Error(MATCHES_LOAD_ERROR)
                }
            }
    }

    /**
     * The next match that can still be predicted, for the "Predict" shortcuts on Home, the era
     * pages and Rewards. Null when nothing is upcoming, so those buttons disable instead of
     * opening a hard-coded demo match (#93).
     */
    val nextPredictableMatch: FestMatch?
        get() = matches
            .filter { grader.canPredict(it) }
            .minWithOrNull(compareBy<FestMatch> { it.dayNumber }.thenBy { it.kickoffAtMillis ?: Long.MAX_VALUE })

    /** Retry from an error state, without blocking the caller. */
    fun retryMatches() {
        storeScope.launch { loadMatches() }
    }

    /**
     * Re-fetches a server session's fixtures without blocking the caller (#94): on app resume,
     * and by pull-to-refresh when [userInitiated]. Does nothing for the demo athlete.
     */
    fun refreshMatches(userInitiated: Boolean = false) {
        if (!isServerSession || currentUser == null) return
        // Restarts the live feed if its listener had failed.
        ensureLiveFeed()
        storeScope.launch { refreshMatchesNow(userInitiated) }
        // Fest content (#107): every pull-to-refresh, so a changed festConfig shows; on resume only
        // when it is older than 15 minutes, to keep Firestore reads down during the fest.
        if (contentRepo.servesServerContent &&
            (userInitiated || nowMillis() - contentLoadedAtMillis >= CONTENT_RESUME_REFRESH_MS)
        ) {
            storeScope.launch { loadFestContent() }
        }
        // Saved picks that failed to load earlier are fetched again (#100).
        if (predictionsLoadFailed) storeScope.launch { loadServerPredictions() }
    }

    /**
     * A quiet re-fetch: unlike [loadMatches] it shows no spinner and, on failure, keeps the
     * matches already on screen (the offline note says how old they are). From the error state
     * it behaves like Retry, and during a first load it does nothing. A request that arrives
     * while a refresh is running is not dropped: one more fetch follows it, so a result
     * published mid-fetch still arrives.
     */
    suspend fun refreshMatchesNow(userInitiated: Boolean = false) {
        if (!isServerSession || currentUser == null) return
        if (catalogueLoad == CatalogueLoad.FAILED) storeScope.launch { loadCatalogue() }
        // Points follow the same pull-to-refresh, so a new grading shows (#102).
        if (usesServerPoints) storeScope.launch { loadServerPoints() }
        when (matchesLoad) {
            MatchesLoad.Loading, MatchesLoad.Idle -> return
            is MatchesLoad.Error -> return loadMatches()
            MatchesLoad.Ready -> Unit
        }
        // Saved fixtures on screen while the first load asks the server: that answer is on its
        // way, so a resume or pull doesn't send a second request that would discard it.
        if (loadingGeneration == matchesGeneration) return
        if (isRefreshing) {
            refreshAgain = true
            return
        }
        do {
            refreshAgain = false
            val generation = ++matchesGeneration
            isRefreshing = true
            val result = try {
                Result.success(matchRepo.getInitialMatches())
            } catch (e: CancellationException) {
                isRefreshing = false
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            // Only one refresh runs at a time, so this one always clears the flag.
            isRefreshing = false
            // Signed out, or a full load started meanwhile: this answer belongs to nobody.
            if (generation != matchesGeneration) return
            result
                .onSuccess { acceptServerFixtures(it) }
                .onFailure {
                    if (fixturesSavedAtMillis != null) fixturesOffline = true
                    if (userInitiated) feedbackMessage = MATCHES_REFRESH_ERROR
                }
        } while (refreshAgain && result.isSuccess)
    }

    private var refreshAgain = false

    // --- Live feed (#94) ---

    /**
     * A score screen became visible. The feed is reference-counted: moving from one score screen
     * to another keeps a single listener running, and it stops when the last one goes.
     */
    fun startLiveFeed() {
        liveFeedUsers++
        ensureLiveFeed()
    }

    /** A score screen left (or the app went to the background). */
    fun stopLiveFeed() {
        if (liveFeedUsers > 0) liveFeedUsers--
        if (liveFeedUsers == 0) cancelLiveFeed()
    }

    /** True while the live-feed listener is running; for tests and diagnostics. */
    val isLiveFeedListening: Boolean
        get() = liveFeedJob?.isActive == true

    private fun ensureLiveFeed() {
        if (liveFeedUsers == 0 || !isServerSession || currentUser == null) return
        if (liveFeedJob?.isActive == true) return
        liveFeedJob = storeScope.launch {
            try {
                matchRepo.liveFeed().collect { applyLiveFeed(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The listener died (no permission, or the SDK gave up). Show the scores as stale;
                // the next resume, refresh or screen visit starts it again.
                if (isServerSession) liveFeedFromCache = true
            }
        }
    }

    private fun cancelLiveFeed() {
        liveFeedJob?.cancel()
        liveFeedJob = null
    }

    private fun applyLiveFeed(snapshot: LiveFeedSnapshot) {
        if (!isServerSession) return
        liveFeedFromCache = snapshot.fromCache
        snapshot.updates.mapNotNull { it.updatedAtMillis }.maxOrNull()?.let { newest ->
            lastFeedUpdateMillis = maxOf(newest, lastFeedUpdateMillis ?: newest)
        }
        // Cached documents can be older than fixtures fetched since, so only server data is kept
        // for re-applying after a fetch.
        if (!snapshot.fromCache) latestFeed = snapshot.updates

        // A finished match's feed document has scores but no official result: fetch it once.
        val known = matches.associateBy { it.id }
        val newlyCompleted = snapshot.updates.filter { update ->
            update.status == MatchStatus.COMPLETED &&
                update.matchId !in resultFetchedIds &&
                known[update.matchId]?.let { it.status != MatchStatus.COMPLETED || it.officialWinner == null } == true
        }
        matches = mergeLiveFeed(matches, snapshot.updates)
        if (newlyCompleted.isNotEmpty()) {
            resultFetchedIds = resultFetchedIds + newlyCompleted.map { it.matchId }
            storeScope.launch { refreshMatchesNow() }
        }
    }

    private fun withLatestFeed(fetched: List<FestMatch>): List<FestMatch> =
        if (isServerSession) mergeLiveFeed(fetched, latestFeed) else fetched

    private fun resetLiveFeed() {
        cancelLiveFeed()
        latestFeed = emptyList()
        resultFetchedIds = emptySet()
        liveFeedFromCache = false
        lastFeedUpdateMillis = null
        isRefreshing = false
    }

    private fun completeSignIn(profile: UserProfile, toast: String, isDemo: Boolean = false) {
        // A new session never inherits the previous one's feed or listener.
        resetLiveFeed()
        isServerSession = !isDemo && matchRepo.servesServerFixtures
        if (isServerSession) {
            // Clear anything from a previous session; then show this athlete's saved fixtures
            // at once, if any, while the server is asked below.
            matches = emptyList()
            matchesLoad = MatchesLoad.Loading
            fixturesSavedAtMillis = null
            fixturesOffline = false
            showSavedFixtures(profile.id)
        }
        // Server picks load below (#100); the seeded demo picks never show for a real athlete.
        if (usesServerPredictions) predictions = emptyMap()
        hasFinishedIntro = true
        currentUser = profile
        backStack = listOf(UrjaRoute.Hub)
        // A link or notification opened before sign-in opens on top of Home, after the reset above.
        pendingRoute?.let { route ->
            pendingRoute = null
            navigate(knownOrHome(route))
        }
        feedbackMessage = toast
        celebrationTick += 1
        if (isServerSession) storeScope.launch { loadMatches() }
        if (catalogRepo.servesServerCatalogue) {
            if (isDemo) {
                // The demo athlete browses the demo catalogue, as before.
                val generation = ++catalogueGeneration
                catalogueLoad = CatalogueLoad.IDLE
                storeScope.launch {
                    val demoEvents = demoCatalogue.getEvents()
                    val demoVenues = demoCatalogue.getVenues()
                    // Signed out (or into another account) meanwhile: this load belongs to nobody.
                    if (generation != catalogueGeneration) return@launch
                    events = demoEvents
                    venues = demoVenues
                    colleges = emptyList()
                }
            } else {
                storeScope.launch { loadCatalogue() }
            }
        }
        if (contentRepo.servesServerContent) {
            if (isDemo) {
                contentGeneration++
                val demo = DemoUrjaRepository()
                storeScope.launch { applyContent(demo, demo) }
            } else {
                storeScope.launch { loadFestContent() }
            }
        }
        if (usesServerPoints) {
            transactions = emptyList()
            pointsLoaded = false
            serverBoards = null
            pointsSavedAtMillis = null
            pointsOffline = false
            pointsLoadFailed = false
            // The saved balance shows at once; the server is asked below.
            showSavedPoints(profile.id)
            storeScope.launch {
                runCatching { pointsRepo.awardWelcomeBonus() }
                loadServerPoints()
            }
        }
        // A score screen that was already counted (sign-in after a failed sign-out) listens again.
        ensureLiveFeed()
        // Pull persisted state from the backend so it syncs across devices.
        userStateRepo?.let { repo ->
            storeScope.launch {
                val st = repo.loadUserState(profile.id)
                if (st != null) {
                    registrations = st.registrations
                    if (!usesServerPredictions) predictions = st.predictions.toMap()
                    if (!usesServerPoints) transactions = st.transactions
                    redeemedVouchers = st.redeemedVouchers
                    starredMatchIds = st.starredMatchIds.toSet()
                    claimedBonusIds = st.claimedBonusIds.toSet()
                } else if (authRepo is FirebaseUrjaRepository || isServerSession) {
                    // A real athlete with no saved state starts clean and never
                    // inherits the demo athlete's seeded history.
                    registrations = emptyList()
                    predictions = emptyMap()
                    // The server ledger may already be loaded: clearing it here zeroed the
                    // balance on the phone test (#102).
                    if (!usesServerPoints) transactions = emptyList()
                    redeemedVouchers = emptyList()
                    starredMatchIds = emptySet()
                    claimedBonusIds = emptySet()
                }
                // Picks live on the server (#100); the device copy never stands in for them.
                if (usesServerPredictions && currentUser?.id == profile.id) loadServerPredictions()
            }
        }
        if (userStateRepo == null && usesServerPredictions) storeScope.launch { loadServerPredictions() }
    }

    /**
     * Replaces the session's predictions with the athlete's saved picks from the server (#100), so a
     * pick made on another device or before a reinstall shows. On failure the picks stay empty and
     * [predictionsLoadFailed] is set; nothing from the demo or the device's old state is shown.
     */
    suspend fun loadServerPredictions() {
        val repo = predictionRepo ?: return
        if (!usesServerPredictions) return
        val uid = currentUser?.id ?: return
        val loaded = try {
            repo.getMyPredictions()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Keep the picks the server already confirmed this session; flag the rest as unknown.
            if (currentUser?.id == uid) predictionsLoadFailed = true
            return
        }
        // Signed out or switched account while loading: this answer belongs to nobody.
        if (currentUser?.id != uid || !usesServerPredictions) return
        predictions = loaded.associateBy { it.matchId }
        predictionsLoadFailed = false
    }

    /** Restores a previously established session on app launch; false when no athlete is signed in. */
    suspend fun restoreSession(): Boolean {
        val profile = authRepo.restoreSession() ?: return false
        completeSignIn(profile, "Welcome back, ${profile.name}!")
        return true
    }

    /** True while [deleteAccount] runs; the Profile screen shows progress and ignores more taps. */
    var isDeletingAccount by mutableStateOf(false)
        private set

    /** Only a signed-in server athlete can delete their account; the demo pass never is offered it. */
    val canDeleteAccount: Boolean get() = currentUser != null && isServerSession

    /**
     * Deletes the account after the athlete signs in again (see [AuthRepository.deleteAccount]).
     * On success this device is reset like a sign-out and the athlete lands on Welcome; on failure
     * they stay signed in and the reason is shown.
     */
    fun deleteAccount() {
        if (isDeletingAccount || !canDeleteAccount) return
        isDeletingAccount = true
        storeScope.launch {
            val result = try {
                authRepo.deleteAccount()
            } catch (e: CancellationException) {
                isDeletingAccount = false
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.onSuccess {
                fixtureCache.clear()
                pointsCache.clear()
                resetSession()
                feedbackMessage = AccountDeletionStrings.DONE
            }.onFailure {
                // The session was revoked mid-deletion: this device is signed out, so reset like a sign-out.
                if (it is SessionRevokedException) {
                    fixtureCache.clear()
                    pointsCache.clear()
                    resetSession()
                    feedbackMessage = it.message
                    isDeletingAccount = false
                    return@launch
                }
                // Signed out meanwhile (e.g. the session ended): there is nothing left to complain about.
                if (currentUser != null) feedbackMessage = it.message ?: AccountDeletionStrings.GENERIC
            }
            isDeletingAccount = false
        }
    }

    fun signOut() {
        if (isDeletingAccount) return
        val wasFirebase = authRepo is FirebaseUrjaRepository
        val previousProfile = currentUser
        resetSession()
        feedbackMessage = "Signed out safely."
        storeScope.launch {
            try {
                authRepo.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failureMessage = "Sign out failed: ${e.message ?: "check your connection and retry."}"
                feedbackMessage = failureMessage
                if (wasFirebase && previousProfile != null) {
                    completeSignIn(previousProfile, failureMessage)
                }
                return@launch
            }
        }
    }

    /** Drops the signed-in athlete's in-memory data and lands on Welcome (sign-out and deletion). */
    private fun resetSession() {
        val wasFirebase = authRepo is FirebaseUrjaRepository
        // Drop the previous athlete's data so a different account can't inherit it.
        pendingPredictions = emptyMap()
        predictionErrors = emptyMap()
        predictionsLoadFailed = false
        if (wasFirebase) {
            registrations = emptyList()
            predictions = emptyMap()
            transactions = emptyList()
            redeemedVouchers = emptyList()
            starredMatchIds = emptySet()
            claimedBonusIds = emptySet()
        }
        checkInViews = emptyMap()
        currentUser = null
        // The next session loads its own matches; a late response for this one is dropped.
        matchesGeneration++
        fixturesSavedAtMillis = null
        fixturesOffline = false
        if (catalogRepo.servesServerCatalogue) {
            catalogueGeneration++
            events = emptyList()
            venues = emptyList()
            colleges = emptyList()
            catalogueLoad = CatalogueLoad.IDLE
        }
        if (contentRepo.servesServerContent) {
            contentGeneration++
            clearContent()
        }
        serverBoards = null
        pointsLoaded = false
        pointsSavedAtMillis = null
        pointsOffline = false
        pointsLoadFailed = false
        pointsConfig = PointsConfigDto()
        resetLiveFeed()
        if (isServerSession) {
            matches = emptyList()
            matchesLoad = MatchesLoad.Idle
        }
        isServerSession = false
        activeEra = UrjaEra.AADI
        backStack = listOf(UrjaRoute.Welcome)
        // A link held for this sign-in must not open for the next account.
        pendingRoute = null
    }

    private suspend fun applyContent(content: FestContentRepository, catalogue: CatalogRepository) {
        festConfig = content.getFestConfig()
        eraContent = content.getEraContent()
        aadiSports = catalogue.getAadiOriginSports()
        virasatSports = catalogue.getVirasatTraditionalSports()
        legends = catalogue.getLegends()
        pastEditions = catalogue.getPastEditions()
        udaanMilestones = catalogue.getUdaanMilestones()
        futureChampions = catalogue.getVijayFutureChampions()
    }

    private fun clearContent() {
        contentLoadedAtMillis = 0L
        festConfig = null
        eraContent = emptyMap()
        aadiSports = emptyList()
        virasatSports = emptyList()
        legends = emptyList()
        pastEditions = emptyList()
        udaanMilestones = emptyList()
        futureChampions = emptyList()
    }

    /**
     * Loads the organisers' published content (#107), one section at a time: a section that fails
     * keeps what it showed before (empty on first load), never sample content, and the others still
     * update. A failed section makes the next app resume retry instead of waiting 15 minutes.
     * Content is as old as the moment it was requested, so a load that finishes late can't make
     * it look newer than it is.
     */
    suspend fun loadFestContent() {
        val generation = ++contentGeneration
        val requestedAt = nowMillis()
        var allLoaded = true
        suspend fun <T> section(read: suspend () -> T, apply: (T) -> Unit) {
            val value = try {
                read()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (ignored: Exception) {
                allLoaded = false
                return
            }
            // Signed out, or a newer load started: this answer belongs to nobody.
            if (generation == contentGeneration) apply(value)
        }
        section({ contentRepo.getFestConfig() }) { festConfig = it }
        section({ contentRepo.getEraContent() }) { eraContent = it }
        section({ catalogRepo.getAadiOriginSports() }) { aadiSports = it }
        section({ catalogRepo.getVirasatTraditionalSports() }) { virasatSports = it }
        section({ catalogRepo.getLegends() }) { legends = it }
        section({ catalogRepo.getPastEditions() }) { pastEditions = it }
        section({ catalogRepo.getUdaanMilestones() }) { udaanMilestones = it }
        section({ catalogRepo.getVijayFutureChampions() }) { futureChampions = it }
        if (allLoaded && generation == contentGeneration) contentLoadedAtMillis = requestedAt
    }

    /**
     * Loads the caller's ledger, the leaderboards and the points config from the server (#102).
     * Each part that fails keeps what was shown; nothing falls back to device or seeded data.
     */
    suspend fun loadServerPoints() {
        if (!usesServerPoints) return
        val uid = currentUser?.id ?: return
        // Only the newest load applies: an older, slower answer never overwrites a newer one.
        val load = ++pointsLoadGeneration
        // The three reads are independent: load them together, not one after another.
        val (ledger, boards, config) = coroutineScope {
            val ledger = async { runCatching { pointsRepo.getMyPointLedger() }.getOrNull() }
            val boards = async { runCatching { pointsRepo.getLeaderboards() }.getOrNull() }
            val config = async { runCatching { pointsRepo.getPointsConfig() }.getOrNull() }
            Triple(ledger.await(), boards.await(), config.await())
        }
        if (currentUser?.id != uid || !usesServerPoints || load != pointsLoadGeneration) return
        if (ledger == null) {
            // Offline (or the server failed): saved points stay, labelled; nothing is invented.
            if (pointsSavedAtMillis != null) pointsOffline = true
            // With nothing saved there is no balance to show: say so and offer a retry.
            if (!pointsLoaded) pointsLoadFailed = true
        } else {
            transactions = ledger.entries.map { entry -> entry.toTransaction() }
            pointsLoaded = true
            pointsLoadFailed = false
            pointsSavedAtMillis = null
            pointsOffline = false
        }
        boards?.let { serverBoards = it }
        config?.let { pointsConfig = it }
        // Keep a copy of what the server confirmed, for the next launch and offline use.
        if (ledger != null) {
            val cached = pointsCache.read(uid)
            pointsCache.write(
                CachedPoints(uid, currentTimeMillis(), ledger, boards ?: cached?.boards, config ?: cached?.config),
            )
        }
    }

    /**
     * True while a signed-in athlete still has to finish the mandatory profile form.
     * Profiles saved by an earlier session carry the completed details, so a returning
     * athlete (or a new device) goes straight into the app.
     */
    val needsProfileSetup: Boolean
        get() = currentUser?.hasCompletedProfile != true || needsCollegePick

    /**
     * True when the server lists colleges but the athlete hasn't picked one: profiles saved before
     * #105 only have a typed college. They keep loading, and the profile form asks for a pick.
     */
    val needsCollegePick: Boolean
        get() {
            val user = currentUser ?: return false
            return colleges.isNotEmpty() && user.collegeId.isBlank()
        }

    /**
     * Loads events, venues and colleges from the server (#105). A failure keeps the lists empty,
     * never demo data, and pull-to-refresh retries it.
     */
    suspend fun loadCatalogue() {
        val generation = ++catalogueGeneration
        catalogueLoad = CatalogueLoad.LOADING
        try {
            val loadedEvents = catalogRepo.getEvents()
            val loadedVenues = catalogRepo.getVenues()
            val loadedColleges = catalogRepo.getColleges()
            if (generation != catalogueGeneration) return
            events = loadedEvents
            venues = loadedVenues
            colleges = loadedColleges
            catalogueLoad = CatalogueLoad.READY
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            if (generation == catalogueGeneration) catalogueLoad = CatalogueLoad.FAILED
        }
    }

    /**
     * Saves the mandatory academic + contact details onto the Google-verified profile and
     * pushes them to the backend so the next sign-in can skip the form.
     */
    suspend fun completeProfile(
        rollNumber: String,
        branch: String,
        college: String,
        phone: String,
        /** A `colleges` id or [OTHER_COLLEGE_ID]; required when the server lists colleges. */
        collegeId: String = "",
    ): Result<UserProfile> {
        val user = currentUser
            ?: return Result.failure(IllegalStateException("Sign in again to finish your profile."))
        val cleanRoll = rollNumber.trim()
        val cleanBranch = branch.trim()
        val picked = colleges.firstOrNull { it.id == collegeId }
        if (colleges.isNotEmpty() && picked == null && collegeId != OTHER_COLLEGE_ID) {
            return Result.failure(IllegalArgumentException("Pick your college from the list, or choose Other."))
        }
        // A picked college is saved by its listed name, so leaderboards group it correctly.
        val cleanCollege = picked?.name ?: college.trim()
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
            collegeId = if (colleges.isEmpty()) user.collegeId else collegeId,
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

    /** Mirrors the phone's reduce-motion setting (#81); set by `App` at launch and on resume. */
    fun setReducedMotion(enabled: Boolean) {
        reducedMotionEnabled = enabled
    }

    fun updateNotificationPrefs(prefs: NotificationPrefs) {
        notificationPrefs = prefs
        persistNotificationPrefs(prefs)
    }

    // --- Live Simulation & Match State Progression (E0.6, E3.4) ---

    // The three functions below are demo-only: they invent scores and results on the device.
    // A server session gets scores and results from the organisers (#93, #94), so they do nothing.

    fun tickLiveMatches() {
        if (isServerSession) return
        liveTickCount++
        matches = matches.map { matchRepo.simulateLiveScoreTick(it, liveTickCount) }
        lastLiveSyncLabel = "Live • updated ${liveTickCount * 5}s ago"
    }

    fun startUpcomingMatchForDemo(matchId: String) {
        if (isServerSession) return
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
        if (isServerSession) return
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

    fun registerTeamForEvent(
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
        val alreadyRegistered = registrations.any { it.eventId == eventId }
        registrations = registrations.filterNot { it.eventId == eventId } + registration

        // A Firebase athlete's points are only ever credited by the server (#102).
        if (!alreadyRegistered && !usesServerPoints) {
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

    /**
     * Saves a pick. The demo athlete's pick is saved on the device at once ([PredictionSave.Saved]).
     * A signed-in athlete's pick goes to the server (#100): the call returns [PredictionSave.Sending]
     * and the pick shows as saved only once the server confirms it; a refusal shows the server's
     * reason in [predictionErrors] and the feedback toast, and the previous pick stays.
     */
    fun savePrediction(
        matchId: String,
        pickedWinner: String,
        bonusAnswers: Map<String, String>,
    ): PredictionSave {
        val match = matches.firstOrNull { it.id == matchId }
            ?: return PredictionSave.Refused("Match not found.")
        if (!grader.canPredict(match)) {
            return PredictionSave.Refused(
                "Predictions are locked because ${match.teamAShort} vs ${match.teamBShort} has already started.",
            )
        }
        val repo = predictionRepo
        if (usesServerPredictions && repo != null) {
            // One request per match at a time; a second tap waits for the first answer.
            if (matchId in pendingPredictions) return PredictionSave.Busy
            val uid = currentUser?.id ?: return PredictionSave.Refused("Sign in to save predictions.")
            pendingPredictions = pendingPredictions + (matchId to pickedWinner)
            predictionErrors = predictionErrors - matchId
            storeScope.launch { sendPrediction(repo, uid, match, pickedWinner, bonusAnswers) }
            return PredictionSave.Sending
        }
        val prediction = UserPrediction(
            matchId = matchId,
            pickedWinner = pickedWinner,
            bonusAnswers = bonusAnswers,
            savedAtLabel = "Saved before lock",
        )
        predictions = predictions + (matchId to prediction)
        feedbackMessage = "Prediction saved for ${match.teamAShort} vs ${match.teamBShort} ($pickedWinner)!"
        celebrationTick += 1
        persistUserState()
        return PredictionSave.Saved(prediction)
    }

    private suspend fun sendPrediction(
        repo: PredictionRepository,
        uid: String,
        match: FestMatch,
        pickedWinner: String,
        bonusAnswers: Map<String, String>,
    ) {
        val result = try {
            Result.success(repo.savePrediction(match.id, pickedWinner, bonusAnswers))
        } catch (e: CancellationException) {
            pendingPredictions = pendingPredictions - match.id
            throw e
        } catch (e: PredictionRefusedException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(PredictionRefusedException("Your prediction wasn't saved. Try again.", e))
        }
        pendingPredictions = pendingPredictions - match.id
        // The athlete signed out or switched account meanwhile: nothing to show.
        if (currentUser?.id != uid) return
        result
            .onSuccess { saved ->
                predictions = predictions + (match.id to saved)
                feedbackMessage = "Prediction saved for ${match.teamAShort} vs ${match.teamBShort} (${saved.pickedWinner})!"
                celebrationTick += 1
            }
            .onFailure { error ->
                val message = error.message ?: "Your prediction wasn't saved. Try again."
                predictionErrors = predictionErrors + (match.id to message)
                feedbackMessage = message
            }
    }

    // --- Venue Attendance Check-In (E4.7) ---

    /** The check-in screen's state for [matchId]; empty until [refreshCheckIn] answers. */
    fun checkInState(matchId: String): CheckInView = checkInViews[matchId] ?: CheckInView()

    /** True when this session can check in at all: a signed-in athlete with the server behind it. */
    val canCheckIn: Boolean
        get() = checkInRepo != null && isServerSession && currentUser != null

    /** Reads the current state from the server: when the screen opens and when the app resumes. */
    fun refreshCheckIn(matchId: String) {
        if (!canCheckIn) return
        storeScope.launch { refreshCheckInNow(matchId) }
    }

    suspend fun refreshCheckInNow(matchId: String) {
        val repo = checkInRepo ?: return
        if (!canCheckIn) return
        val uid = currentUser?.id ?: return
        val stepsBefore = checkInSteps[matchId]
        updateCheckIn(matchId) { it.copy(loading = true) }
        val result = runCheckIn { repo.checkInStatus(matchId) }
        if (currentUser?.id != uid) return
        // A Start or Claim began while this read was out (the permission prompt alone pauses and
        // resumes the app): its own answer is newer, and its button must stay busy until it comes.
        if (checkInState(matchId).busy != null || checkInSteps[matchId] != stepsBefore) {
            updateCheckIn(matchId) { it.copy(loading = false) }
            return
        }
        result
            .onSuccess { applyCheckIn(matchId, it, clearError = false) }
            .onFailure { error -> updateCheckIn(matchId) { it.copy(loading = false, error = error.checkInError()) } }
    }

    /** Start: ask for location if needed, take one fix, and let the server decide (#86). */
    fun startCheckIn(matchId: String) = checkInStep(matchId, CheckInAction.START)

    /** Claim +150 after the stay, with a second fix. The server credits the points (#85). */
    fun claimCheckIn(matchId: String) = checkInStep(matchId, CheckInAction.CLAIM)

    private fun checkInStep(matchId: String, action: CheckInAction) {
        if (!canCheckIn) return
        if (checkInState(matchId).busy != null) return
        updateCheckIn(matchId) { it.copy(busy = action, error = null) }
        storeScope.launch { checkInStepNow(matchId, action) }
    }

    /** The step itself; [startCheckIn] and [claimCheckIn] run it without blocking the caller. */
    suspend fun checkInStepNow(matchId: String, action: CheckInAction) {
        val repo = checkInRepo ?: return
        val uid = currentUser?.id ?: return
        checkInSteps[matchId] = (checkInSteps[matchId] ?: 0L) + 1
        updateCheckIn(matchId) { it.copy(busy = action, error = null) }
        val result: Result<CheckInSnapshot> = run {
            // Ask only when the platform can still show its prompt; once refused for good, only
            // Settings can change it, and the screen offers that instead of prompting in a loop.
            val permission = when (val current = deviceLocation.permissionState()) {
                LocationPermission.NOT_DETERMINED -> deviceLocation.requestPermission()
                else -> current
            }
            if (permission != LocationPermission.GRANTED) {
                return@run Result.failure(CheckInException(CheckInError.PermissionDenied))
            }
            val fix = deviceLocation.currentFix()
                ?: return@run Result.failure(CheckInException(CheckInError.LocationUnavailable))
            runCheckIn {
                when (action) {
                    CheckInAction.START -> repo.startCheckIn(matchId, fix)
                    CheckInAction.CLAIM -> repo.claimCheckIn(matchId, fix)
                }
            }
        }
        if (currentUser?.id != uid) return
        result
            .onSuccess { snapshot ->
                applyCheckIn(matchId, snapshot, clearError = true)
                if (snapshot.phase == CheckInPhase.VERIFIED && action == CheckInAction.CLAIM) {
                    // The amount the server credited, not a constant the app assumes.
                    val awarded = snapshot.pointsAwarded ?: pointsConfig.venueCheckInPoints
                    feedbackMessage = "Check-in verified! +$awarded pts added."
                    celebrationTick += 1
                }
            }
            .onFailure { error ->
                val problem = error.checkInError()
                updateCheckIn(matchId) { it.copy(busy = null, error = problem) }
                // A refusal can mean the server's state moved on (expired, already verified).
                if (problem is CheckInError.Refused) refreshCheckInNow(matchId)
            }
    }

    private suspend fun runCheckIn(block: suspend () -> CheckInSnapshot): Result<CheckInSnapshot> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun Throwable.checkInError(): CheckInError = (this as? CheckInException)?.error ?: CheckInError.Unknown

    private fun updateCheckIn(matchId: String, change: (CheckInView) -> CheckInView) {
        checkInViews = checkInViews + (matchId to change(checkInState(matchId)))
    }

    private fun applyCheckIn(matchId: String, snapshot: CheckInSnapshot, clearError: Boolean) {
        updateCheckIn(matchId) {
            it.copy(snapshot = snapshot, loading = false, busy = null, error = if (clearError) null else it.error)
        }
        if (snapshot.phase == CheckInPhase.VERIFIED) recordCheckInPoints(matchId, snapshot)
    }

    /**
     * Mirrors the server's verified check-in in the Rewards list: exactly one `checkin_{matchId}`
     * entry, however often the state is read. The server's ledger is the record (#85); the app
     * never credits a check-in it hasn't seen verified.
     */
    private fun recordCheckInPoints(matchId: String, snapshot: CheckInSnapshot) {
        val id = "checkin_$matchId"
        if (transactions.any { it.id == id }) return
        val match = matches.firstOrNull { it.id == matchId }
        transactions = listOf(
            PointTransaction(
                id = id,
                title = match?.let { "${CheckInStrings.LEDGER_TITLE} · ${it.venueName}" } ?: CheckInStrings.LEDGER_TITLE,
                source = PointSource.ATTENDANCE,
                pointsDelta = snapshot.pointsAwarded ?: pointsConfig.venueCheckInPoints,
                timestampLabel = "Verified",
                detail = match?.let { "${it.teamAShort} vs ${it.teamBShort} • GPS verified" } ?: "GPS verified",
            ),
        ) + transactions
        persistUserState()
        // A Firebase athlete's entry above only bridges the wait: the server wrote the same
        // `checkin_{matchId}` entry, so reload the ledger, boards and rank from it (#102).
        if (usesServerPoints) storeScope.launch { loadServerPoints() }
    }

    // --- Goodies & Redemption (E4.6) ---

    fun redeemGoodie(goodieId: String): Result<RedeemedVoucher> {
        if (usesServerPoints) {
            // Redemptions must be server transactions; until then the store is closed for real points.
            val msg = "Redeeming opens at the fest desk soon. Your points are safe."
            feedbackMessage = msg
            return Result.failure(IllegalStateException(msg))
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

    fun dismissFeedback() {
        feedbackMessage = null
    }

    private fun persistUserState() {
        val uid = currentUser?.id ?: return
        if (userStateRepo == null) return
        saveRequests.trySend(SaveRequest(uid, snapshotUserState()))
    }

    private fun snapshotUserState() = UserState(
        registrations = registrations,
        // Server picks (#100) are never copied into the device's user state.
        predictions = if (usesServerPredictions) emptyMap() else predictions,
        // Check-ins live on the server (#86); the device keeps none.
        checkIns = emptyMap(),
        // The server ledger (#102) is never copied into the device's user state.
        transactions = if (usesServerPoints) emptyList() else transactions,
        redeemedVouchers = redeemedVouchers,
        starredMatchIds = starredMatchIds.toList(),
        claimedBonusIds = claimedBonusIds.toList(),
    )

    fun getMatchById(matchId: String): FestMatch? = matches.firstOrNull { it.id == matchId }

    /**
     * The match every Check-In entry point opens: the first LIVE match in schedule order, or
     * `null` when nothing is live (the buttons are then disabled). See [selectCheckInMatch].
     */
    val checkInMatch: FestMatch?
        get() = selectCheckInMatch(matches)

    private fun computePredictionAccuracy(): Int {
        val graded = predictions.values.filter { it.isGraded }
        if (graded.isEmpty()) return 80
        val won = graded.count { it.pointsAwarded > 0 }
        return ((won * 100) / graded.size).coerceIn(0, 100)
    }
}

/** Shown under every disabled Check-In entry point when no match is LIVE (#67). */
const val CHECK_IN_CLOSED_NOTE = "Check-in opens when a match is live"

/**
 * Venue check-in can only start while a match is LIVE (the server decides, #85), so
 * check-in always targets a LIVE match. With several LIVE, the first in schedule order wins:
 * earliest [FestMatch.dayNumber], then list order within a day (the order the Schedule shows).
 */
fun selectCheckInMatch(matches: List<FestMatch>): FestMatch? =
    matches
        .filter { it.status == MatchStatus.LIVE }
        .sortedBy { it.dayNumber }
        .firstOrNull()

/** A resume reloads the fest content (#107) only when it is older than this. */
const val CONTENT_RESUME_REFRESH_MS = 15 * 60 * 1000L

/** The four fest days walk the four eras, when no published config says otherwise. */
fun defaultEraForDay(dayNumber: Int): UrjaEra = when (dayNumber) {
    1 -> UrjaEra.AADI
    2 -> UrjaEra.VIRASAT
    3 -> UrjaEra.UDAAN
    else -> UrjaEra.VIJAY
}

/** The current session's match list load (#93). */
/** Where the server catalogue (#105) is. */
enum class CatalogueLoad { IDLE, LOADING, READY, FAILED }

sealed interface MatchesLoad {
    /** Signed out: nothing to load. */
    data object Idle : MatchesLoad

    data object Loading : MatchesLoad

    /** Loaded. The list may be empty when no fixtures are published yet. */
    data object Ready : MatchesLoad

    data class Error(val message: String) : MatchesLoad
}

internal const val MATCHES_LOAD_ERROR = "Couldn't load the fixtures. Check your connection and try again."

/** Pull-to-refresh failed; the fixtures already on screen stay (#94). */
internal const val MATCHES_REFRESH_ERROR = "Couldn't refresh. Showing the last scores received."

/** What [UrjaAppStore.savePrediction] did with a pick. */
sealed interface PredictionSave {
    /** Saved on the device (demo athlete). */
    data class Saved(val prediction: UserPrediction) : PredictionSave
    /** Sent to the server; the outcome arrives in [UrjaAppStore.predictions] or [UrjaAppStore.predictionErrors]. */
    data object Sending : PredictionSave
    /** A pick for this match is already on its way; nothing was sent. */
    data object Busy : PredictionSave
    /** Not sent: the match is locked or missing. */
    data class Refused(val message: String) : PredictionSave
}

/** A check-in step in flight. */
enum class CheckInAction { START, CLAIM }

/**
 * The check-in screen's state for one match (#86). [snapshot] is the server's last answer; it
 * stays on screen after a failure, with [error] explaining what went wrong.
 */
data class CheckInView(
    val snapshot: CheckInSnapshot? = null,
    val loading: Boolean = false,
    val busy: CheckInAction? = null,
    val error: CheckInError? = null,
)
