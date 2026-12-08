package com.khetantechnologies.urja.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.provider.Settings
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor
import kotlin.coroutines.resume

/**
 * Connects the shared code to the Activity's permission launcher. `MainActivity` sets
 * [launchRequest] to launch `RequestMultiplePermissions` for fine and coarse location, and calls
 * [completePermissionRequest] with the result.
 */
object AndroidLocationBridge {
    var launchRequest: (() -> Unit)? = null
    private var pending: ((Boolean) -> Unit)? = null

    internal fun launch(callback: (Boolean) -> Unit): Boolean {
        val request = launchRequest ?: return false
        pending = callback
        request()
        return true
    }

    /** [granted] is true when either fine or coarse location was granted. */
    fun completePermissionRequest(granted: Boolean) {
        pending?.also { callback ->
            pending = null
            callback(granted)
        }
    }
}

private const val PREFS = "urja_location"
private const val ASKED = "asked_location_permission"

private class AndroidDeviceLocation : DeviceLocation {
    private val activity: Activity? get() = GoogleSignInActivityHolder.activity

    private fun Context.isGranted(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override suspend fun permissionState(): LocationPermission {
        val activity = activity ?: return LocationPermission.NOT_DETERMINED
        if (activity.isGranted()) return LocationPermission.GRANTED
        val asked = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ASKED, false)
        // Android shows the prompt again after a single refusal (the rationale flag is then set);
        // after "Don't allow" twice it never shows again, and only Settings can grant it.
        val canAsk = !asked || activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        return if (canAsk) LocationPermission.NOT_DETERMINED else LocationPermission.DENIED
    }

    override suspend fun requestPermission(): LocationPermission {
        val activity = activity ?: return LocationPermission.DENIED
        if (activity.isGranted()) return LocationPermission.GRANTED
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ASKED, true).apply()
        val granted = suspendCancellableCoroutine { continuation ->
            val launched = AndroidLocationBridge.launch { result ->
                if (continuation.isActive) continuation.resume(result)
            }
            if (!launched) continuation.resume(false)
        }
        return if (granted) LocationPermission.GRANTED else LocationPermission.DENIED
    }

    @SuppressLint("MissingPermission")
    override suspend fun currentFix(timeoutMillis: Long): LocationFix? {
        val activity = activity ?: return null
        if (!activity.isGranted()) return null
        val manager = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
            ?: return null
        val location = withTimeoutOrNull(timeoutMillis) { singleFix(manager, provider, activity.mainExecutor) }
            ?: return null
        return LocationFix(
            lat = location.latitude,
            lng = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy.toDouble() else 9_999.0,
            takenAtMillis = location.time,
            isMock = location.isMockLocation(),
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun singleFix(manager: LocationManager, provider: String, executor: Executor): Location? =
        suspendCancellableCoroutine { continuation ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                manager.getCurrentLocation(provider, signal, executor) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (continuation.isActive) continuation.resume(location)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
                continuation.invokeOnCancellation { manager.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }

    private fun Location.isMockLocation(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) isMock else @Suppress("DEPRECATION") isFromMockProvider

    override fun openSettings() {
        val activity = activity ?: return
        activity.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
        )
    }
}

actual fun platformDeviceLocation(): DeviceLocation = AndroidDeviceLocation()
