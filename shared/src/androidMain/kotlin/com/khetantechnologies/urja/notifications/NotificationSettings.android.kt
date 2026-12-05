package com.khetantechnologies.urja.notifications

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder

actual fun openNotificationSettings() {
    val activity = GoogleSignInActivityHolder.activity ?: return
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
        data = Uri.parse("package:${activity.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    activity.startActivity(intent)
}
