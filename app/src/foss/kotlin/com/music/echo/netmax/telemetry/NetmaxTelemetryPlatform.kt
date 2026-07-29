package iad1tya.echo.music.netmax.telemetry

import android.content.Context

internal fun platformNetmaxTelemetryProviderImpl(context: Context): NetmaxTelemetryProvider = FossNetmaxTelemetry
private object FossNetmaxTelemetry : NetmaxTelemetryProvider {
    override val isAvailable = false
    override fun event(name: String, properties: Map<String, String>) = Unit
}
