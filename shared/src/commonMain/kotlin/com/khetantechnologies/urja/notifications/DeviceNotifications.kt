package com.khetantechnologies.urja.notifications

import com.khetantechnologies.urja.model.NotificationPrefs
import com.khetantechnologies.urja.model.UrjaRoute
import com.khetantechnologies.urja.model.isEnabled
import com.khetantechnologies.urja.ui.content.FestShowcase

enum class NotificationPermissionStatus {
    GRANTED,
    DENIED,
    UNDETERMINED,
}

expect suspend fun getNotificationPermissionStatus(): NotificationPermissionStatus

expect suspend fun requestNotificationPermission(): NotificationPermissionStatus

expect fun scheduleDeviceNotification(
    id: String,
    title: String,
    body: String,
    matchId: String?,
)

expect fun getPendingNotificationRoute(): UrjaRoute.MatchDetail?

expect fun loadNotificationPrefs(): NotificationPrefs

expect fun persistNotificationPrefs(prefs: NotificationPrefs)

expect fun getRemoteNotificationDeviceId(): String

expect fun openNotificationSettings()

fun enabledSampleNotifications(prefs: NotificationPrefs) =
    FestShowcase.notifications.filter { prefs.isEnabled(it.category) }

fun scheduleSampleInboxNotifications(prefs: NotificationPrefs) {
    enabledSampleNotifications(prefs).forEach { notification ->
        scheduleDeviceNotification(
            id = notification.id,
            title = "SAMPLE: ${notification.label}",
            body = notification.body,
            matchId = notification.matchId,
        )
    }
}
