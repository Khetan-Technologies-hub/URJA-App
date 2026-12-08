package com.khetantechnologies.urja.location

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * One-shot, when-in-use location with `CLLocationManager` (#86). The manager and its delegate live
 * on the main thread, as Core Location requires. Mock locations can't be detected reliably on iOS,
 * so [LocationFix.isMock] is always false.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosDeviceLocation : DeviceLocation {
    private var manager: CLLocationManager? = null
    private val delegate = Delegate()

    private fun manager(): CLLocationManager = manager ?: CLLocationManager().also {
        it.delegate = delegate
        it.desiredAccuracy = kCLLocationAccuracyBest
        manager = it
    }

    private fun stateOf(status: Int): LocationPermission = when (status) {
        kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> LocationPermission.GRANTED
        kCLAuthorizationStatusNotDetermined -> LocationPermission.NOT_DETERMINED
        else -> LocationPermission.DENIED
    }

    override suspend fun permissionState(): LocationPermission = withContext(Dispatchers.Main) {
        stateOf(manager().authorizationStatus)
    }

    override suspend fun requestPermission(): LocationPermission = withContext(Dispatchers.Main) {
        val manager = manager()
        val current = stateOf(manager.authorizationStatus)
        if (current != LocationPermission.NOT_DETERMINED) return@withContext current
        suspendCancellableCoroutine { continuation ->
            delegate.onAuthorization = { status ->
                val state = stateOf(status)
                if (state != LocationPermission.NOT_DETERMINED && continuation.isActive) {
                    delegate.onAuthorization = null
                    continuation.resume(state)
                }
            }
            continuation.invokeOnCancellation { delegate.onAuthorization = null }
            manager.requestWhenInUseAuthorization()
        }
    }

    override suspend fun currentFix(timeoutMillis: Long): LocationFix? = withContext(Dispatchers.Main) {
        val manager = manager()
        if (stateOf(manager.authorizationStatus) != LocationPermission.GRANTED) return@withContext null
        val location = withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine<CLLocation?> { continuation ->
                delegate.onLocation = { location ->
                    delegate.onLocation = null
                    if (continuation.isActive) continuation.resume(location)
                }
                continuation.invokeOnCancellation { delegate.onLocation = null }
                manager.requestLocation()
            }
        } ?: return@withContext null
        val (lat, lng) = location.coordinate.useContents { latitude to longitude }
        LocationFix(
            lat = lat,
            lng = lng,
            accuracyMeters = location.horizontalAccuracy,
            takenAtMillis = (location.timestamp.timeIntervalSince1970 * 1000).toLong(),
            isMock = false,
        )
    }

    override fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }

    private class Delegate : NSObject(), CLLocationManagerDelegateProtocol {
        var onAuthorization: ((Int) -> Unit)? = null
        var onLocation: ((CLLocation?) -> Unit)? = null

        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            onAuthorization?.invoke(manager.authorizationStatus)
        }

        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            onLocation?.invoke(didUpdateLocations.lastOrNull() as? CLLocation)
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            onLocation?.invoke(null)
        }
    }
}

actual fun platformDeviceLocation(): DeviceLocation = IosDeviceLocation()
