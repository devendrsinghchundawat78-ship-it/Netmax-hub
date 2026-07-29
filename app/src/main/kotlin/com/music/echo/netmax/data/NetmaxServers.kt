package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

enum class NetmaxPlaybackMode { NATIVE, WEBVIEW }

data class NetmaxStreamServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val streamUrl: String,
    val playbackMode: NetmaxPlaybackMode,
    val quality: String,
    val language: String,
    val fileSize: String = "—",
    val sourceName: String,
    val priority: Int = 0,
    val enabled: Boolean = true,
    val nextEpisodeTitle: String? = null,
    val nextEpisodeUrl: String? = null,
)

data class NetmaxDownloadServer(
    val id: String = UUID.randomUUID().toString(),
    val quality: String,
    val fileSize: String,
    val downloadUrl: String,
    val mirrorName: String,
    val priority: Int = 0,
    val enabled: Boolean = true,
)

/**
 * A NETMAX-only local catalog cache. It does not read or mutate Echoora's Room
 * database, downloads, music history, or player data. Firebase sync is added
 * by the protected admin/backend phase.
 */
class NetmaxServerStore(context: Context) {
    private val preferences = context.getSharedPreferences("netmax_servers", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val streamsType = object : TypeToken<List<NetmaxStreamServer>>() {}.type
    private val downloadsType = object : TypeToken<List<NetmaxDownloadServer>>() {}.type

    fun allStreams(mediaType: NetmaxMediaType, mediaId: Long): List<NetmaxStreamServer> = read<NetmaxStreamServer>(streamKey(mediaType, mediaId), streamsType)
        .sortedWith(compareByDescending<NetmaxStreamServer> { it.priority }.thenBy { it.name.lowercase() })

    fun streams(mediaType: NetmaxMediaType, mediaId: Long): List<NetmaxStreamServer> = allStreams(mediaType, mediaId).filter { it.enabled }

    fun allDownloads(mediaType: NetmaxMediaType, mediaId: Long): List<NetmaxDownloadServer> = read<NetmaxDownloadServer>(downloadKey(mediaType, mediaId), downloadsType)
        .sortedWith(compareByDescending<NetmaxDownloadServer> { it.priority }.thenBy { it.quality })

    fun downloads(mediaType: NetmaxMediaType, mediaId: Long): List<NetmaxDownloadServer> = allDownloads(mediaType, mediaId).filter { it.enabled }

    fun saveStreams(mediaType: NetmaxMediaType, mediaId: Long, servers: List<NetmaxStreamServer>) {
        preferences.edit().putString(streamKey(mediaType, mediaId), gson.toJson(servers)).apply()
    }

    fun saveDownloads(mediaType: NetmaxMediaType, mediaId: Long, servers: List<NetmaxDownloadServer>) {
        preferences.edit().putString(downloadKey(mediaType, mediaId), gson.toJson(servers)).apply()
    }

    private fun <T> read(key: String, type: java.lang.reflect.Type): List<T> = runCatching {
        gson.fromJson<List<T>>(preferences.getString(key, "[]"), type).orEmpty()
    }.getOrDefault(emptyList())

    private fun streamKey(type: NetmaxMediaType, id: Long) = "streams_${type.name.lowercase()}_$id"
    private fun downloadKey(type: NetmaxMediaType, id: Long) = "downloads_${type.name.lowercase()}_$id"
}
