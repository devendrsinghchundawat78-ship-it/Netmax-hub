package iad1tya.echo.music.netmax.push

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

internal fun platformNetmaxPushProviderImpl(context: Context): NetmaxPushProvider = GmsNetmaxPush()

private class GmsNetmaxPush : NetmaxPushProvider {
    private val firestore = FirebaseFirestore.getInstance()
    override val isAvailable = true

    override suspend fun registerDeviceToken(userId: String): Result<Unit> = runCatching {
        val token = FirebaseMessaging.getInstance().token.await()
        firestore.collection("users").document(userId).set(
            mapOf("netmaxPushToken" to token, "netmaxPushUpdatedAt" to System.currentTimeMillis()),
            SetOptions.merge(),
        ).await()
    }

    override suspend fun queueNotification(job: NetmaxNotificationJob): Result<Unit> = runCatching {
        require(job.title.isNotBlank() && job.body.isNotBlank()) { "Notification title and message are required." }
        firestore.collection("netmaxNotificationJobs").add(
            mapOf(
                "title" to job.title.trim().take(100),
                "body" to job.body.trim().take(500),
                "scheduledAtEpochMs" to job.scheduledAtEpochMs,
                "targetUserId" to job.targetUserId,
                "status" to "queued",
                "createdAt" to System.currentTimeMillis(),
            ),
        ).await()
    }
}
