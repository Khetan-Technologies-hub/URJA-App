package com.khetantechnologies.urja.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.khetantechnologies.urja.auth.GoogleSignInActivityHolder
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private const val CHANNEL_ID = "urja_match_events"
private const val CHANNEL_NAME = "URJA match events"
private const val PENDING_MATCH_EXTRA = "urja_pending_match_id"

private var permissionContinuation: ((NotificationPermissionStatus) -> Unit)? = null
private var notificationId = 1000
private var notificationPermissionLauncher: (() -> Unit)? = null

fun setNotificationPermissionLauncher(launcher: () -> Unit) {
    notificationPermissionLauncher = launcher
}

fun onNotificationPermissionResult(granted: Boolean) {
    val status = if (granted) NotificationPermissionStatus.GRANTED else NotificationPermissionStatus.DENIED
    permissionContinuation?.invoke(status)
    permissionContinuation = null
}

private fun activity(): android.app.Activity? = GoogleSignInActivityHolder.activity

private fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        channel.description = "Sample match starts, live score updates and final results"
        manager.createNotificationChannel(channel)
    }
}

actual fun getNotificationPermissionStatus(): NotificationPermissionStatus {
    val context = activity() ?: return NotificationPermissionStatus.UNDETERMINED
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return NotificationPermissionStatus.GRANTED
    val host = activity() ?: return NotificationPermissionStatus.UNDETERMINED
    return if (
        host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    ) NotificationPermissionStatus.GRANTED else NotificationPermissionStatus.DENIED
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

actual fun scheduleDemoMatchNotification(
    category: MatchNotificationCategory,
    matchId: String,
    title: String,
    body: String,
) {
    val context = activity()?.applicationContext ?: return
    if (getNotificationPermissionStatus() != NotificationPermissionStatus.GRANTED) return
    val host = activity() ?: return
    ensureChannel(context)

    val intent = Intent(context, host.javaClass).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(PENDING_MATCH_EXTRA, matchId)
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        android.app.Notification.Builder(context, CHANNEL_ID)
    } else {
        android.app.Notification.Builder(context)
    }
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(android.app.Notification.BigTextStyle().bigText(body))
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.notify(notificationId++, notification)
}

actual fun getPendingNotificationMatchId(): String? {
    val host = activity() ?: return null
    val matchId = host.intent?.getStringExtra(PENDING_MATCH_EXTRA)
    if (matchId != null) host.intent?.removeExtra(PENDING_MATCH_EXTRA)
    return matchId
}
