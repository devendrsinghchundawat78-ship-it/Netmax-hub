package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NetmaxSearchFilters(
    val type: NetmaxSearchType = NetmaxSearchType.ALL,
    val genreId: Int? = null,
    val year: String? = null,
    val language: String? = null,
    val includeAdult: Boolean = false,
)
enum class NetmaxSearchType { ALL, MOVIE, TV }

/** Separate search memory; Echoora's YouTube/music search history is not read or changed. */
object NetmaxSearchHistoryStore {
    private val gson = Gson()
    private val history = MutableStateFlow<List<String>>(emptyList())
    private val type = object : TypeToken<List<String>>() {}.type
    @Volatile private var initialized = false
    private lateinit var appContext: Context

    fun observe(context: Context): StateFlow<List<String>> {
        initialize(context.applicationContext)
        return history
    }

    fun add(context: Context, value: String) {
        initialize(context.applicationContext)
        val query = value.trim()
        if (query.isBlank()) return
        history.value = (listOf(query) + history.value.filterNot { it.equals(query, ignoreCase = true) }).take(10)
        persist()
    }

    fun clear(context: Context) {
        initialize(context.applicationContext)
        history.value = emptyList()
        persist()
    }

    private fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                appContext = context
                val raw = appContext.getSharedPreferences("netmax_search_history", Context.MODE_PRIVATE).getString("history", "[]")
                history.value = runCatching { gson.fromJson<List<String>>(raw, type).orEmpty() }.getOrDefault(emptyList())
                initialized = true
            }
        }
    }

    private fun persist() {
        appContext.getSharedPreferences("netmax_search_history", Context.MODE_PRIVATE)
            .edit().putString("history", gson.toJson(history.value)).apply()
    }
}
