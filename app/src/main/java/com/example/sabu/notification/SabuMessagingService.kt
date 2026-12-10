package com.example.sabu.notification

import com.example.sabu.R
import com.example.sabu.SabuApplication
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Penerima push FCM.
 * - App di background + pesan punya `notification`: Android menampilkannya sendiri (channel "general",
 *   lihat meta-data di AndroidManifest); fungsi di bawah tidak dipanggil.
 * - App terbuka, atau pesan hanya berisi `data`: [onMessageReceived] dipanggil dan notifikasi dibuat di sini.
 */
class SabuMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        (application as SabuApplication).container.pushTokenSync?.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: getString(R.string.app_name)
        val body = message.notification?.body ?: message.data["body"] ?: return
        SabuNotifications.show(
            this,
            id = (message.messageId ?: "${System.currentTimeMillis()}").hashCode(),
            channelId = SabuNotifications.CHANNEL_GENERAL,
            title = title,
            body = body,
        )
    }
}
