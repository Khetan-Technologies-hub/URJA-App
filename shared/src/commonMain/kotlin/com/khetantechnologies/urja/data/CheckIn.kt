package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.location.LocationFix
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** Where an athlete's check-in for one match stands, as the server reports it (#85). */
enum class CheckInPhase { NOT_OPEN, AVAILABLE, PENDING, VERIFIED, EXPIRED }

/** The server's answer from `getVenueCheckIn`, `startVenueCheckIn` and `claimVenueCheckIn`. */
data class CheckInSnapshot(
    val phase: CheckInPhase,
    val minStayMinutes: Int? = null,
    val radiusMeters: Int? = null,
    val startedAtMillis: Long? = null,
    val claimableAtMillis: Long? = null,
    val pointsAwarded: Int? = null,
)

/** Why a check-in step didn't go through. Each case has its own message in [CheckInStrings]. */
sealed interface CheckInError {
    /** A refusal with a stable `details.reason` from the server (#85). */
    data class Refused(val reason: String, val distanceMeters: Int? = null, val radiusMeters: Int? = null) : CheckInError
    /** The athlete refused location access; only Settings can change it. */
    data object PermissionDenied : CheckInError
    /** No fix within the timeout, or location services are off. */
    data object LocationUnavailable : CheckInError
    /** The server couldn't be reached. */
    data object Network : CheckInError
    data object NotSignedIn : CheckInError
    data object Unknown : CheckInError
}

class CheckInException(val error: CheckInError, cause: Throwable? = null) : Exception(error.toString(), cause)

/**
 * Venue check-in on the server (#85). The server decides everything: whether check-in is open,
 * the radius, the stay and the points. Every call throws [CheckInException] on failure.
 */
interface CheckInRepository {
    @Throws(CheckInException::class, CancellationException::class)
    suspend fun checkInStatus(matchId: String): CheckInSnapshot

    @Throws(CheckInException::class, CancellationException::class)
    suspend fun startCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot

    @Throws(CheckInException::class, CancellationException::class)
    suspend fun claimCheckIn(matchId: String, fix: LocationFix): CheckInSnapshot
}

// --- Wire format ---

@Serializable
data class CheckInStatusRequest(val matchId: String)

@Serializable
data class CheckInStepRequest(val matchId: String, val fix: LocationFix)

@Serializable
data class CheckInStateDto(
    val state: String,
    val minStayMinutes: Int? = null,
    val radiusMeters: Int? = null,
    val startedAtMillis: Long? = null,
    val claimableAtMillis: Long? = null,
    val pointsAwarded: Int? = null,
)

/** An unknown state is treated as closed, never guessed as open. */
fun CheckInStateDto.toSnapshot(): CheckInSnapshot = CheckInSnapshot(
    phase = CheckInPhase.entries.firstOrNull { it.name == state } ?: CheckInPhase.NOT_OPEN,
    minStayMinutes = minStayMinutes,
    radiusMeters = radiusMeters,
    startedAtMillis = startedAtMillis,
    claimableAtMillis = claimableAtMillis,
    pointsAwarded = pointsAwarded,
)

/**
 * Maps a callable failure. [code] is the Functions error code name (e.g. `FAILED_PRECONDITION`),
 * [details] the error's `details` map as the platform SDK hands it over.
 */
fun checkInErrorFrom(code: String, details: Any?): CheckInError {
    val map = details as? Map<*, *>
    val reason = map?.get("reason") as? String
    if (reason != null) {
        return CheckInError.Refused(
            reason = reason,
            distanceMeters = map["distanceMeters"].asInt(),
            radiusMeters = map["radiusMeters"].asInt(),
        )
    }
    return when (code) {
        "UNAVAILABLE", "DEADLINE_EXCEEDED" -> CheckInError.Network
        "UNAUTHENTICATED" -> CheckInError.NotSignedIn
        else -> CheckInError.Unknown
    }
}

/** A number from callable `details`: a Kotlin number on Android, possibly an `NSNumber` on iOS. */
private fun Any?.asInt(): Int? = (this as? Number)?.toInt() ?: this?.toString()?.toDoubleOrNull()?.toInt()

/** Every check-in text the athlete sees, in one place for translation (#86). */
object CheckInStrings {
    const val TITLE = "VENUE CHECK-IN"
    const val SECTION = "Check-in"
    const val INTRO = "Check in at the venue with your phone's GPS to earn +150 points."
    const val LOADING = "Checking your check-in…"
    const val NOT_OPEN = "Check-in isn't open for this match yet."
    const val SIGN_IN_NEEDED = "Check-in works for signed-in athletes at the venue. The demo pass can't check in."
    const val EXPIRED = "This check-in has expired."
    const val VERIFIED = "Verified · +150 earned"
    const val START = "Start check-in"
    const val CLAIM = "Claim +150"
    const val RATIONALE = "URJA uses your location once, when you tap, to confirm you're at the venue."
    const val OPEN_SETTINGS = "Open Settings"
    const val RETRY = "Retry"
    const val CLAIM_READY = "You can claim your points now."
    const val LEDGER_TITLE = "Venue Check-In"
    const val PERMISSION_DENIED = "Location access is off for URJA. Turn it on in Settings to check in."
    const val LOCATION_UNAVAILABLE = "Couldn't get your location. Check that location is on, then try again."
    const val NETWORK = "No Internet. Your check-in wasn't sent. Try again."
    const val NOT_SIGNED_IN = "Your session has ended. Sign in again to check in."
    const val UNKNOWN = "Something went wrong. Try again."

    fun minStay(minutes: Int): String =
        if (minutes == 0) "Claim your +150 right after you check in." else "Stay at least $minutes min to earn +150."

    fun checkedInAt(time: String): String = "Checked in at $time"

    fun claimIn(remaining: String): String = "You can claim in $remaining"

    /** `1h 05m`, `4m 09s` or `0m 30s`, for the claim countdown. */
    fun countdown(remainingMillis: Long): String {
        val totalSeconds = (remainingMillis.coerceAtLeast(0) + 999) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "${hours}h ${minutes.pad()}m" else "${minutes}m ${seconds.pad()}s"
    }

    fun message(error: CheckInError): String = when (error) {
        CheckInError.PermissionDenied -> PERMISSION_DENIED
        CheckInError.LocationUnavailable -> LOCATION_UNAVAILABLE
        CheckInError.Network -> NETWORK
        CheckInError.NotSignedIn -> NOT_SIGNED_IN
        CheckInError.Unknown -> UNKNOWN
        is CheckInError.Refused -> when (error.reason) {
            "NOT_LIVE" -> "Check-in is open only while the match is live."
            "NOT_OPEN" -> NOT_OPEN
            "ALREADY_VERIFIED" -> "You've already checked in to this match."
            "NO_START" -> "Start your check-in first."
            "TOO_EARLY" -> "It's too early to claim. Stay a little longer."
            "WINDOW_EXPIRED" -> EXPIRED
            "DAILY_LIMIT" -> "You've reached today's limit of 5 check-ins."
            "OUTSIDE_RADIUS" ->
                if (error.distanceMeters != null && error.radiusMeters != null) {
                    "You're ${error.distanceMeters} m from the venue. Check-in works within ${error.radiusMeters} m."
                } else {
                    "You're too far from the venue to check in."
                }
            "INACCURATE_FIX" -> "Your location isn't precise enough. Move to open sky and try again."
            "STALE_FIX" -> "Your location reading was too old. Try again."
            "MOCK_LOCATION" -> "A mock location app is on. Turn it off to check in."
            "INVALID_FIX" -> "Your location couldn't be read. Try again."
            else -> UNKNOWN
        }
    }

    /** Errors the athlete can fix by trying again (location, network, a fresh reading). */
    fun canRetry(error: CheckInError): Boolean = when (error) {
        CheckInError.LocationUnavailable, CheckInError.Network, CheckInError.Unknown -> true
        is CheckInError.Refused -> error.reason in setOf("OUTSIDE_RADIUS", "INACCURATE_FIX", "STALE_FIX", "INVALID_FIX", "TOO_EARLY")
        else -> false
    }

    private fun Long.pad() = toString().padStart(2, '0')
}
