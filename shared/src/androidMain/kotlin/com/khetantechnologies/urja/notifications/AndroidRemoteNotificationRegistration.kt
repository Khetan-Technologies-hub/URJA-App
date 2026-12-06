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
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.RemoteMessage
import com.khetantechnologies.urja.model.NotificationPrefs
import java.util.UUID

object AndroidRemoteNotificationRegistration {
    private const val TAG = "UrjaPush"
    private const val DEVICE_PREFS = "urja_remote_notification_device"
    private const val SETTINGS_PREFS = "urja_notification_preferences"
    private const val CHANNEL_ID = "urja_updates"
    private const val DEVICE_ID_KEY = "device_id"
    private const val TOKEN_KEY = "fcm_token"

    @Suppress("DEPRECATION")
    fun refresh(context: Context) {
        ensureChannel(context)
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token -> syncToken(context, token) }
            .addOnFailureListener { error -> Log.e(TAG, "Could not obtain an FCM registration token.", error) }
    }

    fun syncToken(context: Context, token: String) {
        sync(context.applicationContext, token)
    }

    fun syncAfterAuthChange(context: Context, currentUid: String?) {
        if (currentUid != null) refresh(context)
    }

    fun updatePreferences(context: Context, prefs: NotificationPrefs) {
        val settings = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        settings.edit()
            .putBoolean("match_starting", prefs.matchStarting)
            .putBoolean("results_posted", prefs.resultsPosted)
            .putBoolean("live_updates", prefs.liveStreams)
            .putBoolean("points_awarded", prefs.pointsAwarded)
            .apply()
        val token = context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
            .getString(TOKEN_KEY, null)
        if (token != null) sync(context.applicationContext, token)
    }

    fun showRemoteNotification(context: Context, message: RemoteMessage) {
        val category = message.data["category"] ?: return
        if (!isCategoryEnabled(context, category) || !notificationsAllowed(context)) return

        val notificationId = message.data["eventId"] ?: "${category}_${message.data["matchId"]}"
        val title = message.notification?.title ?: return
        val body = message.notification?.body.orEmpty()
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            message.data["matchId"]?.let {
                putExtra(AndroidNotificationBridge.MATCH_ID_EXTRA, it)
            }
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                notificationId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
            .setSmallIcon(context.applicationInfo.icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
        if (contentIntent != null) builder.setContentIntent(contentIntent)
        manager.notify(notificationId.hashCode(), builder.build())
    }

    private fun sync(context: Context, token: String) {
        context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(TOKEN_KEY, token)
            .apply()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val id = deviceId(context)
        if (!notificationsAllowed(context)) {
            remove(uid, id)
            return
        }

        val settings = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("notificationDevices")
            .document(id)
            .set(
                mapOf(
                    "token" to token,
                    "platform" to "android",
                    "categories" to mapOf(
                        "matchStarting" to settings.getBoolean("match_starting", true),
                        "liveUpdates" to settings.getBoolean("live_updates", true),
                        "resultsPosted" to settings.getBoolean("results_posted", true),
                        "pointsAwarded" to settings.getBoolean("points_awarded", true),
                    ),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            )
            .addOnFailureListener { error ->
                Log.e(TAG, "Could not register this device for remote notifications.", error)
            }
    }

    private fun remove(uid: String, id: String) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("notificationDevices")
            .document(id)
            .delete()
            .addOnFailureListener { error ->
                Log.e(TAG, "Could not remove the signed-out device registration.", error)
            }
    }

    fun deviceId(context: Context): String {
        val preferences = context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        return preferences.getString(DEVICE_ID_KEY, null) ?: UUID.randomUUID().toString().also {
            preferences.edit().putString(DEVICE_ID_KEY, it).apply()
        }
    }

    private fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .areNotificationsEnabled()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "URJA updates", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    private fun isCategoryEnabled(context: Context, category: String): Boolean {
        val key = when (category) {
            "matchStarting" -> "match_starting"
            "liveUpdates" -> "live_updates"
            "resultsPosted" -> "results_posted"
            "pointsAwarded" -> "points_awarded"
            else -> return false
        }
        return context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
            .getBoolean(key, true)
    }
}
