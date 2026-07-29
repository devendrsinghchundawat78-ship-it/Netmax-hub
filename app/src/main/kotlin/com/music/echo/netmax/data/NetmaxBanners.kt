package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NetmaxBanner(
    val id: String = UUID.randomUUID().toString(),
    val media: NetmaxMedia,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val startsAtEpochMs: Long? = null,
    val endsAtEpochMs: Long? = null,
    val imageOverrideUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun isActive(now: Long = System.currentTimeMillis()): Boolean = enabled &&
        (startsAtEpochMs == null || startsAtEpochMs <= now) &&
        (endsAtEpochMs == null || endsAtEpochMs >= now)
}

/** NETMAX-only banner cache. Echoora artwork, playlists and music UI are untouched. */
object NetmaxBannerStore {
    private val gson = Gson()
    private val state = MutableStateFlow<List<NetmaxBanner>>(emptyList())
    private val type = object : TypeToken<List<NetmaxBanner>>() {}.type
    @Volatile private var initialized = false
    private lateinit var appContext: Context

    fun observe(context: Context): StateFlow<List<NetmaxBanner>> {
        initialize(context.applicationContext)
        return state
    }

    fun save(context: Context, banners: List<NetmaxBanner>) {
        initialize(context.applicationContext)
        state.value = banners.sortedWith(compareByDescending<NetmaxBanner> { it.priority }.thenByDescending { it.updatedAt })
        persist()
    }

    fun active(context: Context): List<NetmaxBanner> {
        initialize(context.applicationContext)
        return state.value.filter { it.isActive() }.sortedWith(compareByDescending<NetmaxBanner> { it.priority }.thenByDescending { it.updatedAt })
    }

    private fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                appContext = context
                val raw = appContext.getSharedPreferences("netmax_banners", Context.MODE_PRIVATE).getString("banners", "[]")
                state.value = runCatching { gson.fromJson<List<NetmaxBanner>>(raw, type).orEmpty() }.getOrDefault(emptyList())
                initialized = true
            }
        }
    }

    private fun persist() {
        appContext.getSharedPreferences("netmax_banners", Context.MODE_PRIVATE).edit().putString("banners", gson.toJson(state.value)).apply()
    }
}
