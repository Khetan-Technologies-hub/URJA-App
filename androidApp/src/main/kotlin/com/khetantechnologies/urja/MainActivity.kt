package com.khetantechnologies.urja

import android.app.NotificationManager
import android.content.Context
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
import com.khetantechnologies.urja.notifications.AndroidNotificationBridge
import com.khetantechnologies.urja.notifications.AndroidRemoteNotificationRegistration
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
            AndroidRemoteNotificationRegistration.setProfileComplete(this, it, false)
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
                val complete = snapshot?.getBoolean("profileComplete") == true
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        GoogleSignInActivityHolder.activity = this
        AndroidRemoteNotificationRegistration.ensureChannel(this)
        clearLegacySampleNotifications()
        FirebaseAuth.getInstance().addAuthStateListener(authStateListener)
        AndroidNotificationBridge.requestPermission = { callback ->
            AndroidNotificationBridge.permissionResultCallback = callback
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val notificationMatchId =
            intent?.getStringExtra(AndroidNotificationBridge.MATCH_ID_EXTRA)
                ?: intent?.getStringExtra("matchId")
        notificationMatchId?.let {
            AndroidNotificationBridge.pendingMatchId = it
        }

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AndroidNotificationBridge.pendingMatchId =
            intent.getStringExtra(AndroidNotificationBridge.MATCH_ID_EXTRA)
                ?: intent.getStringExtra("matchId")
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



