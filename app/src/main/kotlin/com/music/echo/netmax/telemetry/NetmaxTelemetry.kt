package iad1tya.echo.music.netmax.telemetry

import android.content.Context

data class NetmaxMetricSnapshot(
    val totalUsers: Long = 0,
    val activeStreams: Long = 0,
    val downloadsQueued: Long = 0,
    val favoritesSaved: Long = 0,
    val playbackErrors: Long = 0,
)

interface NetmaxTelemetryProvider {
    val isAvailable: Boolean
    fun event(name: String, properties: Map<String, String> = emptyMap())
}

object NetmaxTelemetry {
    @Volatile private var provider: NetmaxTelemetryProvider? = null
    fun provider(context: Context): NetmaxTelemetryProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxTelemetryProvider(context.applicationContext).also { provider = it }
    }
}

internal fun platformNetmaxTelemetryProvider(context: Context): NetmaxTelemetryProvider = platformNetmaxTelemetryProviderImpl(context)
