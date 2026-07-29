package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NetmaxWatchRecord(
    val media: NetmaxMedia,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val progress: Float get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** NETMAX-only viewing history. Echoora listening history and Room tables are never accessed. */
object NetmaxWatchHistoryStore {
    private val gson = Gson()
    private val records = MutableStateFlow<List<NetmaxWatchRecord>>(emptyList())
    @Volatile private var initialized = false
    private lateinit var appContext: Context
    private val type = object : TypeToken<List<NetmaxWatchRecord>>() {}.type

    fun observe(context: Context): StateFlow<List<NetmaxWatchRecord>> {
        initialize(context.applicationContext)
        return records
    }

    fun markStarted(context: Context, media: NetmaxMedia) {
        initialize(context.applicationContext)
        val previous = records.value.firstOrNull { it.media.id == media.id && it.media.mediaType == media.mediaType }
        replace(NetmaxWatchRecord(media = media, positionMs = previous?.positionMs ?: 0L, durationMs = previous?.durationMs ?: 0L))
    }

    fun updateProgress(context: Context, type: String, id: Long, positionMs: Long, durationMs: Long) {
        initialize(context.applicationContext)
        val current = records.value.firstOrNull { it.media.id == id && it.media.mediaType.name.equals(type, ignoreCase = true) } ?: return
        // Completed titles leave Continue Watching but remain available to a future Recently Viewed screen.
        replace(current.copy(positionMs = positionMs.coerceAtLeast(0L), durationMs = durationMs.coerceAtLeast(0L), updatedAt = System.currentTimeMillis()))
    }

    fun recordFor(context: Context, type: String, id: Long): NetmaxWatchRecord? {
        initialize(context.applicationContext)
        return records.value.firstOrNull { it.media.id == id && it.media.mediaType.name.equals(type, ignoreCase = true) }
    }

    fun replaceRemote(context: Context, remote: List<NetmaxWatchRecord>) {
        initialize(context.applicationContext)
        // On account restore, use the signed-in cloud profile exactly. This avoids
        // exposing a prior guest/account history to a different user on one device.
        records.value = remote.sortedByDescending { it.updatedAt }.take(30)
        persist()
    }

    private fun replace(record: NetmaxWatchRecord) {
        records.value = (listOf(record) + records.value.filterNot { it.media.id == record.media.id && it.media.mediaType == record.media.mediaType })
            .sortedByDescending { it.updatedAt }
            .take(30)
        persist()
    }

    private fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                appContext = context
                val raw = appContext.getSharedPreferences("netmax_watch_history", Context.MODE_PRIVATE).getString("records", "[]")
                records.value = runCatching { gson.fromJson<List<NetmaxWatchRecord>>(raw, type).orEmpty() }.getOrDefault(emptyList())
                initialized = true
            }
        }
    }

    private fun persist() {
        appContext.getSharedPreferences("netmax_watch_history", Context.MODE_PRIVATE)
            .edit().putString("records", gson.toJson(records.value)).apply()
    }
}
