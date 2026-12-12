package com.khetantechnologies.urja

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import com.khetantechnologies.urja.location.AndroidLocationBridge
import com.khetantechnologies.urja.notifications.AndroidNotificationBridge
import com.khetantechnologies.urja.notifications.AndroidRemoteNotificationRegistration
import com.khetantechnologies.urja.navigation.DeepLinkInbox
import com.khetantechnologies.urja.navigation.UrjaDeepLink
import com.khetantechnologies.urja.ui.content.FestShowcase
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    private var profileListener: ListenerRegistration? = null
    private var observedUid: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val currentUid = auth.currentUser?.uid
        if (currentUid == observedUid && (currentUid == null || profileListener != null)) {
            return@AuthStateListener
        }

        profileListener?.remove()
        profileListener = null
        observedUid?.let {
            // Signed out or deleted: no Auth user left to delete the registration with.
            AndroidRemoteNotificationRegistration.setProfileComplete(this, it, false, removeRemote = currentUid != null)
        }
        FirebaseAnalytics.getInstance(this).setUserProperty("profile_complete", null)
        observedUid = currentUid
        if (currentUid == null) {
            AndroidRemoteNotificationRegistration.setProfileComplete(this, null, false)
            return@AuthStateListener
        }

        profileListener = FirebaseFirestore.getInstance()
            .collection("users")
            .document(currentUid)
            .addSnapshotListener(this) { snapshot, error ->
                if (observedUid != currentUid || FirebaseAuth.getInstance().currentUser?.uid != currentUid) {
                    return@addSnapshotListener
                }
                if (error != null) {
                    Log.e("UrjaPush", "Could not check profile completion for push registration.", error)
                    AndroidRemoteNotificationRegistration.setProfileComplete(this, currentUid, false)
                    FirebaseAnalytics.getInstance(this).setUserProperty("profile_complete", null)
                    return@addSnapshotListener
                }
                // No profile document (e.g. the account was just deleted): no device writes or deletes.
                if (snapshot == null || !snapshot.exists()) {
                    FirebaseAnalytics.getInstance(this).setUserProperty("profile_complete", null)
                    AndroidRemoteNotificationRegistration.setProfileComplete(this, currentUid, false, removeRemote = false)
                    return@addSnapshotListener
                }
                val complete = snapshot.getBoolean("profileComplete") == true
                FirebaseAnalytics.getInstance(this).setUserProperty(
                    "profile_complete",
                    if (complete) "true" else null,
                )
                AndroidRemoteNotificationRegistration.setProfileComplete(this, currentUid, complete)
            }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            AndroidNotificationBridge.completePermissionRequest(granted)
        }

    // Venue check-in (#86): asked only when the athlete taps Start or Claim.
    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            AndroidLocationBridge.completePermissionRequest(results.values.any { it })
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Phones stay in portrait; tablets turn freely (#121). Set before the first frame.
        applyUrjaOrientation()
        GoogleSignInActivityHolder.activity = this
        AndroidRemoteNotificationRegistration.ensureChannel(this)
        clearLegacySampleNotifications()
        FirebaseAuth.getInstance().addAuthStateListener(authStateListener)
        AndroidNotificationBridge.requestPermission = { callback ->
            AndroidNotificationBridge.permissionResultCallback = callback
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        AndroidLocationBridge.launchRequest = {
            locationPermissionLauncher.launch(
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
        // A relaunch after process death replays the old intent; only a fresh launch carries a link.
        if (savedInstanceState == null) handleLinkIntent(intent)

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLinkIntent(intent)
    }

    /** Sends an `urja://` link, or a notification's match, to the shared app (#80). */
    private fun handleLinkIntent(intent: Intent?) {
        intent ?: return
        val uri = intent.data?.takeIf { it.scheme.equals(UrjaDeepLink.SCHEME, ignoreCase = true) }
        val link = uri?.toString()
            ?: (intent.getStringExtra(AndroidNotificationBridge.MATCH_ID_EXTRA) ?: intent.getStringExtra("matchId"))
                ?.let(UrjaDeepLink::forNotificationMatch)
        link?.let(DeepLinkInbox::offer)
    }

    override fun onDestroy() {
        FirebaseAuth.getInstance().removeAuthStateListener(authStateListener)
        profileListener?.remove()
        super.onDestroy()
    }

    private fun clearLegacySampleNotifications() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        FestShowcase.notifications.forEach { manager.cancel(it.id.hashCode()) }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}



