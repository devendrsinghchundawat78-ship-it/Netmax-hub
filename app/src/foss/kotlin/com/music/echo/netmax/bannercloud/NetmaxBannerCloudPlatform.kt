package iad1tya.echo.music.netmax.bannercloud

import android.content.Context
import android.net.Uri
import iad1tya.echo.music.netmax.data.NetmaxBanner

internal fun platformNetmaxBannerCloudProviderImpl(context: Context): NetmaxBannerCloudProvider = FossNetmaxBannerCloud

private object FossNetmaxBannerCloud : NetmaxBannerCloudProvider {
    override val isAvailable = false
    private fun unavailable<T>() = Result.failure<T>(IllegalStateException("Firebase banner sync requires the NETMAX GMS APK."))
    override suspend fun loadBanners() = unavailable<List<NetmaxBanner>>()
    override suspend fun upsertBanner(banner: NetmaxBanner) = unavailable<Unit>()
    override suspend fun deleteBanner(bannerId: String) = unavailable<Unit>()
    override suspend fun uploadBannerImage(source: Uri) = unavailable<String>()
}
