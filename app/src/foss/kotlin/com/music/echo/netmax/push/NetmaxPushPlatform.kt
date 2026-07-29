package iad1tya.echo.music.netmax.push

import android.content.Context

internal fun platformNetmaxPushProviderImpl(context: Context): NetmaxPushProvider = FossNetmaxPush

private object FossNetmaxPush : NetmaxPushProvider {
    override val isAvailable = false
    private fun unavailable<T>() = Result.failure<T>(IllegalStateException("FCM push requires the Firebase-enabled GMS APK."))
    override suspend fun registerDeviceToken(userId: String) = unavailable<Unit>()
    override suspend fun queueNotification(job: NetmaxNotificationJob) = unavailable<Unit>()
}
