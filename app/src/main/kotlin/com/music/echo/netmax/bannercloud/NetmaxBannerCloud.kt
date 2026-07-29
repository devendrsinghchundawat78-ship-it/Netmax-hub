package iad1tya.echo.music.netmax.bannercloud

import android.content.Context
import android.net.Uri
import iad1tya.echo.music.netmax.data.NetmaxBanner
import kotlinx.coroutines.flow.StateFlow

interface NetmaxBannerCloudProvider {
    val isAvailable: Boolean
    suspend fun loadBanners(): Result<List<NetmaxBanner>>
    suspend fun upsertBanner(banner: NetmaxBanner): Result<Unit>
    suspend fun deleteBanner(bannerId: String): Result<Unit>
    suspend fun uploadBannerImage(source: Uri): Result<String>
}

object NetmaxBannerCloud {
    @Volatile private var provider: NetmaxBannerCloudProvider? = null
    fun provider(context: Context): NetmaxBannerCloudProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxBannerCloudProvider(context.applicationContext).also { provider = it }
    }
}

internal fun platformNetmaxBannerCloudProvider(context: Context): NetmaxBannerCloudProvider = platformNetmaxBannerCloudProviderImpl(context)
