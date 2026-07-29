package iad1tya.echo.music.netmax.cloud

import android.content.Context
import iad1tya.echo.music.netmax.auth.NetmaxAuthUser
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.NetmaxWatchRecord

internal fun platformNetmaxCloudSyncProviderImpl(context: Context): NetmaxCloudSyncProvider = FossNetmaxCloudSync

private object FossNetmaxCloudSync : NetmaxCloudSyncProvider {
    override val isAvailable = false
    private fun unavailable<T>() = Result.failure<T>(IllegalStateException("NETMAX cloud sync requires the Firebase-enabled GMS APK."))
    override suspend fun upsertProfile(user: NetmaxAuthUser) = unavailable<Unit>()
    override suspend fun loadFavorites(uid: String) = unavailable<List<NetmaxMedia>>()
    override suspend fun setFavorite(uid: String, media: NetmaxMedia, enabled: Boolean) = unavailable<Unit>()
    override suspend fun loadWatchHistory(uid: String) = unavailable<List<NetmaxWatchRecord>>()
    override suspend fun saveWatchRecord(uid: String, record: NetmaxWatchRecord) = unavailable<Unit>()
}
