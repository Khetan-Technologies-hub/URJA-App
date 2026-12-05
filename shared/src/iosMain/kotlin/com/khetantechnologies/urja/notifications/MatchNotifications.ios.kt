package com.khetantechnologies.urja.notifications

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNAuthorizationStatusAuthorized

private const val PENDING_MATCH_KEY = "urja_pending_notification_match_id"

actual fun getNotificationPermissionStatus(): NotificationPermissionStatus =
    NotificationPermissionStatus.UNDETERMINED

actual suspend fun requestNotificationPermission(): NotificationPermissionStatus =
    suspendCoroutine { continuation ->
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { granted, _ ->
            continuation.resume(
                if (granted) NotificationPermissionStatus.GRANTED
                else NotificationPermissionStatus.DENIED,
            )
        }
    }

actual fun scheduleDemoMatchNotification(
    category: MatchNotificationCategory,
    matchId: String,
    title: String,
    body: String,
) {
    UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
        if (settings?.authorizationStatus == UNAuthorizationStatusAuthorized) {
            val content = UNMutableNotificationContent()
            content.setTitle(title)
            content.setBody(body)
            content.setSound(platform.UserNotifications.UNNotificationSound.defaultSound)
            content.setUserInfo(mapOf("matchId" to matchId))

            val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, repeats = false)
            val request = UNNotificationRequest.requestWithIdentifier(
                "urja-${matchId}-${category.name}",
                content,
                trigger,
            )
            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) {}
        }
    }
}

actual fun getPendingNotificationMatchId(): String? {
    val matchId = NSUserDefaults.standardUserDefaults.stringForKey(PENDING_MATCH_KEY)
    if (matchId != null) {
        NSUserDefaults.standardUserDefaults.removeObjectForKey(PENDING_MATCH_KEY)
    }
    return matchId
}
