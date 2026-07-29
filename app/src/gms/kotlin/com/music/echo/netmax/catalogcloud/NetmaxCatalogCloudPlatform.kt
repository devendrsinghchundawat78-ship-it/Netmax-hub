package iad1tya.echo.music.netmax.catalogcloud

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import iad1tya.echo.music.netmax.data.NetmaxDownloadServer
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxPlaybackMode
import iad1tya.echo.music.netmax.data.NetmaxStreamServer
import kotlinx.coroutines.tasks.await

internal fun platformNetmaxCatalogCloudProviderImpl(context: Context): NetmaxCatalogCloudProvider = GmsNetmaxCatalogCloud()

/** GMS Firestore provider. Writes are enforced by the admin custom claim in rules. */
private class GmsNetmaxCatalogCloud : NetmaxCatalogCloudProvider {
    private val firestore = FirebaseFirestore.getInstance()
    override val isAvailable = true

    override suspend fun loadSources(mediaType: NetmaxMediaType, mediaId: Long): Result<NetmaxCatalogSources> = runCatching {
        val data = firestore.collection("netmaxCatalog").document(key(mediaType, mediaId)).get().await().data.orEmpty()
        NetmaxCatalogSources(
            streams = (data["streams"] as? List<*>)?.mapNotNull { it as? Map<*, *> }?.mapNotNull(::streamFromMap).orEmpty(),
            downloads = (data["downloads"] as? List<*>)?.mapNotNull { it as? Map<*, *> }?.mapNotNull(::downloadFromMap).orEmpty(),
        )
    }

    override suspend fun saveSources(mediaType: NetmaxMediaType, mediaId: Long, sources: NetmaxCatalogSources): Result<Unit> = runCatching {
        firestore.collection("netmaxCatalog").document(key(mediaType, mediaId)).set(
            mapOf(
                "mediaType" to mediaType.name,
                "mediaId" to mediaId,
                "streams" to sources.streams.map(::streamToMap),
                "downloads" to sources.downloads.map(::downloadToMap),
                "updatedAt" to System.currentTimeMillis(),
            ),
            SetOptions.merge(),
        ).await()
    }

    private fun key(type: NetmaxMediaType, id: Long) = "${type.name.lowercase()}_$id"
    private fun streamToMap(s: NetmaxStreamServer) = mapOf(
        "id" to s.id, "name" to s.name, "streamUrl" to s.streamUrl,
        "playbackMode" to s.playbackMode.name, "quality" to s.quality,
        "language" to s.language, "fileSize" to s.fileSize, "sourceName" to s.sourceName,
        "priority" to s.priority, "enabled" to s.enabled,
        "nextEpisodeTitle" to s.nextEpisodeTitle, "nextEpisodeUrl" to s.nextEpisodeUrl,
    )
    private fun downloadToMap(d: NetmaxDownloadServer) = mapOf(
        "id" to d.id, "quality" to d.quality, "fileSize" to d.fileSize,
        "downloadUrl" to d.downloadUrl, "mirrorName" to d.mirrorName,
        "priority" to d.priority, "enabled" to d.enabled,
    )
    private fun streamFromMap(m: Map<*, *>): NetmaxStreamServer? = runCatching {
        NetmaxStreamServer(
            id = m["id"] as? String ?: return null,
            name = m["name"] as? String ?: "Server",
            streamUrl = m["streamUrl"] as? String ?: return null,
            playbackMode = if (m["playbackMode"].toString().equals("WEBVIEW", true)) NetmaxPlaybackMode.WEBVIEW else NetmaxPlaybackMode.NATIVE,
            quality = m["quality"] as? String ?: "Auto",
            language = m["language"] as? String ?: "Unknown",
            fileSize = m["fileSize"] as? String ?: "—",
            sourceName = m["sourceName"] as? String ?: "NETMAX",
            priority = (m["priority"] as? Number)?.toInt() ?: 0,
            enabled = m["enabled"] as? Boolean ?: true,
            nextEpisodeTitle = m["nextEpisodeTitle"] as? String,
            nextEpisodeUrl = m["nextEpisodeUrl"] as? String,
        )
    }.getOrNull()
    private fun downloadFromMap(m: Map<*, *>): NetmaxDownloadServer? = runCatching {
        NetmaxDownloadServer(
            id = m["id"] as? String ?: return null,
            quality = m["quality"] as? String ?: "Auto",
            fileSize = m["fileSize"] as? String ?: "—",
            downloadUrl = m["downloadUrl"] as? String ?: return null,
            mirrorName = m["mirrorName"] as? String ?: "NETMAX",
            priority = (m["priority"] as? Number)?.toInt() ?: 0,
            enabled = m["enabled"] as? Boolean ?: true,
            nextEpisodeTitle = m["nextEpisodeTitle"] as? String,
            nextEpisodeUrl = m["nextEpisodeUrl"] as? String,
        )
    }.getOrNull()
}
