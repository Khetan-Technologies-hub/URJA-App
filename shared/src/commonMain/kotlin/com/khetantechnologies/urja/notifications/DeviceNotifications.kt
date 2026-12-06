package com.khetantechnologies.urja.notifications

import com.khetantechnologies.urja.model.NotificationPrefs
import com.khetantechnologies.urja.model.UrjaRoute

enum class NotificationPermissionStatus {
    GRANTED,
    DENIED,
    UNDETERMINED,
}

expect suspend fun getNotificationPermissionStatus(): NotificationPermissionStatus

expect suspend fun requestNotificationPermission(): NotificationPermissionStatus

expect fun getPendingNotificationRoute(): UrjaRoute.MatchDetail?

expect fun loadNotificationPrefs(): NotificationPrefs

expect fun persistNotificationPrefs(prefs: NotificationPrefs)

expect fun getRemoteNotificationDeviceId(): String

expect fun openNotificationSettings()
