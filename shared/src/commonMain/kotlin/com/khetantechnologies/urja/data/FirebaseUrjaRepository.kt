package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.auth.GoogleSignInResult
import com.khetantechnologies.urja.auth.clearSignInCredentialState
import com.khetantechnologies.urja.auth.launchAppleSignIn
import com.khetantechnologies.urja.auth.revokeAppleToken
import com.khetantechnologies.urja.auth.usesAppleSignIn
import com.khetantechnologies.urja.auth.launchGoogleSignIn
import com.khetantechnologies.urja.model.CollegeInfo
import com.khetantechnologies.urja.model.SportEvent
import com.khetantechnologies.urja.model.VenueInfo
import com.khetantechnologies.urja.model.EraContent
import com.khetantechnologies.urja.model.FestConfig
import com.khetantechnologies.urja.model.FestMatch
import com.khetantechnologies.urja.model.FutureChampion
import com.khetantechnologies.urja.model.HeritageSport
import com.khetantechnologies.urja.model.LegendProfile
import com.khetantechnologies.urja.model.PastEdition
import com.khetantechnologies.urja.model.TransformationMilestone
import com.khetantechnologies.urja.model.UrjaEra
import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.UserProfile
import com.khetantechnologies.urja.location.LocationFix
import com.khetantechnologies.urja.notifications.getRemoteNotificationDeviceId
import dev.gitlive.firebase.Firebase
import kotlinx.coroutines.withTimeoutOrNull
import dev.gitlive.firebase.auth.AuthCredential
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.OAuthProvider
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.functions.FirebaseFunctionsException
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

/**
 * Firebase-backed implementation of the URJA repository contracts.
 *
 * - Auth: Google Sign-In only (via Firebase Authentication).
 * - Matches: the organisers' fixtures from the `getMatches` callable (#93). Never demo matches.
 *   Live scores come from the `liveMatchFeed` collection (#94).
 * - Catalog / engagement: reuses the curated demo seed data.
 * - User state: persisted as a single JSON document in Firestore so registrations, predictions,
 *   points and check-ins sync across devices. Only the owning user can read or write it.
 */

class FirebaseUrjaRepository : DemoUrjaRepository(), UserStateRepository, ProfileRepository, PredictionRepository, CheckInRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override val servesServerFixtures: Boolean get() = true

    override val servesServerCatalogue: Boolean get() = true

    /*
     * The fest catalogue (#105). Only `published == true` documents are asked for, as the rules
     * require. A failed query throws, so the store shows an error instead of the demo catalogue;
     * a single document that can't be decoded is skipped, so it never blanks the whole list.
     */
    private suspend fun <T> published(collection: String, read: (DocumentSnapshot) -> T?): List<T> =
        readEach(publishedDocs(collection), read)

    override suspend fun getEvents(): List<SportEvent> {
        val sportNames = published("sports") { it.id to it.data(SportDoc.serializer()).name }.toMap()
        return published("events") { it.data(EventDoc.serializer()).toSportEvent(it.id, sportNames) }
            .sortedBy { it.name }
    }

    override suspend fun getVenues(): List<VenueInfo> =
        published("venues") { it.data(VenueDoc.serializer()).toVenueInfo(it.id) }.sortedBy { it.name }

    override suspend fun getVenueById(id: String): VenueInfo? = getVenues().firstOrNull { it.id == id }

    override suspend fun getColleges(): List<CollegeInfo> =
        published("colleges") { it.data(CollegeDoc.serializer()).toCollegeInfo(it.id) }.sortedBy { it.name }

    // --- Fest content (#107): published documents only, read once signed in. ---

    override val servesServerContent: Boolean get() = true

    private suspend fun publishedDocs(collection: String): List<DocumentSnapshot> =
        Firebase.firestore.collection(collection).where { "published" equalTo true }.get().documents

    private suspend fun publishedNames(collection: String): Map<String, String> =
        runCatching {
            publishedDocs(collection).associate { it.id to (it.get("name", String.serializer().nullable) ?: "") }
        }.getOrDefault(emptyMap())

    private fun DocumentSnapshot.millis(field: String): Long? =
        runCatching { get(field, Timestamp.serializer().nullable) }.getOrNull()
            ?.let { it.seconds * 1_000 + it.nanoseconds / 1_000_000 }

    /** `festConfig/current`, or null until the organisers publish it. */
    override suspend fun getFestConfig(): FestConfig? {
        val doc = publishedDocs("festConfig").firstOrNull { it.id == "current" } ?: return null
        return doc.data(FestConfigDoc.serializer()).toFestConfig(doc.millis("festStartAt"), doc.millis("festEndAt"))
    }

    override suspend fun getEraContent(): Map<UrjaEra, EraContent> =
        publishedDocs("eraContent")
            .mapNotNull { it.data(EraContentDoc.serializer()).toEraContent(it.id) }
            .associateBy { it.era }

    private suspend fun heritage(era: UrjaEra): List<HeritageSport> {
        val sportNames = publishedNames("sports")
        return publishedDocs("heritageSports")
            .mapNotNull { it.data(HeritageSportDoc.serializer()).toHeritageSport(it.id, sportNames) }
            .filter { it.era == era }
            .sortedBy { it.name }
    }

    override suspend fun getAadiOriginSports(): List<HeritageSport> = heritage(UrjaEra.AADI)

    override suspend fun getVirasatTraditionalSports(): List<HeritageSport> = heritage(UrjaEra.VIRASAT)

    override suspend fun getSportById(id: String): HeritageSport? =
        (getAadiOriginSports() + getVirasatTraditionalSports()).firstOrNull { it.id == id }

    override suspend fun getLegends(): List<LegendProfile> =
        publishedDocs("legends").mapNotNull { it.data(LegendDoc.serializer()).toLegend(it.id) }.sortedBy { it.name }

    override suspend fun getLegendById(id: String): LegendProfile? = getLegends().firstOrNull { it.id == id }

    override suspend fun getPastEditions(): List<PastEdition> {
        val collegeNames = publishedNames("colleges")
        return publishedDocs("pastEditions")
            .mapNotNull { it.data(PastEditionDoc.serializer()).toPastEdition(collegeNames) }
            .sortedByDescending { it.year }
    }

    override suspend fun getUdaanMilestones(): List<TransformationMilestone> =
        publishedDocs("udaanMilestones").mapNotNull { it.data(MilestoneDoc.serializer()).toMilestone(it.id) }.sortedBy { it.year }

    override suspend fun getVijayFutureChampions(): List<FutureChampion> =
        publishedDocs("futureChampions").mapNotNull { it.data(ChampionDoc.serializer()).toChampion(it.id) }.sortedBy { it.name }

    /**
     * Calls `getMatches` and maps the response. Throws on any failure (network, auth, server
     * error, bad data) so the store shows an error with Retry; it never falls back to the demo
     * matches this class inherits.
     */
    override suspend fun getInitialMatches(): List<FestMatch> =
        Firebase.functions
            .httpsCallable("getMatches", timeout = MATCHES_TIMEOUT)
            .invoke()
            .data(FixtureListDto.serializer())
            .toFestMatches()

    /**
     * Listens to the whole `liveMatchFeed` collection (#94). It holds one small document per
     * match that has started, so listening to all of it is cheap, and it is the only way to see
     * an UPCOMING match go LIVE (its document is created at that moment). Metadata changes are
     * included so a drop to the offline cache is reported even when no score changed.
     */
    override fun liveFeed(): Flow<LiveFeedSnapshot> =
        Firebase.firestore.collection("liveMatchFeed")
            .snapshots(includeMetadataChanges = true)
            .map { snapshot ->
                LiveFeedSnapshot(
                    updates = snapshot.documents.mapNotNull { it.toLiveFeedUpdate() },
                    fromCache = snapshot.metadata.isFromCache,
                )
            }

    private fun DocumentSnapshot.toLiveFeedUpdate(): LiveFeedUpdate? = runCatching {
        val text = String.serializer().nullable
        val status = get("status", text)?.let(::matchStatusOf) ?: return null
        val updatedAt = get("updatedAt", Timestamp.serializer().nullable)
        LiveFeedUpdate(
            matchId = get("matchId", text) ?: id,
            status = status,
            scoreA = get("scoreA", text) ?: return null,
            scoreB = get("scoreB", text) ?: return null,
            clockOrDetail = get("clockOrDetail", text),
            updatedAtMillis = updatedAt?.let { it.seconds * 1_000 + it.nanoseconds / 1_000_000 },
        )
    }.getOrNull()

    /** `savePrediction` (#100). A refusal or failure throws [PredictionRefusedException]. */
    override suspend fun savePrediction(
        matchId: String,
        pickedWinner: String,
        bonusAnswers: Map<String, String>,
    ): UserPrediction = try {
        Firebase.functions
            .httpsCallable("savePrediction", timeout = MATCHES_TIMEOUT)
            .invoke(SavePredictionRequest.serializer(), SavePredictionRequest(matchId, pickedWinner, bonusAnswers))
            .data(SavePredictionResponse.serializer())
            .prediction
            .toUserPrediction()
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFunctionsException) {
        throw PredictionRefusedException(predictionRefusalMessage(e.code.name, e.message), e)
    } catch (e: Exception) {
        throw PredictionRefusedException(predictionRefusalMessage("UNKNOWN", null), e)
    }

    // --- Points (#102): the server ledger, leaderboards and config (URJA-App#101). ---

    override val servesServerPoints: Boolean get() = true

    override suspend fun awardWelcomeBonus() {
        Firebase.functions.httpsCallable("awardWelcomeBonus", timeout = MATCHES_TIMEOUT).invoke()
    }

    override suspend fun getMyPointLedger(): PointLedgerDto =
        Firebase.functions.httpsCallable("getMyPointLedger", timeout = MATCHES_TIMEOUT).invoke().data(PointLedgerDto.serializer())

    override suspend fun getLeaderboards(): LeaderboardsDto =
        Firebase.functions.httpsCallable("getLeaderboards", timeout = MATCHES_TIMEOUT).invoke().data(LeaderboardsDto.serializer())

    override suspend fun getPointsConfig(): PointsConfigDto =
        Firebase.functions.httpsCallable("getPointsConfig", timeout = MATCHES_TIMEOUT).invoke().data(PointsConfigDto.serializer())

    /** `getMyPredictions` (#100). Throws on any failure; the store keeps what it had. */
    override suspend fun getMyPredictions(): List<UserPrediction> =
        Firebase.functions
            .httpsCallable("getMyPredictions", timeout = MATCHES_TIMEOUT)
            .invoke()
            .data(PredictionListDto.serializer())
            .predictions
            .map { it.toUserPrediction() }

    // --- Venue check-in (#86): the three #85 callables ---

    override suspend fun checkInStatus(matchId: String): CheckInSnapshot =
        checkInCall("getVenueCheckIn") {
            invoke(CheckInStatusRequest.serializer(), CheckInStatusRequest(matchId))
        }

    override suspend fun startCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot =
        checkInCall("startVenueCheckIn") {
            invoke(CheckInStepRequest.serializer(), CheckInStepRequest(matchId, fix))
        }

    override suspend fun claimCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot =
        checkInCall("claimVenueCheckIn") {
            invoke(CheckInStepRequest.serializer(), CheckInStepRequest(matchId, fix))
        }

    /** Runs one check-in callable and maps every failure to [CheckInException]. */
    private suspend fun checkInCall(
        name: String,
        call: suspend dev.gitlive.firebase.functions.HttpsCallableReference.() -> dev.gitlive.firebase.functions.HttpsCallableResult,
    ): CheckInSnapshot = try {
        Firebase.functions.httpsCallable(name, timeout = MATCHES_TIMEOUT)
            .call()
            .data(CheckInStateDto.serializer())
            .toSnapshot()
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFunctionsException) {
        throw CheckInException(checkInErrorFrom(e.code.name, e.details), e)
    } catch (e: Exception) {
        throw CheckInException(CheckInError.Unknown, e)
    }

    private companion object {
        val MATCHES_TIMEOUT = 20.seconds
        val DELETE_TIMEOUT = 130.seconds
    }

    private val users get() = Firebase.firestore.collection("users")

    override suspend fun signInWithGoogle(): Result<UserProfile> {
        val googleResult = launchGoogleSignIn()
        val google = googleResult.getOrElse { return Result.failure(it) }
        return signInWithCredential(GoogleAuthProvider.credential(google.idToken, google.accessToken))
    }

    override suspend fun signInWithApple(): Result<UserProfile> {
        val apple = launchAppleSignIn().getOrElse { return Result.failure(it) }
        // Apple sends the name only on the first sign-in, so it is the best name for a new athlete.
        val appleName = listOfNotNull(apple.givenName, apple.familyName)
            .joinToString(" ").trim().ifEmpty { null }
        return signInWithCredential(
            OAuthProvider.credential(providerId = "apple.com", idToken = apple.idToken, rawNonce = apple.rawNonce),
            appleName,
        )
    }

    private suspend fun signInWithCredential(credential: AuthCredential, preferredName: String? = null): Result<UserProfile> {
        return try {
            val authResult = Firebase.auth.signInWithCredential(credential)
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-in did not return a user."))
            val uid = user.uid
            val snapshot = users.document(uid).get()
            val profileJson = snapshot.get("profileJson") as? String
            val hasStructuredProfile = (snapshot.get("name") as? String) != null
            if (!hasStructuredProfile && profileJson == null) {
                // Brand-new athlete: create the profile and seed the welcome bonus.
                val profile = UserProfile(
                    id = uid,
                    name = newAthleteName(preferredName, readCachedProfile(), uid, user.displayName, user.email),
                    email = (user.email ?: "").trim().lowercase(),
                    college = "",
                    rollNumber = "",
                    sportsOfInterest = listOf("Cricket"),
                    passCode = "URJA27-${(preferredName ?: user.displayName ?: "ATH").uppercase().filter { it.isLetter() }.take(4).ifEmpty { "ATH" }}${(uid.hashCode() and 0xFFF) % 900 + 100}",
                )
                // Structured write through the same path used for profile edits. Apple sends the
                // name once, so a failed write must not look like success: keep the profile on the
                // device (a retry reuses its name via newAthleteName) and report the failure.
                cacheProfile(profile)
                if (saveProfile(profile).isFailure) {
                    return Result.failure(IllegalStateException("Could not save your profile. Check your connection and try again."))
                }
                saveUserState(
                    uid,
                    UserState(
                        transactions = listOf(
                            PointTransaction(
                                id = "tx_welcome",
                                title = "AADI Athlete Onboarding Bonus",
                                source = PointSource.BONUS,
                                pointsDelta = PointsConfig.SIGNUP_WELCOME_POINTS,
                                timestampLabel = "Day 1 · 09:00 AM",
                                detail = "Welcome to URJA 2027",
                            ),
                        ),
                    ),
                )
                Result.success(profile)
            } else {
                val profile = loadProfile(uid, user.displayName, user.email)
                // Normalize older documents so every field also exists at the top level
                // (instead of only inside the profileJson string).
                runCatching { saveProfile(profile) }
                cacheProfile(profile)
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message?.lowercase().orEmpty()
            if (message.contains("network") || message.contains("unable to resolve host") ||
                message.contains("timeout") || message.contains("ioexception")
            ) {
                Result.failure(IllegalStateException("No Internet. Check your connection and try again.", e))
            } else if (message.contains("account-exists-with-different-credential") ||
                message.contains("different credential") || message.contains("already exists with the same email")
            ) {
                Result.failure(IllegalStateException("This email is already used with a different sign-in method (Google on Android, Apple on iOS).", e))
            } else {
                Result.failure(IllegalArgumentException("Sign-in failed. Please try again.", e))
            }
        }
    }

    /** Returns the signed-in Firebase athlete, e.g. to restore a session on app launch. */
    override suspend fun restoreSession(): UserProfile? {
        val user = Firebase.auth.currentUser ?: return null
        // A refused saved sign-in must end at the sign-in screen, not hang on loading (phone test).
        when (
            checkSession(
                timeoutMillis = SESSION_CHECK_TIMEOUT_MILLIS,
                refresh = { user.getIdToken(true) },
            )
        ) {
            SessionCheck.VALID -> if (deletionUid == user.uid) deletionUid = null // the account still exists
            SessionCheck.INVALID -> {
                // A deleted account (or revoked tokens) ends here: sign out, write nothing.
                deletionUid = null
                Firebase.auth.signOut()
                clearCachedProfile()
                return null
            }
            SessionCheck.OFFLINE -> return cachedProfileOrSignOut(user.uid)
        }
        return try {
            val profile = withTimeoutOrNull(SESSION_CHECK_TIMEOUT_MILLIS) {
                loadProfile(user.uid, user.displayName, user.email)
            } ?: return cachedProfileOrSignOut(user.uid)
            // An incomplete profile means the athlete never finished the mandatory form.
            // Treat the session as signed-out so the Google sign-in screen is shown again.
            if (!profile.hasCompletedProfile) {
                clearCachedProfile()
                Firebase.auth.signOut()
                return null
            }
            runCatching { saveProfile(profile) }
            cacheProfile(profile)
            profile
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cachedProfileOrSignOut(user.uid)
        }
    }

    /**
     * Offline launch: use the last profile cached on this device. Only a profile that was actually
     * completed may skip the mandatory form; anything else keeps the athlete signed out until they
     * finish it online.
     */
    private suspend fun cachedProfileOrSignOut(uid: String): UserProfile? {
        val cached = readCachedProfile()
            ?.let { runCatching { json.decodeFromString<UserProfile>(it) }.getOrNull() }
        if (cached != null && cached.id == uid && cached.hasCompletedProfile) return cached
        Firebase.auth.signOut()
        clearCachedProfile()
        return null
    }

    override suspend fun signOut() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid != null) {
            users.document(uid)
                .collection("notificationDevices")
                .document(getRemoteNotificationDeviceId())
                .delete()
        }
        clearCachedProfile()
        Firebase.auth.signOut()
    }

    /** The uid whose account is being deleted or was deleted: nothing may write its documents again. */
    private var deletionUid: String? = null

    /**
     * Permanent deletion. The athlete signs in again with their provider (Apple on iOS, Google on
     * Android) so the server sees a fresh login, Apple's token is revoked on iOS, then the
     * `deleteAccount` callable erases the data and the Auth user. Only on success is the device
     * cleaned; the store resets its own state. A failure leaves the athlete signed in.
     */
    override suspend fun deleteAccount(): Result<Unit> {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException(AccountDeletionStrings.GENERIC))
        val uid = user.uid
        // Only release a guard this call set: a retry after "unconfirmed" inherits one.
        val entryGuard = deletionUid
        // True once the callable may have reached the server; from then on a failure is ambiguous.
        var callableSent = false
        try {
            // Owners are refused here, before any sign-in prompt or Apple revoke.
            Firebase.functions.httpsCallable("deleteAccount", timeout = MATCHES_TIMEOUT)
                .invoke(DeleteAccountRequest.serializer(), DeleteAccountRequest(dryRun = true))
            val credential: AuthCredential
            var appleCode: String? = null
            if (usesAppleSignIn) {
                val apple = launchAppleSignIn().getOrElse { return Result.failure(deletionFailure(it)) }
                appleCode = apple.authorizationCode
                credential = OAuthProvider.credential(providerId = "apple.com", idToken = apple.idToken, rawNonce = apple.rawNonce)
            } else {
                val google = launchGoogleSignIn().getOrElse { return Result.failure(deletionFailure(it)) }
                credential = GoogleAuthProvider.credential(google.idToken, google.accessToken)
            }
            // Must be the same account; a different one signs nothing out and deletes nothing.
            val reauthUid = user.reauthenticateAndRetrieveData(credential).user?.uid
            if (reauthUid != uid) return Result.failure(IllegalStateException(AccountDeletionStrings.WRONG_ACCOUNT))
            if (usesAppleSignIn) {
                val code = appleCode?.takeIf { it.isNotBlank() }
                    ?: return Result.failure(IllegalStateException(AccountDeletionStrings.NO_CODE))
                revokeAppleToken(code).onFailure { return Result.failure(deletionFailure(it)) }
            }
            // The server refuses a login older than five minutes; make sure the token is the new one.
            user.getIdToken(true)
            deletionUid = uid
            callableSent = true
            Firebase.functions.httpsCallable("deleteAccount", timeout = DELETE_TIMEOUT).invoke()
        } catch (e: CancellationException) {
            // After the send the server may have deleted everything: keep the guard until restoreSession settles it.
            if (!callableSent) deletionUid = entryGuard
            throw e
        } catch (e: FirebaseFunctionsException) {
            val message = deleteAccountMessageFrom(e.code.name, e.details)
            if (!callableSent || isDefiniteRefusal(e.code.name, e.details)) {
                deletionUid = entryGuard
                return Result.failure(IllegalStateException(message, e))
            }
            return settleAmbiguousDeletion(user, e, entryGuard)
        } catch (e: Exception) {
            if (!callableSent) {
                deletionUid = entryGuard
                return Result.failure(deletionFailure(e))
            }
            return settleAmbiguousDeletion(user, e, entryGuard)
        }
        finishDeletion()
        return Result.success(Unit)
    }

    /** Local cleanup only: the data is gone, so the device-registration delete in signOut() is skipped. */
    private suspend fun finishDeletion() {
        clearCachedProfile()
        runCatching { Firebase.auth.signOut() }
        runCatching { clearSignInCredentialState() }
    }

    /** The callable's answer was lost: ask Auth whether the account still exists. */
    private suspend fun settleAmbiguousDeletion(user: dev.gitlive.firebase.auth.FirebaseUser, cause: Throwable, entryGuard: String?): Result<Unit> {
        val reloadError = try {
            user.reload()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
        return when (val verdict = verdictAfterReload(reloadError)) {
            DeletionVerdict.Deleted -> {
                finishDeletion()
                Result.success(Unit)
            }
            is DeletionVerdict.RevokedSession -> {
                // Signed out here (no device-registration delete); the guard goes with the session.
                finishDeletion()
                deletionUid = null
                Result.failure(SessionRevokedException(verdict.message, cause))
            }
            is DeletionVerdict.Retry -> {
                deletionUid = entryGuard
                Result.failure(IllegalStateException(verdict.message, cause))
            }
            is DeletionVerdict.Unconfirmed -> Result.failure(IllegalStateException(verdict.message, cause))
        }
    }

    private fun deletionFailure(e: Throwable): Throwable {
        val message = e.message.orEmpty()
        val lower = message.lowercase()
        val text = when {
            lower.contains("cancel") -> AccountDeletionStrings.CANCELLED
            lower.contains("no internet") || lower.contains("network") || lower.contains("timeout") ||
                lower.contains("unable to resolve host") -> AccountDeletionStrings.NETWORK
            // Messages written by the sign-in bridges and this class are already readable.
            e is IllegalStateException && message.isNotBlank() -> message
            else -> AccountDeletionStrings.GENERIC
        }
        return IllegalStateException(text, e)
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
                collegeId = (snapshot.get("collegeId") as? String) ?: "",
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

    /** The provider the current Firebase user signed in with, so profile saves never relabel it. */
    private fun signInMethod(): String? {
        val ids = Firebase.auth.currentUser?.providerData?.map { it.providerId }.orEmpty()
        return when {
            "apple.com" in ids -> "apple"
            "google.com" in ids -> "google"
            else -> null
        }
    }

    override suspend fun saveProfile(profile: UserProfile): Result<Unit> {
        // A deleted account must never be recreated by a late write.
        if (profile.id == deletionUid) return Result.failure(IllegalStateException(AccountDeletionStrings.FINISHING))
        return try {
            users.document(profile.id).set(
                listOfNotNull(signInMethod()?.let { "signInMethod" to it }).toMap() + mapOf(
                    "uid" to profile.id,
                    "name" to profile.name,
                    "email" to profile.email,
                    "college" to profile.college,
                    "collegeId" to profile.collegeId,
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
        return try {
            val snapshot = userStates.document(userId).get()
            val stateJson = snapshot.get("json") as? String
            if (stateJson != null) {
                return json.decodeFromString(stateJson)
            }
            // Migrate from the legacy nested location users/{uid}/state/main.
            val legacy = users.document(userId).collection("state").document("main").get()
            val legacyJson = legacy.get("json") as? String ?: return null
            val state = json.decodeFromString<UserState>(legacyJson)
            runCatching { saveUserState(userId, state) }
            state
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun saveUserState(userId: String, state: UserState) {
        if (userId == deletionUid) return
        try {
            userStates.document(userId).set(mapOf("json" to json.encodeToString(state)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort persistence.
        }
    }
}

/**
 * The name for a brand-new athlete: Apple's name (sent only once), else the name saved on this
 * device by an earlier attempt for the same uid whose profile write failed, else the account's.
 */
internal fun newAthleteName(
    preferred: String?,
    cachedProfileJson: String?,
    uid: String,
    displayName: String?,
    email: String?,
): String {
    val cached = cachedProfileJson
        ?.let { runCatching { Json { ignoreUnknownKeys = true }.decodeFromString<UserProfile>(it) }.getOrNull() }
        ?.takeIf { it.id == uid }?.name
    return preferred ?: cached ?: displayName ?: email?.substringBefore("@") ?: "Athlete"
}
