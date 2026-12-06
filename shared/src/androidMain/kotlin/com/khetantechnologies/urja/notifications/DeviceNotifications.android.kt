package com.khetantechnologies.urja.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.net.Uri
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import com.khetantechnologies.urja.model.NotificationPrefs
import com.khetantechnologies.urja.model.UrjaRoute
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object AndroidNotificationBridge {
    const val MATCH_ID_EXTRA = "notification_match_id"
    var pendingMatchId: String? = null
    var permissionResultCallback: ((Boolean) -> Unit)? = null
    var requestPermission: (((Boolean) -> Unit) -> Unit)? = null

    fun completePermissionRequest(granted: Boolean) {
        permissionResultCallback?.also { callback ->
            permissionResultCallback = null
            callback(granted)
        }
    }
}

private const val CHANNEL_ID = "urja_updates"
private const val PREFS_NAME = "urja_device_notifications"
private const val PREFS_SETTINGS_NAME = "urja_notification_preferences"

actual suspend fun getNotificationPermissionStatus(): NotificationPermissionStatus =
    currentNotificationPermissionStatus().also {
        if (it == NotificationPermissionStatus.GRANTED) {
            GoogleSignInActivityHolder.activity?.let(AndroidRemoteNotificationRegistration::refresh)
        }
    }

private fun currentNotificationPermissionStatus(): NotificationPermissionStatus {
    val context = GoogleSignInActivityHolder.activity ?: return NotificationPermissionStatus.UNDETERMINED
    if (Build.VERSION.SDK_INT < 33) return NotificationPermissionStatus.GRANTED
    return if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        NotificationPermissionStatus.GRANTED
    } else {
        NotificationPermissionStatus.DENIED
    }
}

actual suspend fun requestNotificationPermission(): NotificationPermissionStatus {
    if (Build.VERSION.SDK_INT < 33) return NotificationPermissionStatus.GRANTED
    if (getNotificationPermissionStatus() == NotificationPermissionStatus.GRANTED) {
        return NotificationPermissionStatus.GRANTED
    }
    return suspendCancellableCoroutine { continuation ->
        val request = AndroidNotificationBridge.requestPermission
        if (request == null) {
            continuation.resumeWith(Result.failure(IllegalStateException("Notification permission launcher is not available.")))
        } else {
            request { granted ->
                if (continuation.isActive) {
                    continuation.resume(
                        if (granted) NotificationPermissionStatus.GRANTED else NotificationPermissionStatus.DENIED,
                    )
                    if (granted) {
                        GoogleSignInActivityHolder.activity?.let(AndroidRemoteNotificationRegistration::refresh)
                    }
                }
            }
        }
    }
}

actual fun scheduleDeviceNotification(id: String, title: String, body: String, matchId: String?) {
    val activity = GoogleSignInActivityHolder.activity ?: return
    if (currentNotificationPermissionStatus() != NotificationPermissionStatus.GRANTED) return

    val preferences = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    if (preferences.getBoolean(id, false)) return

    val manager = activity.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "URJA updates", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    val launchIntent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)?.apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (matchId != null) putExtra(AndroidNotificationBridge.MATCH_ID_EXTRA, matchId)
    }
    val contentIntent = launchIntent?.let {
        PendingIntent.getActivity(
            activity,
            id.hashCode(),
            it,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(activity, CHANNEL_ID)
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(activity)
    }
        .setSmallIcon(activity.applicationInfo.icon)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(Notification.BigTextStyle().bigText(body))
        .setAutoCancel(true)

    if (contentIntent != null) builder.setContentIntent(contentIntent)
    manager.notify(id.hashCode(), builder.build())
    preferences.edit().putBoolean(id, true).apply()
}

actual fun getPendingNotificationRoute(): UrjaRoute.MatchDetail? =
    AndroidNotificationBridge.pendingMatchId
        .also { AndroidNotificationBridge.pendingMatchId = null }
        ?.let { UrjaRoute.MatchDetail(it) }

actual fun loadNotificationPrefs(): NotificationPrefs {
    val context = GoogleSignInActivityHolder.activity?.applicationContext
        ?: return NotificationPrefs()
    val preferences = context.getSharedPreferences(PREFS_SETTINGS_NAME, Context.MODE_PRIVATE)
    return NotificationPrefs(
        matchStarting = preferences.getBoolean("match_starting", true),
        resultsPosted = preferences.getBoolean("results_posted", true),
        liveStreams = preferences.getBoolean("live_updates", true),
        pointsAwarded = preferences.getBoolean("points_awarded", true),
    )
}

actual fun persistNotificationPrefs(prefs: NotificationPrefs) {
    val context = GoogleSignInActivityHolder.activity?.applicationContext ?: return
    AndroidRemoteNotificationRegistration.updatePreferences(context, prefs)
}

actual fun getRemoteNotificationDeviceId(): String {
    val context = checkNotNull(GoogleSignInActivityHolder.activity?.applicationContext) {
        "Notification registration is unavailable without an active app context."
    }
    return AndroidRemoteNotificationRegistration.deviceId(context)
}

actual fun openNotificationSettings() {
    val activity = checkNotNull(GoogleSignInActivityHolder.activity) {
        "Notification settings are unavailable without an active app window."
    }
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", activity.packageName, null),
        )
    }
    activity.startActivity(intent)
}
