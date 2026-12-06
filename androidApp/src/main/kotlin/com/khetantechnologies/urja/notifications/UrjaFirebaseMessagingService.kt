package com.khetantechnologies.urja.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class UrjaFirebaseMessagingService : FirebaseMessagingService() {
    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        AndroidRemoteNotificationRegistration.syncToken(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        AndroidRemoteNotificationRegistration.showRemoteNotification(this, message)
    }
}
