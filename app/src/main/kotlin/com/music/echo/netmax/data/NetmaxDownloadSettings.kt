package iad1tya.echo.music.netmax.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NetmaxDownloadSettings(val wifiOnly: Boolean = false)

/** NETMAX-only download preference store; Echoora download preferences remain independent. */
object NetmaxDownloadSettingsStore {
    private val state = MutableStateFlow(NetmaxDownloadSettings())
    @Volatile private var initialized = false
    private lateinit var appContext: Context

    fun observe(context: Context): StateFlow<NetmaxDownloadSettings> {
        initialize(context.applicationContext)
        return state
    }

    fun update(context: Context, next: NetmaxDownloadSettings) {
        initialize(context.applicationContext)
        state.value = next
        appContext.getSharedPreferences("netmax_download_settings", Context.MODE_PRIVATE).edit().putBoolean("wifi_only", next.wifiOnly).apply()
    }

    fun current(context: Context): NetmaxDownloadSettings {
        initialize(context.applicationContext)
        return state.value
    }

    private fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                appContext = context
                val prefs = appContext.getSharedPreferences("netmax_download_settings", Context.MODE_PRIVATE)
                state.value = NetmaxDownloadSettings(wifiOnly = prefs.getBoolean("wifi_only", false))
                initialized = true
            }
        }
    }
}
