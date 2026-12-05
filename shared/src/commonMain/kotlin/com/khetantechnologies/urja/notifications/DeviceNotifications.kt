package com.khetantechnologies.urja.notifications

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

expect fun getPendingNotificationMatchId(): String?
