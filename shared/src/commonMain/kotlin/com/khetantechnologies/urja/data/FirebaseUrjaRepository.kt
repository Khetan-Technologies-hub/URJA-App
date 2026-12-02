package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.PointSource
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.PointsConfig
import com.khetantechnologies.urja.model.UserProfile
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Firebase-backed implementation of the URJA repository contracts.
 *
 * - Auth: real Firebase Authentication (email/password).
 * - Catalog / matches / engagement: reuses the curated demo seed data (fest content is not
 *   user-specific and is shipped with the app).
 * - User state: persisted as a single JSON document in Firestore so registrations, predictions,
 *   points and check-ins sync across devices. Only the owning user can read or write it
 *   (see `firestore.rules`).
 */
class FirebaseUrjaRepository : DemoUrjaRepository(), UserStateRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val users get() = Firebase.firestore.collection("users")

    override suspend fun signUp(
        name: String,
        email: String,
        password: String,
        college: String,
        rollNumber: String,
        sports: List<String>,
    ): Result<UserProfile> {
        return try {
            val authResult = Firebase.auth.createUserWithEmailAndPassword(email.trim(), password)
            val uid = authResult.user?.uid
                ?: return Result.failure(IllegalStateException("Account creation did not return a user."))
            val profile = UserProfile(
                id = uid,
                name = name.trim(),
                email = email.trim().lowercase(),
                college = college,
                rollNumber = rollNumber.trim().ifEmpty { "URJ27-${uid.takeLast(4).uppercase()}" },
                sportsOfInterest = sports.ifEmpty { listOf("Cricket") },
                passCode = "URJA27-${name.trim().uppercase().filter { it.isLetter() }.take(4).ifEmpty { "ATH" }}${(uid.hashCode() and 0xFFF) % 900 + 100}",
            )
            users.document(uid).set(mapOf("profileJson" to json.encodeToString(profile)))
            // A brand-new athlete starts with the welcome bonus and nothing else.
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signIn(email: String, password: String): Result<UserProfile> {
        return try {
            val authResult = Firebase.auth.signInWithEmailAndPassword(email.trim(), password)
            val user = authResult.user
                ?: return Result.failure(IllegalArgumentException("Email or password is incorrect."))
            Result.success(loadProfile(user.uid, user.displayName, user.email))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One generic message for both unknown email and wrong password.
            Result.failure(IllegalArgumentException("Email or password is incorrect."))
        }
    }

    /** Returns the signed-in Firebase athlete, e.g. to restore a session on app launch. */
    suspend fun restoreSession(): UserProfile? {
        val user = Firebase.auth.currentUser ?: return null
        return try {
            loadProfile(user.uid, user.displayName, user.email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline launch: fall back to a profile derived from the cached account
            // instead of crashing before the user can even see the Hub.
            UserProfile(
                id = user.uid,
                name = user.displayName ?: user.email?.substringBefore("@") ?: "Athlete",
                email = (user.email ?: "").trim().lowercase(),
                college = "URJA 2027",
                rollNumber = "URJ27-${user.uid.takeLast(4).uppercase()}",
                sportsOfInterest = listOf("Cricket"),
                passCode = "URJA27-${user.uid.takeLast(6).uppercase()}",
            )
        }
    }

    suspend fun signOut() {
        Firebase.auth.signOut()
    }

    override suspend fun demoUser(): UserProfile = super.demoUser()

    private suspend fun loadProfile(uid: String, name: String?, email: String?): UserProfile {
        val snapshot = users.document(uid).get()
        val profileJson = snapshot.get("profileJson") as? String
        if (profileJson != null) {
            return json.decodeFromString(profileJson)
        }
        // Profile document missing: derive a workable profile from the Firebase account.
        return UserProfile(
            id = uid,
            name = name ?: email?.substringBefore("@") ?: "Athlete",
            email = (email ?: "").trim().lowercase(),
            college = "URJA 2027",
            rollNumber = "URJ27-${uid.takeLast(4).uppercase()}",
            sportsOfInterest = listOf("Cricket"),
            passCode = "URJA27-${uid.takeLast(6).uppercase()}",
        )
    }

    override suspend fun loadUserState(userId: String): UserState? {
        return try {
            val snapshot = users.document(userId)
                .collection("state").document("main").get()
            val stateJson = snapshot.get("json") as? String ?: return null
            json.decodeFromString(stateJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun saveUserState(userId: String, state: UserState) {
        try {
            users.document(userId)
                .collection("state").document("main")
                .set(mapOf("json" to json.encodeToString(state)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort persistence; never crash the UI. A later mutation retries.
        }
    }
}
