package iad1tya.echo.music.netmax.push

import android.content.Context

data class NetmaxNotificationJob(
    val title: String,
    val body: String,
    val scheduledAtEpochMs: Long = System.currentTimeMillis(),
    val targetUserId: String? = null,
)

interface NetmaxPushProvider {
    val isAvailable: Boolean
    suspend fun registerDeviceToken(userId: String): Result<Unit>
    suspend fun queueNotification(job: NetmaxNotificationJob): Result<Unit>
}

object NetmaxPush {
    @Volatile private var provider: NetmaxPushProvider? = null
    fun provider(context: Context): NetmaxPushProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxPushProvider(context.applicationContext).also { provider = it }
    }
}

internal fun platformNetmaxPushProvider(context: Context): NetmaxPushProvider = platformNetmaxPushProviderImpl(context)
