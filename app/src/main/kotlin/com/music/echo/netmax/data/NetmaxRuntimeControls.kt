package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Device cache for NETMAX controls. Production values are supplied by the
 * protected Firebase Function/remote endpoint; this cache keeps the latest
 * safe state available when the device is offline.
 */
data class NetmaxRuntimeControls(
    val maintenance: Boolean = false,
    val maintenanceMessage: String = "NETMAX is receiving an upgrade. Please check back shortly.",
    val forceUpdate: Boolean = false,
    val minimumVersionCode: Int = 0,
    val updateUrl: String = "",
    val streamingEnabled: Boolean = true,
    val downloadsEnabled: Boolean = true,
    val registrationEnabled: Boolean = true,
    val adsEnabled: Boolean = false,
    val autoPlay: Boolean = true,
    val autoResume: Boolean = true,
    val announcementEnabled: Boolean = false,
    val announcementTitle: String = "",
    val announcementBody: String = "",
)

object NetmaxRuntimeControlsStore {
    private val state = MutableStateFlow(NetmaxRuntimeControls())
    @Volatile private var initialized = false
    private lateinit var appContext: Context
    private val gson = Gson()

    fun observe(context: Context): StateFlow<NetmaxRuntimeControls> {
        initialize(context.applicationContext)
        return state
    }

    fun current(context: Context): NetmaxRuntimeControls {
        initialize(context.applicationContext)
        return state.value
    }

    fun update(context: Context, transform: (NetmaxRuntimeControls) -> NetmaxRuntimeControls) {
        initialize(context.applicationContext)
        state.value = transform(state.value)
        persist()
    }

    fun replaceRemote(context: Context, controls: NetmaxRuntimeControls) {
        initialize(context.applicationContext)
        state.value = controls
        persist()
    }

    private fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                appContext = context
                val raw = appContext.getSharedPreferences("netmax_runtime_controls", Context.MODE_PRIVATE).getString("controls", null)
                state.value = runCatching { gson.fromJson(raw, NetmaxRuntimeControls::class.java) ?: NetmaxRuntimeControls() }.getOrDefault(NetmaxRuntimeControls())
                initialized = true
            }
        }
    }

    private fun persist() {
        appContext.getSharedPreferences("netmax_runtime_controls", Context.MODE_PRIVATE)
            .edit().putString("controls", gson.toJson(state.value)).apply()
    }
}
