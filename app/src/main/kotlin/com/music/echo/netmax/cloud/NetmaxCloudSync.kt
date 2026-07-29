package iad1tya.echo.music.netmax.cloud

import android.content.Context
import iad1tya.echo.music.netmax.auth.NetmaxAuthUser
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.NetmaxWatchRecord

interface NetmaxCloudSyncProvider {
    val isAvailable: Boolean
    suspend fun upsertProfile(user: NetmaxAuthUser): Result<Unit>
    suspend fun loadFavorites(uid: String): Result<List<NetmaxMedia>>
    suspend fun setFavorite(uid: String, media: NetmaxMedia, enabled: Boolean): Result<Unit>
    suspend fun loadWatchHistory(uid: String): Result<List<NetmaxWatchRecord>>
    suspend fun saveWatchRecord(uid: String, record: NetmaxWatchRecord): Result<Unit>
}

object NetmaxCloudSync {
    @Volatile private var provider: NetmaxCloudSyncProvider? = null
    fun provider(context: Context): NetmaxCloudSyncProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxCloudSyncProvider(context.applicationContext).also { provider = it }
    }
}

// Source-set implementation: Firebase Firestore in GMS, no-op in FOSS.
internal fun platformNetmaxCloudSyncProvider(context: Context): NetmaxCloudSyncProvider = platformNetmaxCloudSyncProviderImpl(context)
