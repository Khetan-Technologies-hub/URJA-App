package com.khetantechnologies.urja

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import com.khetantechnologies.urja.notifications.NotificationPermissionStatus
import com.khetantechnologies.urja.notifications.getNotificationPermissionStatus
import com.khetantechnologies.urja.notifications.onNotificationPermissionResult
import com.khetantechnologies.urja.notifications.setNotificationPermissionLauncher
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    private var requestNotificationPermissionOnLaunch = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            onNotificationPermissionResult(granted)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        requestNotificationPermissionOnLaunch = savedInstanceState == null
        GoogleSignInActivityHolder.activity = this
        setNotificationPermissionLauncher {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            App()
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        if (!requestNotificationPermissionOnLaunch) return
        requestNotificationPermissionOnLaunch = false
        if (getNotificationPermissionStatus() == NotificationPermissionStatus.UNDETERMINED) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}



