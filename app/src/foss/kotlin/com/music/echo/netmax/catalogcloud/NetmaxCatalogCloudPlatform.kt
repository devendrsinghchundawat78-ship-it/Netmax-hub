package iad1tya.echo.music.netmax.catalogcloud

import android.content.Context
import iad1tya.echo.music.netmax.data.NetmaxMediaType

internal fun platformNetmaxCatalogCloudProviderImpl(context: Context): NetmaxCatalogCloudProvider = FossNetmaxCatalogCloud

private object FossNetmaxCatalogCloud : NetmaxCatalogCloudProvider {
    override val isAvailable = false
    private fun unavailable<T>() = Result.failure<T>(IllegalStateException("Cloud catalog requires the NETMAX Firebase GMS build."))
    override suspend fun loadSources(mediaType: NetmaxMediaType, mediaId: Long) = unavailable<NetmaxCatalogSources>()
    override suspend fun saveSources(mediaType: NetmaxMediaType, mediaId: Long, sources: NetmaxCatalogSources) = unavailable<Unit>()
}
