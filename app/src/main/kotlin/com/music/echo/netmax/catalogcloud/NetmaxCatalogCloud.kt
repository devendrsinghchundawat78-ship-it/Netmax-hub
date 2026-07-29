package iad1tya.echo.music.netmax.catalogcloud

import android.content.Context
import iad1tya.echo.music.netmax.data.NetmaxDownloadServer
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxStreamServer

data class NetmaxCatalogSources(
    val streams: List<NetmaxStreamServer> = emptyList(),
    val downloads: List<NetmaxDownloadServer> = emptyList(),
)

interface NetmaxCatalogCloudProvider {
    val isAvailable: Boolean
    suspend fun loadSources(mediaType: NetmaxMediaType, mediaId: Long): Result<NetmaxCatalogSources>
    suspend fun saveSources(mediaType: NetmaxMediaType, mediaId: Long, sources: NetmaxCatalogSources): Result<Unit>
}

object NetmaxCatalogCloud {
    @Volatile private var provider: NetmaxCatalogCloudProvider? = null
    fun provider(context: Context): NetmaxCatalogCloudProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxCatalogCloudProvider(context.applicationContext).also { provider = it }
    }
}

internal fun platformNetmaxCatalogCloudProvider(context: Context): NetmaxCatalogCloudProvider = platformNetmaxCatalogCloudProviderImpl(context)
