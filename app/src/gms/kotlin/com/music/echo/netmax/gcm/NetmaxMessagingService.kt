package iad1tya.echo.music.netmax.gcm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.RemoteMessage
import iad1tya.echo.music.R

/** GMS-only FCM entry point. No FCM token/private key is stored in source code. */
class NetmaxMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Store only against the currently authenticated Firebase user. Firestore
        // rules constrain this write to the owner document.
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance().collection("users").document(userId).set(
            mapOf("netmaxPushToken" to token, "netmaxPushUpdatedAt" to System.currentTimeMillis()),
            SetOptions.merge(),
        )
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "NETMAX"
        val body = message.notification?.body ?: message.data["body"] ?: "You have a new NETMAX update."
        val channelId = "netmax_updates"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channelId, "NETMAX updates", NotificationManager.IMPORTANCE_DEFAULT))
        }
        manager.notify(
            title.hashCode() xor body.hashCode(),
            NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_widget_play)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build(),
        )
    }
}
