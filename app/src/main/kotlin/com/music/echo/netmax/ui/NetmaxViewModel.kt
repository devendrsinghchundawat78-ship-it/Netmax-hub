package iad1tya.echo.music.netmax.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import iad1tya.echo.music.netmax.data.NetmaxHomePayload
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.TmdbRepository
import iad1tya.echo.music.netmax.data.NetmaxSearchFilters
import iad1tya.echo.music.netmax.data.NetmaxSearchHistoryStore
import iad1tya.echo.music.netmax.data.NetmaxWatchHistoryStore
import iad1tya.echo.music.netmax.auth.NetmaxAuth
import iad1tya.echo.music.netmax.cloud.NetmaxCloudSync
import iad1tya.echo.music.netmax.data.NetmaxBannerStore
import iad1tya.echo.music.netmax.bannercloud.NetmaxBannerCloud
import iad1tya.echo.music.netmax.push.NetmaxPush
import iad1tya.echo.music.netmax.telemetry.NetmaxTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class NetmaxHomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val content: NetmaxHomePayload? = null,
    val error: String? = null,
)

data class NetmaxSearchUiState(
    val query: String = "",
    val filters: NetmaxSearchFilters = NetmaxSearchFilters(),
    val loading: Boolean = false,
    val results: List<NetmaxMedia> = emptyList(),
    val error: String? = null,
)

class NetmaxViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TmdbRepository.instance
    private val library = NetmaxLibraryStore(application)
    private val searchHistory = NetmaxSearchHistoryStore
    private val auth = NetmaxAuth.provider(application)
    private val cloud = NetmaxCloudSync.provider(application)
    private val watchHistory = NetmaxWatchHistoryStore
    private val bannerCloud = NetmaxBannerCloud.provider(application)
    private val push = NetmaxPush.provider(application)
    private val telemetry = NetmaxTelemetry.provider(application)
    val banners = NetmaxBannerStore.observe(getApplication<Application>())
    private var searchJob: Job? = null
    val recentSearches = searchHistory.observe(getApplication<Application>())
    private val _trendingSearches = MutableStateFlow<List<String>>(emptyList())
    val trendingSearches: StateFlow<List<String>> = _trendingSearches.asStateFlow()

    private val _home = MutableStateFlow(NetmaxHomeUiState())
    val home: StateFlow<NetmaxHomeUiState> = _home.asStateFlow()

    private val _search = MutableStateFlow(NetmaxSearchUiState())
    val search: StateFlow<NetmaxSearchUiState> = _search.asStateFlow()

    private val _favorites = MutableStateFlow(library.readFavorites())
    val favorites: StateFlow<List<NetmaxMedia>> = _favorites.asStateFlow()

    init {
        refreshHome()
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { repository.trendingSearches() } }
                .onSuccess { _trendingSearches.value = it }
        }
        viewModelScope.launch {
            if (bannerCloud.isAvailable) {
                bannerCloud.loadBanners().onSuccess { remote -> NetmaxBannerStore.save(getApplication<Application>(), remote) }
            }
        }
        // Firebase session changes trigger NETMAX-only cloud restore. Echoora data
        // is not read, written, or migrated by this collector.
        viewModelScope.launch {
            auth.user.collect { user ->
                if (user != null && cloud.isAvailable) {
                    cloud.upsertProfile(user)
                    if (push.isAvailable) push.registerDeviceToken(user.uid)
                    cloud.loadFavorites(user.uid).onSuccess { remote ->
                        library.writeFavorites(remote)
                        _favorites.value = remote
                    }
                    cloud.loadWatchHistory(user.uid).onSuccess { remote ->
                        watchHistory.replaceRemote(getApplication<Application>(), remote)
                    }
                }
            }
        }
        viewModelScope.launch {
            watchHistory.observe(getApplication<Application>()).collect { records ->
                val user = auth.user.value
                if (user != null && cloud.isAvailable) {
                    records.forEach { record -> cloud.saveWatchRecord(user.uid, record) }
                }
            }
        }
    }

    fun refreshHome(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _home.value = _home.value.copy(loading = !isRefresh, refreshing = isRefresh, error = null)
            runCatching { withContext(Dispatchers.IO) { repository.home() } }
                .onSuccess { content -> _home.value = NetmaxHomeUiState(content = content) }
                .onFailure { error -> _home.value = NetmaxHomeUiState(error = error.message ?: "Could not load NETMAX catalogue.") }
        }
    }

    fun updateSearch(query: String, filters: NetmaxSearchFilters = _search.value.filters) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _search.value = NetmaxSearchUiState(query = query, filters = filters)
            return
        }
        _search.value = NetmaxSearchUiState(query = query, filters = filters, loading = true)
        searchJob = viewModelScope.launch {
            delay(320)
            runCatching { withContext(Dispatchers.IO) { repository.search(query, filters) } }
                .onSuccess { results ->
                    _search.value = NetmaxSearchUiState(query = query, filters = filters, results = results)
                    searchHistory.add(getApplication<Application>(), query)
                }
                .onFailure { error -> _search.value = NetmaxSearchUiState(query = query, filters = filters, error = error.message ?: "Search could not be completed.") }
        }
    }

    fun updateSearchFilters(filters: NetmaxSearchFilters) = updateSearch(_search.value.query, filters)
    fun clearSearchHistory() = searchHistory.clear(getApplication<Application>())

    fun toggleFavorite(media: NetmaxMedia) {
        val current = _favorites.value
        val exists = current.any { it.id == media.id && it.mediaType == media.mediaType }
        val updated = if (exists) current.filterNot { it.id == media.id && it.mediaType == media.mediaType } else listOf(media) + current
        library.writeFavorites(updated)
        _favorites.value = updated
        val user = auth.user.value
        telemetry.event(if (exists) "favorite_removed" else "favorite_saved", mapOf("media_type" to media.mediaType.name.lowercase(), "media_id" to media.id.toString()))
        if (user != null && cloud.isAvailable) {
            viewModelScope.launch { cloud.setFavorite(user.uid, media, !exists) }
        }
    }

    fun isFavorite(media: NetmaxMedia): Boolean = _favorites.value.any { it.id == media.id && it.mediaType == media.mediaType }
}

private class NetmaxLibraryStore(context: Context) {
    private val preferences = context.getSharedPreferences("netmax_library", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<NetmaxMedia>>() {}.type

    fun readFavorites(): List<NetmaxMedia> = runCatching {
        gson.fromJson<List<NetmaxMedia>>(preferences.getString("favorites", "[]"), type).orEmpty()
    }.getOrDefault(emptyList())

    fun writeFavorites(items: List<NetmaxMedia>) {
        preferences.edit().putString("favorites", gson.toJson(items)).apply()
    }
}
