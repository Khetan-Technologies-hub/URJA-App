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
    private const val PROFILE_UID_KEY = "profile_complete_uid"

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

    /** [removeRemote] false skips the Firestore device delete, e.g. after sign-out or account deletion. */
    fun setProfileComplete(context: Context, uid: String?, complete: Boolean, removeRemote: Boolean = true) {
        val appContext = context.applicationContext
        val preferences = appContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        val previousUid = preferences.getString(PROFILE_UID_KEY, null)
        val nextUid = uid.takeIf { complete }
        preferences.edit().apply {
            if (nextUid == null) remove(PROFILE_UID_KEY) else putString(PROFILE_UID_KEY, nextUid)
        }.apply()

        val id = deviceId(appContext)
        if (removeRemote) {
            if (previousUid != null && previousUid != nextUid) remove(previousUid, id)
            if (uid != null && !complete) remove(uid, id)
        }
        if (nextUid != null && FirebaseAuth.getInstance().currentUser?.uid == nextUid) {
            refresh(appContext)
        }
    }

    fun updatePreferences(context: Context, prefs: NotificationPrefs) {
        val settings = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        settings.edit()
            .putBoolean("match_starting", prefs.matchStarting)
            .putBoolean("results_posted", prefs.resultsPosted)
            .putBoolean("live_updates", prefs.liveStreams)
            .putBoolean("points_awarded", prefs.pointsAwarded)
            .apply()
    }

    fun showRemoteNotification(context: Context, message: RemoteMessage) {
        if (!notificationsAllowed(context)) return

        val notificationId = message.data["eventId"] ?: message.messageId
            ?: "remote_${System.currentTimeMillis()}"
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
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
        val preferences = context.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        if (preferences.getString(PROFILE_UID_KEY, null) != uid) return
        val id = deviceId(context)
        if (!notificationsAllowed(context)) {
            remove(uid, id)
            return
        }

        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("notificationDevices")
            .document(id)
            .set(
                mapOf(
                    "token" to token,
                    "platform" to "android",
                    "profileComplete" to true,
                    "categories" to FieldValue.delete(),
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

}
