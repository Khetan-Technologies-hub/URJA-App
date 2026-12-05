package com.khetantechnologies.urja.notifications

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter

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
