package iad1tya.echo.music.netmax.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import iad1tya.echo.music.R
import iad1tya.echo.music.netmax.download.NetmaxDownloadService
import iad1tya.echo.music.netmax.telemetry.NetmaxTelemetry
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

enum class NetmaxDownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

data class NetmaxDownloadRecord(
    val id: String = UUID.randomUUID().toString(),
    val mediaId: Long,
    val mediaType: NetmaxMediaType,
    val title: String,
    val posterPath: String? = null,
    val quality: String,
    val fileSizeLabel: String,
    val sourceName: String,
    val downloadUrl: String,
    val localPath: String? = null,
    val status: NetmaxDownloadStatus = NetmaxDownloadStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val bytesPerSecond: Long = 0L,
    val error: String? = null,
    val retryCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * NETMAX-only downloader. Downloads start only for administrator-provided HTTP(S)
 * URLs. Echoora's music download manager, media cache, and database are never used.
 *
 * Pause/resume uses HTTP Range when the approved server supports it. For long
 * production transfers this controller should be promoted to a foreground service;
 * it remains intentionally isolated from the Echoora playback service.
 */
object NetmaxDownloadManager {
    private const val notificationChannel = "netmax_downloads"
    private const val MAX_AUTO_RETRIES = 3
    private const val RETRY_BASE_DELAY_MS = 5_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(true).build()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val state = MutableStateFlow<List<NetmaxDownloadRecord>>(emptyList())
    private var store: NetmaxDownloadStore? = null

    fun observe(context: Context): StateFlow<List<NetmaxDownloadRecord>> {
        ensureStore(context.applicationContext)
        val pending = state.value.filter { it.status == NetmaxDownloadStatus.QUEUED || it.status == NetmaxDownloadStatus.DOWNLOADING }
        if (pending.isNotEmpty() && pending.none { jobs[it.id]?.isActive == true }) {
            NetmaxDownloadService.start(context.applicationContext)
            pending.forEach { start(context.applicationContext, it.id) }
        }
        return state
    }

    fun completedStorageBytes(context: Context): Long {
        ensureStore(context.applicationContext)
        return state.value.filter { it.status == NetmaxDownloadStatus.COMPLETED }.sumOf { record ->
            record.localPath?.let { path -> File(path).let { file -> if (file.exists()) file.length() else 0L } } ?: 0L
        }
    }

    fun clearCompleted(context: Context) {
        ensureStore(context.applicationContext)
        state.value.filter { it.status == NetmaxDownloadStatus.COMPLETED }.forEach { it.localPath?.let { path -> File(path).delete() } }
        state.value = state.value.filterNot { it.status == NetmaxDownloadStatus.COMPLETED }
        persist()
    }

    fun clearAll(context: Context) {
        ensureStore(context.applicationContext)
        state.value.forEach { record -> jobs.remove(record.id)?.cancel(); record.localPath?.let { path -> File(path).delete() } }
        state.value = emptyList()
        persist()
    }

    fun restore(context: Context) {
        ensureStore(context.applicationContext)
        state.value.filter { it.status == NetmaxDownloadStatus.QUEUED || it.status == NetmaxDownloadStatus.DOWNLOADING }
            .forEach { start(context.applicationContext, it.id) }
    }

    fun enqueue(context: Context, mediaId: Long, mediaType: NetmaxMediaType, title: String, posterPath: String?, server: NetmaxDownloadServer) {
        require(server.downloadUrl.startsWith("https://") || server.downloadUrl.startsWith("http://")) { "Only HTTP(S) download URLs are supported." }
        ensureStore(context.applicationContext)
        if (NetmaxDownloadSettingsStore.current(context.applicationContext).wifiOnly && !isOnWifi(context.applicationContext)) {
            throw IllegalStateException("Wi‑Fi-only downloads are enabled. Connect to Wi‑Fi before downloading.")
        }
        val existing = state.value.firstOrNull {
            it.mediaId == mediaId && it.mediaType == mediaType && it.quality == server.quality && it.downloadUrl == server.downloadUrl && it.status != NetmaxDownloadStatus.FAILED
        }
        if (existing != null) {
            if (existing.status == NetmaxDownloadStatus.PAUSED || existing.status == NetmaxDownloadStatus.FAILED) resume(context, existing.id)
            return
        }
        val recordId = UUID.randomUUID().toString()
        val record = NetmaxDownloadRecord(
            id = recordId,
            mediaId = mediaId,
            mediaType = mediaType,
            title = title,
            posterPath = posterPath,
            quality = server.quality,
            fileSizeLabel = server.fileSize,
            sourceName = server.mirrorName,
            downloadUrl = server.downloadUrl,
            localPath = targetFile(context.applicationContext, mediaType, mediaId, server.quality, recordId, server.downloadUrl).absolutePath,
        )
        replace(record)
        NetmaxTelemetry.provider(context.applicationContext).event("download_queued", mapOf("media_type" to mediaType.name.lowercase(), "media_id" to mediaId.toString(), "quality" to server.quality))
        NetmaxDownloadService.start(context.applicationContext)
        start(context.applicationContext, record.id)
    }

    fun pause(context: Context, id: String) {
        ensureStore(context.applicationContext)
        update(id) { it.copy(status = NetmaxDownloadStatus.PAUSED, bytesPerSecond = 0L, updatedAt = System.currentTimeMillis()) }
        jobs.remove(id)?.cancel()
    }

    fun resume(context: Context, id: String) {
        ensureStore(context.applicationContext)
        NetmaxDownloadService.start(context.applicationContext)
        start(context.applicationContext, id)
    }

    fun retry(context: Context, id: String) {
        ensureStore(context.applicationContext)
        update(id) { it.copy(status = NetmaxDownloadStatus.QUEUED, error = null, bytesPerSecond = 0L, retryCount = 0, updatedAt = System.currentTimeMillis()) }
        NetmaxDownloadService.start(context.applicationContext)
        start(context.applicationContext, id)
    }

    fun cancel(context: Context, id: String) {
        ensureStore(context.applicationContext)
        jobs.remove(id)?.cancel()
        state.value.firstOrNull { it.id == id }?.localPath?.let { File(it).delete() }
        state.value = state.value.filterNot { it.id == id }
        persist()
    }

    private fun start(context: Context, id: String) {
        if (jobs[id]?.isActive == true) return
        val current = state.value.firstOrNull { it.id == id } ?: return
        if (current.status == NetmaxDownloadStatus.COMPLETED) return
        jobs[id] = scope.launch {
            update(id) { it.copy(status = NetmaxDownloadStatus.DOWNLOADING, error = null, updatedAt = System.currentTimeMillis()) }
            try {
                val result = download(context, state.value.firstOrNull { it.id == id } ?: return@launch)
                update(id) {
                    it.copy(
                        status = NetmaxDownloadStatus.COMPLETED,
                        localPath = result.third,
                        downloadedBytes = result.first,
                        totalBytes = result.second,
                        bytesPerSecond = 0L,
                        updatedAt = System.currentTimeMillis(),
                    )
                }
                notifyCompleted(context, state.value.firstOrNull { it.id == id } ?: return@launch)
            } catch (_: CancellationException) {
                // pause/cancel already wrote the correct terminal state.
            } catch (error: Throwable) {
                val current = state.value.firstOrNull { it.id == id }
                val canRetry = current != null && current.retryCount < MAX_AUTO_RETRIES && !isPermanentFailure(error)
                if (canRetry) {
                    val nextRetry = (current?.retryCount ?: 0) + 1
                    update(id) { it.copy(status = NetmaxDownloadStatus.QUEUED, bytesPerSecond = 0L, retryCount = nextRetry, error = "Network retry $nextRetry/$MAX_AUTO_RETRIES pending.", updatedAt = System.currentTimeMillis()) }
                    scope.launch {
                        kotlinx.coroutines.delay(RETRY_BASE_DELAY_MS * nextRetry)
                        start(context.applicationContext, id)
                    }
                } else {
                    update(id) { it.copy(status = NetmaxDownloadStatus.FAILED, bytesPerSecond = 0L, error = error.message ?: "Download failed.", updatedAt = System.currentTimeMillis()) }
                }
            } finally {
                jobs.remove(id)
            }
        }
    }

    private fun download(context: Context, record: NetmaxDownloadRecord): Triple<Long, Long, String> {
        val destination = record.localPath?.let(::File)
            ?: targetFile(context, record.mediaType, record.mediaId, record.quality, record.id, record.downloadUrl)
        val existingBytes = if (destination.exists()) destination.length() else 0L
        val request = Request.Builder().url(record.downloadUrl).apply { if (existingBytes > 0L) header("Range", "bytes=$existingBytes-") }.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Server returned HTTP ${response.code}")
            val append = existingBytes > 0L && response.code == 206
            val startBytes = if (append) existingBytes else 0L
            val total = response.body.contentLength().takeIf { it > 0L }?.plus(startBytes) ?: -1L
            FileOutputStream(destination, append).use { output ->
                response.body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = startBytes
                    var bytesRead: Int
                    var lastSampleBytes = written
                    var lastSampleAt = System.currentTimeMillis()
                    while (input.read(buffer).also { bytesRead = it } >= 0) {
                        output.write(buffer, 0, bytesRead)
                        written += bytesRead
                        val now = System.currentTimeMillis()
                        if (now - lastSampleAt >= 350L) {
                            val speed = ((written - lastSampleBytes) * 1000L / max(1L, now - lastSampleAt))
                            update(record.id) { it.copy(localPath = destination.absolutePath, downloadedBytes = written, totalBytes = total, bytesPerSecond = speed, updatedAt = now) }
                            lastSampleBytes = written
                            lastSampleAt = now
                        }
                    }
                    output.fd.sync()
                    return Triple(written, total, destination.absolutePath)
                }
            }
        }
    }

    private fun isPermanentFailure(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        return message.contains("HTTP 401") || message.contains("HTTP 403") || message.contains("HTTP 404")
    }

    private fun targetFile(
        context: Context,
        mediaType: NetmaxMediaType,
        mediaId: Long,
        quality: String,
        recordId: String,
        sourceUrl: String,
    ): File {
        val directory = File(context.getExternalFilesDir(null), "netmax-downloads").apply { mkdirs() }
        val extension = sourceUrl.substringBefore('?').substringAfterLast('.', "mp4").takeIf { it.length in 2..5 } ?: "mp4"
        val safeQuality = quality.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(directory, "${mediaType.name.lowercase()}-$mediaId-$safeQuality-$recordId.$extension")
    }

    private fun isOnWifi(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        return manager.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    private fun ensureStore(context: Context) {
        if (store == null) synchronized(this) {
            if (store == null) {
                store = NetmaxDownloadStore(context)
                state.value = store?.read().orEmpty()
            }
        }
    }

    private fun replace(record: NetmaxDownloadRecord) {
        state.value = listOf(record) + state.value.filterNot { it.id == record.id }
        persist()
    }

    private fun update(id: String, change: (NetmaxDownloadRecord) -> NetmaxDownloadRecord) {
        state.value = state.value.map { if (it.id == id) change(it) else it }
        persist()
    }

    private fun persist() = store?.write(state.value)

    private fun notifyCompleted(context: Context, record: NetmaxDownloadRecord) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(notificationChannel, "NETMAX downloads", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val notification = NotificationCompat.Builder(context, notificationChannel)
            .setSmallIcon(R.drawable.ic_widget_play)
            .setContentTitle("NETMAX download complete")
            .setContentText("${record.title} (${record.quality}) is ready offline.")
            .setAutoCancel(true)
            .build()
        manager.notify(record.id.hashCode(), notification)
    }
}

private class NetmaxDownloadStore(context: Context) {
    private val preferences = context.getSharedPreferences("netmax_downloads", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<NetmaxDownloadRecord>>() {}.type
    fun read(): List<NetmaxDownloadRecord> = runCatching { gson.fromJson<List<NetmaxDownloadRecord>>(preferences.getString("records", "[]"), type).orEmpty() }.getOrDefault(emptyList())
    fun write(records: List<NetmaxDownloadRecord>) { preferences.edit().putString("records", gson.toJson(records)).apply() }
}
