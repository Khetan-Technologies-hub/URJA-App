package com.khetantechnologies.urja.notifications

import com.khetantechnologies.urja.model.NotificationPrefs

enum class NotificationPermissionStatus {
    GRANTED,
    DENIED,
    UNDETERMINED,
}

expect suspend fun getNotificationPermissionStatus(): NotificationPermissionStatus

expect suspend fun requestNotificationPermission(): NotificationPermissionStatus

expect fun loadNotificationPrefs(): NotificationPrefs

expect fun persistNotificationPrefs(prefs: NotificationPrefs)

expect fun getRemoteNotificationDeviceId(): String

expect fun openNotificationSettings()
