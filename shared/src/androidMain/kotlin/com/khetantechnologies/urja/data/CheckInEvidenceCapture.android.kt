package com.khetantechnologies.urja.data

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.location.Criteria
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream

@Composable
actual fun rememberCheckInEvidenceCapture(
    onResult: (Result<CheckInEvidence>) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestOnResult by rememberUpdatedState(onResult)
    val locationManager = remember(context) {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    var pendingLocation by remember { mutableStateOf<Location?>(null) }
    var locationRequestActive by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        val location = pendingLocation
        pendingLocation = null
        if (bitmap == null || location == null) {
            latestOnResult(Result.failure(IllegalStateException("A camera photo is required for check-in.")))
        } else {
            latestOnResult(runCatching { bitmap.toEvidence(location) })
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val hasLocation = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!hasLocation) {
            latestOnResult(Result.failure(SecurityException("Location permission is required for check-in.")))
            return@rememberLauncherForActivityResult
        }

        try {
            val provider = locationManager.getBestProvider(
                Criteria().apply { accuracy = Criteria.ACCURACY_FINE },
                true,
            )
            if (provider == null) {
                latestOnResult(Result.failure(IllegalStateException("No location provider is available.")))
                return@rememberLauncherForActivityResult
            }
            locationRequestActive = true
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!locationRequestActive) return
                    locationRequestActive = false
                    locationManager.removeUpdates(this)
                    pendingLocation = location
                    cameraLauncher.launch(null)
                }

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            Handler(Looper.getMainLooper()).postDelayed({
                if (locationRequestActive) {
                    locationRequestActive = false
                    locationManager.removeUpdates(listener)
                    latestOnResult(
                        Result.failure(IllegalStateException("Could not obtain a current GPS location.")),
                    )
                }
            }, 15_000)
        } catch (error: SecurityException) {
            latestOnResult(Result.failure(error))
        } catch (error: IllegalArgumentException) {
            latestOnResult(Result.failure(IllegalStateException("No location provider is available.", error)))
        }
    }

    return {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }
}

private fun Bitmap.toEvidence(location: Location): CheckInEvidence {
    val output = ByteArrayOutputStream()
    if (!compress(Bitmap.CompressFormat.JPEG, 70, output)) {
        throw IllegalStateException("Unable to encode the venue photo.")
    }
    val encodedPhoto = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    return CheckInEvidence(
        latitude = location.latitude,
        longitude = location.longitude,
        photoDataUrl = "data:image/jpeg;base64,$encodedPhoto",
    )
}
