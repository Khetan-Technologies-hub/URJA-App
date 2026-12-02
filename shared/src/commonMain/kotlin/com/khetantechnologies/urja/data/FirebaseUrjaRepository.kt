package com.khetantechnologies.urja.data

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
 *   points and check-ins sync across devices.
 */
class FirebaseUrjaRepository : DemoUrjaRepository(), UserStateRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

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
            // Persist profile so it can be reloaded on any device.
            Firebase.firestore.collection("users").document(uid)
                .set(mapOf("profileJson" to json.encodeToString(profile)))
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
            val uid = authResult.user?.uid
                ?: return Result.failure(IllegalArgumentException("Email or password is incorrect."))
            val snapshot = Firebase.firestore.collection("users").document(uid).get()
            val profileJson = snapshot.get("profileJson") as? String
            val profile = if (profileJson != null) {
                json.decodeFromString<UserProfile>(profileJson)
            } else {
                // Fallback profile derived from the Firebase user.
                UserProfile(
                    id = uid,
                    name = authResult.user?.displayName ?: email.substringBefore("@"),
                    email = (authResult.user?.email ?: email).trim().lowercase(),
                    college = "URJA 2027",
                    rollNumber = "URJ27-${uid.takeLast(4).uppercase()}",
                    sportsOfInterest = listOf("Cricket"),
                    passCode = "URJA27-${uid.takeLast(6).uppercase()}",
                )
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One generic message for both unknown email and wrong password.
            Result.failure(IllegalArgumentException("Email or password is incorrect."))
        }
    }

    override suspend fun demoUser(): UserProfile = super.demoUser()

    override suspend fun loadUserState(userId: String): UserState? {
        return try {
            val snapshot = Firebase.firestore.collection("users").document(userId)
                .collection("state").document("main").get()
            val stateJson = snapshot.get("json") as? String ?: return null
            json.decodeFromString<UserState>(stateJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun saveUserState(userId: String, state: UserState) {
        try {
            Firebase.firestore.collection("users").document(userId)
                .collection("state").document("main")
                .set(mapOf("json" to json.encodeToString(state)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort persistence; never crash the UI.
        }
    }
}
