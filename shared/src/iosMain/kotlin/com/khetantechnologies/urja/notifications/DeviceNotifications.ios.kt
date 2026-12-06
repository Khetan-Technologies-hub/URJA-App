package com.khetantechnologies.urja.notifications

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSLog
import platform.Foundation.NSUUID
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import com.khetantechnologies.urja.model.NotificationPrefs
import com.khetantechnologies.urja.model.UrjaRoute
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

private const val PENDING_MATCH_ID_KEY = "urja_pending_notification_match_id"
private const val POSTED_IDS_KEY = "urja_posted_device_notification_ids"

actual suspend fun getNotificationPermissionStatus(): NotificationPermissionStatus =
    suspendCancellableCoroutine { continuation ->
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { settings ->
                if (continuation.isActive) {
                    continuation.resume(
                        when (settings.authorizationStatus) {
                            UNAuthorizationStatusAuthorized,
                            UNAuthorizationStatusProvisional -> {
                                UIApplication.sharedApplication.registerForRemoteNotifications()
                                NotificationPermissionStatus.GRANTED
                            }
                            UNAuthorizationStatusDenied -> NotificationPermissionStatus.DENIED
                            UNAuthorizationStatusNotDetermined -> NotificationPermissionStatus.UNDETERMINED
                            else -> NotificationPermissionStatus.GRANTED
                        },
                    )
                }
            }
    }

actual suspend fun requestNotificationPermission(): NotificationPermissionStatus =
    suspendCancellableCoroutine { continuation ->
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
            ) { granted, error ->
                if (!continuation.isActive) return@requestAuthorizationWithOptions
                if (error != null) {
                    continuation.resumeWith(
                        Result.failure(IllegalStateException(error.localizedDescription)),
                    )
                } else {
                    continuation.resume(
                        if (granted) NotificationPermissionStatus.GRANTED else NotificationPermissionStatus.DENIED,
                    )
                    if (granted) {
                        UIApplication.sharedApplication.registerForRemoteNotifications()
                    }
                }
            }
    }

actual fun scheduleDeviceNotification(id: String, title: String, body: String, matchId: String?) {
    val defaults = NSUserDefaults.standardUserDefaults
    val postedIds = defaults.stringArrayForKey(POSTED_IDS_KEY).orEmpty()
    if (id in postedIds) return

    val content = UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(body)
        setSound(UNNotificationSound.defaultSound)
        if (matchId != null) setUserInfo(mapOf("matchId" to matchId))
    }
    val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, repeats = false)
    val request = UNNotificationRequest.requestWithIdentifier(id, content, trigger)
    UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { error ->
        if (error != null) {
            NSLog("Failed to schedule device notification: %@", error.localizedDescription)
            return@addNotificationRequest
        }
        defaults.setObject(postedIds + id, forKey = POSTED_IDS_KEY)
    }
}

actual fun getPendingNotificationRoute(): UrjaRoute.MatchDetail? {
    val defaults = NSUserDefaults.standardUserDefaults
    val matchId = defaults.stringForKey(PENDING_MATCH_ID_KEY)
    defaults.removeObjectForKey(PENDING_MATCH_ID_KEY)
    return matchId?.let { UrjaRoute.MatchDetail(it) }
}

actual fun loadNotificationPrefs(): NotificationPrefs {
    val defaults = NSUserDefaults.standardUserDefaults
    fun readPreference(key: String): Boolean =
        if (defaults.objectForKey(key) == null) true else defaults.boolForKey(key)
    return NotificationPrefs(
        matchStarting = readPreference("urja_notification_match_starting"),
        resultsPosted = readPreference("urja_notification_results_posted"),
        liveStreams = readPreference("urja_notification_live_updates"),
        pointsAwarded = readPreference("urja_notification_points_awarded"),
    )
}

actual fun persistNotificationPrefs(prefs: NotificationPrefs) {
    val defaults = NSUserDefaults.standardUserDefaults
    defaults.setBool(prefs.matchStarting, "urja_notification_match_starting")
    defaults.setBool(prefs.resultsPosted, "urja_notification_results_posted")
    defaults.setBool(prefs.liveStreams, "urja_notification_live_updates")
    defaults.setBool(prefs.pointsAwarded, "urja_notification_points_awarded")
    defaults.synchronize()
}

actual fun getRemoteNotificationDeviceId(): String {
    val defaults = NSUserDefaults.standardUserDefaults
    val key = "urja_remote_notification_device_id"
    defaults.stringForKey(key)?.let { return it }
    return NSUUID().UUIDString.also { defaults.setObject(it, key) }
}

actual fun openNotificationSettings() {
    val settingsUrl = NSURL.URLWithString(UIApplicationOpenSettingsURLString)
        ?: throw IllegalStateException("Could not open notification settings URL.")
    if (!UIApplication.sharedApplication.openURL(settingsUrl)) {
        NSLog("Could not open app notification settings.")
    }
}
