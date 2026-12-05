package com.khetantechnologies.urja.notifications

import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

private const val PENDING_MATCH_KEY = "urja_pending_notification_match_id"
private const val PERMISSION_REQUESTED_KEY = "urja_notification_permission_requested"
private const val PERMISSION_GRANTED_KEY = "urja_notification_permission_granted"
private const val DELIVERED_IN_APP_IDS_KEY = "urja_delivered_in_app_notification_ids"

actual fun getNotificationPermissionStatus(): NotificationPermissionStatus =
    when {
        !NSUserDefaults.standardUserDefaults.boolForKey(PERMISSION_REQUESTED_KEY) ->
            NotificationPermissionStatus.UNDETERMINED
        NSUserDefaults.standardUserDefaults.boolForKey(PERMISSION_GRANTED_KEY) ->
            NotificationPermissionStatus.GRANTED
        else -> NotificationPermissionStatus.DENIED
    }

private fun scheduleNotification(
    identifier: String,
    title: String,
    body: String,
    matchId: String?,
    onScheduled: (() -> Unit)? = null,
) {
    UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
        if (
            settings?.authorizationStatus == UNAuthorizationStatusAuthorized ||
            settings?.authorizationStatus == UNAuthorizationStatusProvisional
        ) {
            val content = UNMutableNotificationContent()
            content.setTitle(title)
            content.setBody(body)
            content.setSound(platform.UserNotifications.UNNotificationSound.defaultSound)
            if (matchId != null) content.setUserInfo(mapOf("matchId" to matchId))

            val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, repeats = false)
            val request = UNNotificationRequest.requestWithIdentifier(identifier, content, trigger)
            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { error ->
                if (error == null) onScheduled?.invoke()
            }
        }
    }
}

actual fun scheduleDemoMatchNotification(
    category: MatchNotificationCategory,
    matchId: String,
    title: String,
    body: String,
) {
    scheduleNotification("urja-$matchId-${category.name}", title, body, matchId)
}

actual fun scheduleInAppNotification(id: String, title: String, body: String) {
    val defaults = NSUserDefaults.standardUserDefaults
    val deliveredIds = defaults.arrayForKey(DELIVERED_IN_APP_IDS_KEY)
        ?.filterIsInstance<String>()
        ?.toSet()
        .orEmpty()
    if (id in deliveredIds) return

    scheduleNotification("urja-in-app-$id", title, body, null) {
        defaults.setObject((deliveredIds + id).toList(), DELIVERED_IN_APP_IDS_KEY)
    }
}

actual fun getPendingNotificationMatchId(): String? {
    val matchId = NSUserDefaults.standardUserDefaults.stringForKey(PENDING_MATCH_KEY)
    if (matchId != null) NSUserDefaults.standardUserDefaults.removeObjectForKey(PENDING_MATCH_KEY)
    return matchId
}
