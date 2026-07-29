package iad1tya.echo.music.netmax.ui

import android.util.Base64
import androidx.navigation.NavController
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxPlaybackMode
import iad1tya.echo.music.netmax.data.NetmaxStreamServer
import iad1tya.echo.music.netmax.data.NetmaxDownloadRecord
import java.io.File

internal fun String.netmaxRouteValue(): String = Base64.encodeToString(toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
internal fun String.fromNetmaxRouteValue(): String = runCatching {
    String(Base64.decode(this, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
}.getOrDefault("")

internal fun NavController.openNetmaxServerSelection(title: String, mediaType: NetmaxMediaType, mediaId: Long) {
    navigate("netmax/servers/${mediaType.name.lowercase()}/$mediaId/${title.netmaxRouteValue()}")
}

internal fun NavController.openNetmaxDownloadSelection(title: String, mediaType: NetmaxMediaType, mediaId: Long) {
    navigate("netmax/download-options/${mediaType.name.lowercase()}/$mediaId/${title.netmaxRouteValue()}")
}

internal fun NavController.openNetmaxPlayer(
    title: String,
    mediaType: NetmaxMediaType,
    mediaId: Long,
    server: NetmaxStreamServer,
    backups: List<NetmaxStreamServer> = emptyList(),
) {
    val mode = if (server.playbackMode == NetmaxPlaybackMode.NATIVE) "native" else "web"
    val fallbackPayload = backups
        .filter { it.playbackMode == server.playbackMode && it.enabled && it.streamUrl != server.streamUrl }
        .map { it.streamUrl }
        .joinToString("\n")
        .netmaxRouteValue()
    val nextTitle = (server.nextEpisodeTitle ?: "").netmaxRouteValue()
    val nextUrl = (server.nextEpisodeUrl ?: "").netmaxRouteValue()
    navigate("netmax/player/$mode/${mediaType.name.lowercase()}/$mediaId/${title.netmaxRouteValue()}/${server.streamUrl.netmaxRouteValue()}/$fallbackPayload/$nextTitle/$nextUrl")
}


internal fun NavController.openNetmaxOfflinePlayer(record: NetmaxDownloadRecord) {
    val file = record.localPath?.let(::File) ?: return
    if (!file.exists()) return
    val mediaType = record.mediaType.name.lowercase()
    navigate("netmax/player/native/$mediaType/${record.mediaId}/${record.title.netmaxRouteValue()}/${file.toURI().toString().netmaxRouteValue()}/${"".netmaxRouteValue()}/${"".netmaxRouteValue()}/${"".netmaxRouteValue()}")
}


internal fun NavController.openNetmaxEpisodes(showId: Long, title: String) {
    navigate("netmax/episodes/$showId/${title.netmaxRouteValue()}")
}
