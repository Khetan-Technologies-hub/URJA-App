package com.khetantechnologies.urja.notifications

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private const val PREFS_NAME = "urja_notification_preferences"
private const val PERMISSION_REQUEST_COMPLETED_KEY = "permission_request_completed"

private var permissionContinuation: ((NotificationPermissionStatus) -> Unit)? = null
private var notificationPermissionLauncher: (() -> Unit)? = null

fun setNotificationPermissionLauncher(launcher: () -> Unit) {
    notificationPermissionLauncher = launcher
}

fun onNotificationPermissionResult(granted: Boolean) {
    val status = if (granted) NotificationPermissionStatus.GRANTED else NotificationPermissionStatus.DENIED
    activity()?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ?.edit()
        ?.putBoolean(PERMISSION_REQUEST_COMPLETED_KEY, true)
        ?.apply()
    permissionContinuation?.invoke(status)
    permissionContinuation = null
}

private fun activity(): android.app.Activity? = GoogleSignInActivityHolder.activity

actual fun getNotificationPermissionStatus(): NotificationPermissionStatus {
    val context = activity() ?: return NotificationPermissionStatus.UNDETERMINED
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return NotificationPermissionStatus.GRANTED
    val host = activity() ?: return NotificationPermissionStatus.UNDETERMINED
    if (
        host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    ) return NotificationPermissionStatus.GRANTED

    val hasRequestedPermission = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(PERMISSION_REQUEST_COMPLETED_KEY, false)
    return if (hasRequestedPermission) {
        NotificationPermissionStatus.DENIED
    } else {
        NotificationPermissionStatus.UNDETERMINED
    }
}

actual suspend fun requestNotificationPermission(): NotificationPermissionStatus =
    suspendCoroutine { continuation ->
        val host = activity()
        if (host == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            continuation.resume(NotificationPermissionStatus.GRANTED)
            return@suspendCoroutine
        }
        permissionContinuation = { status -> continuation.resume(status) }
        notificationPermissionLauncher?.invoke()
            ?: continuation.resume(NotificationPermissionStatus.DENIED)
    }
