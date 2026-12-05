package com.khetantechnologies.urja

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import com.khetantechnologies.urja.notifications.AndroidNotificationBridge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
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
        AndroidNotificationBridge.requestPermission = { callback ->
            AndroidNotificationBridge.permissionResultCallback = callback
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        intent?.getStringExtra(AndroidNotificationBridge.MATCH_ID_EXTRA)?.let {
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
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}



