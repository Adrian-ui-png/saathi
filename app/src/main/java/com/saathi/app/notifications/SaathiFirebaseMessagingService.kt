package com.saathi.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.saathi.app.authentication.FirebaseAuthRepository
import com.saathi.app.data.remote.FirebaseBackendClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SaathiFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val backend = FirebaseBackendClient(applicationContext)
        if (!backend.isConfigured) return
        serviceScope.launch {
            FirebaseAuthRepository(backend).syncFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"] ?: ""
        val channelId = data["channelId"] ?: when (type) {
            "EMERGENCY_ALERT" -> SaathiNotificationChannels.EMERGENCY_ALERTS
            "NEW_PAIRING_REQUEST" -> SaathiNotificationChannels.PAIRING_REQUESTS
            "PAIRING_APPROVED", "PAIRING_REJECTED" -> SaathiNotificationChannels.PAIRING_UPDATES
            else -> SaathiNotificationChannels.REMOTE_SETTINGS
        }

        val title = message.notification?.title ?: data["title"] ?: "Saathi"
        val body = message.notification?.body ?: data["body"] ?: ""
        if (body.isBlank()) return

        SaathiNotificationManager.showNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body,
            highPriority = type == "EMERGENCY_ALERT" || type == "NEW_PAIRING_REQUEST"
        )
    }
}
