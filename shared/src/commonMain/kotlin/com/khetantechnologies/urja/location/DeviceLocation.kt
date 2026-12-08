package com.khetantechnologies.urja.location

import kotlinx.serialization.Serializable

/** One GPS reading, sent as-is to the check-in callables (#85, #86). */
@Serializable
data class LocationFix(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Double,
    val takenAtMillis: Long,
    val isMock: Boolean,
)

enum class LocationPermission {
    /** The athlete hasn't been asked yet. */
    NOT_DETERMINED,
    GRANTED,
    /** Refused (or restricted); only the system Settings can change it now. */
    DENIED,
}

/**
 * The device's location, used only at the moment of a check-in step: no background tracking and
 * no periodic updates (#86 out of scope).
 */
interface DeviceLocation {
    suspend fun permissionState(): LocationPermission

    /** Shows the platform's own permission prompt and returns the answer. */
    suspend fun requestPermission(): LocationPermission

    /** One fresh fix, or `null` when none arrives within [timeoutMillis] or location is off. */
    suspend fun currentFix(timeoutMillis: Long = FIX_TIMEOUT_MILLIS): LocationFix?

    /** Opens this app's page in the system Settings, where a denied permission can be changed. */
    fun openSettings()

    companion object {
        const val FIX_TIMEOUT_MILLIS = 20_000L
    }
}

/** The platform implementation: `LocationManager` on Android, `CLLocationManager` on iOS. */
expect fun platformDeviceLocation(): DeviceLocation
