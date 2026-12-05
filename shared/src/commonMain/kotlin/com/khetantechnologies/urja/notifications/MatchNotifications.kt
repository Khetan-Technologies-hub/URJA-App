package com.khetantechnologies.urja.notifications

enum class NotificationPermissionStatus {
    GRANTED,
    DENIED,
    UNDETERMINED,
}

enum class MatchNotificationCategory {
    MATCH_START,
    LIVE_UPDATE,
    FINAL_RESULT,
}

expect fun getNotificationPermissionStatus(): NotificationPermissionStatus

expect suspend fun requestNotificationPermission(): NotificationPermissionStatus

expect fun openNotificationSettings()

expect fun scheduleDemoMatchNotification(
    category: MatchNotificationCategory,
    matchId: String,
    title: String,
    body: String,
)

expect fun getPendingNotificationMatchId(): String?
