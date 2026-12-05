package com.khetantechnologies.urja.notifications

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSLog
import platform.Foundation.NSUserDefaults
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
                            UNAuthorizationStatusProvisional -> NotificationPermissionStatus.GRANTED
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

actual fun getPendingNotificationMatchId(): String? {
    val defaults = NSUserDefaults.standardUserDefaults
    val matchId = defaults.stringForKey(PENDING_MATCH_ID_KEY)
    defaults.removeObjectForKey(PENDING_MATCH_ID_KEY)
    return matchId
}
