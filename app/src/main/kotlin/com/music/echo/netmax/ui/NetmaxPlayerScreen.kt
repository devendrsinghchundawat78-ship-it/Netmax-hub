package iad1tya.echo.music.netmax.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Build
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import iad1tya.echo.music.netmax.data.NetmaxWatchHistoryStore
import iad1tya.echo.music.netmax.auth.NetmaxAuth
import iad1tya.echo.music.netmax.cloud.NetmaxCloudSync
import iad1tya.echo.music.netmax.telemetry.NetmaxTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@Composable
fun NetmaxNativePlayerScreen(
    navController: NavController,
    title: String,
    mediaType: String,
    mediaId: Long,
    sourceUrl: String,
    fallbackUrls: List<String> = emptyList(),
    nextEpisodeTitle: String = "",
    nextEpisodeUrl: String = "",
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val safeUrl = sourceUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") || it.startsWith("file:") }
    if (safeUrl == null) {
        NetmaxPlayerError("This stream URL is not valid.", onBack = { navController.popBackStack() }, onRetry = null)
        return
    }
    val progressStore = remember { NetmaxPlaybackStore(context.applicationContext) }
    val resumePosition = remember(mediaType, mediaId) { progressStore.position(mediaType, mediaId) }
    val player = remember(safeUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(safeUrl))
            playWhenReady = true
            prepare()
        }
    }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var trackSheetType by remember { mutableStateOf<Int?>(null) }
    var fallbackIndex by remember { mutableIntStateOf(0) }
    var showNextEpisode by remember { mutableStateOf(false) }
    var activeTitle by remember { mutableStateOf(title) }
    var nextCountdown by remember { mutableIntStateOf(10) }
    var resumeApplied by remember { mutableStateOf(false) }
    fun playNextEpisode() {
        if (nextEpisodeUrl.isBlank()) return
        player.setMediaItem(MediaItem.fromUri(nextEpisodeUrl))
        player.prepare(); player.play()
        activeTitle = nextEpisodeTitle.ifBlank { "Next episode" }
        showNextEpisode = false
    }
    fun switchToBackup(): Boolean {
        val next = fallbackUrls.getOrNull(fallbackIndex) ?: return false
        fallbackIndex += 1
        player.setMediaItem(MediaItem.fromUri(next))
        player.prepare()
        player.play()
        seekFeedback = "Switched to backup server"
        return true
    }

    LaunchedEffect(showNextEpisode, nextEpisodeUrl) {
        if (showNextEpisode && nextEpisodeUrl.isNotBlank()) {
            nextCountdown = 10
            while (showNextEpisode && nextCountdown > 0) {
                delay(1_000)
                nextCountdown -= 1
            }
            if (showNextEpisode && nextCountdown == 0) playNextEpisode()
        }
    }

    DisposableEffect(player, activity) {
        val oldOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (!resumeApplied && state == Player.STATE_READY) {
                    if (resumePosition > 5_000L && player.currentPosition < 1_000L) player.seekTo(resumePosition)
                    resumeApplied = true
                }
                if (state == Player.STATE_ENDED && nextEpisodeUrl.isNotBlank()) showNextEpisode = true
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                NetmaxTelemetry.provider(context.applicationContext).event("playback_error", mapOf("media_type" to mediaType, "media_id" to mediaId.toString(), "code" to error.errorCodeName))
                if (!switchToBackup()) playbackError = error.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose {
            progressStore.save(mediaType, mediaId, player.currentPosition, player.duration)
            NetmaxWatchHistoryStore.updateProgress(context.applicationContext, mediaType, mediaId, player.currentPosition, player.duration)
            val cloudUser = NetmaxAuth.provider(context.applicationContext).user.value
            val cloudRecord = NetmaxWatchHistoryStore.recordFor(context.applicationContext, mediaType, mediaId)
            if (cloudUser != null && cloudRecord != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    val cloud = NetmaxCloudSync.provider(context.applicationContext)
                    if (cloud.isAvailable) cloud.saveWatchRecord(cloudUser.uid, cloudRecord)
                }
            }
            player.removeListener(listener)
            player.release()
            if (activity != null && oldOrientation != null) activity.requestedOrientation = oldOrientation
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                    controllerShowTimeoutMs = 3_500
                    setShowSubtitleButton(true)
                    setShowVrButton(false)
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        // Side gesture zones keep the centre native Media3 controls usable.
        Row(modifier = Modifier.fillMaxSize().padding(top = 70.dp, bottom = 85.dp)) {
            Box(modifier = Modifier.weight(0.24f).fillMaxHeight().pointerInput(player) {
                detectTapGestures(
                    onDoubleTap = { player.seekTo(max(0L, player.currentPosition - 10_000L)); seekFeedback = "−10 seconds" },
                    onLongPress = { player.setPlaybackSpeed(2f); playbackSpeed = 2f; seekFeedback = "2× speed" },
                )
            })
            Spacer(Modifier.weight(0.52f))
            Box(modifier = Modifier.weight(0.24f).fillMaxHeight().pointerInput(player) {
                detectTapGestures(
                    onDoubleTap = { player.seekTo(min(player.duration.coerceAtLeast(0L), player.currentPosition + 10_000L)); seekFeedback = "+10 seconds" },
                    onLongPress = { player.setPlaybackSpeed(2f); playbackSpeed = 2f; seekFeedback = "2× speed" },
                )
            })
        }
        PlayerTopBar(title = activeTitle, onBack = { navController.popBackStack() }, onPictureInPicture = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                activity.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            }
        })
        PlayerQuickControls(
            speed = playbackSpeed,
            hasBackup = fallbackUrls.isNotEmpty(),
            onSpeed = { next -> player.setPlaybackSpeed(next); playbackSpeed = next; seekFeedback = "${next}× speed" },
            onSubtitleTracks = { trackSheetType = C.TRACK_TYPE_TEXT },
            onAudioTracks = { trackSheetType = C.TRACK_TYPE_AUDIO },
            onBackup = { if (!switchToBackup()) seekFeedback = "No backup server available" },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        )
        seekFeedback?.let { feedback ->
            Surface(color = Color(0xC9000000), shape = CircleShape, modifier = Modifier.align(Alignment.Center)) { Text(feedback, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
        }
        if (showNextEpisode && nextEpisodeUrl.startsWith("http")) {
            Surface(color = Color(0xE9151515), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), modifier = Modifier.align(Alignment.Center).padding(28.dp)) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Up next", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                    Text(nextEpisodeTitle.ifBlank { "Next episode" }, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp))
                    Text("Auto-playing in ${nextCountdown}s", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 5.dp))
                    Row(modifier = Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        TextButton(onClick = { showNextEpisode = false; player.seekTo(0); player.play() }) { Text("Replay", color = Color.White) }
                        TextButton(onClick = { showNextEpisode = false }) { Text("Cancel", color = NetmaxMuted) }
                        TextButton(onClick = { playNextEpisode() }) { Text("Play next", color = NetmaxRed) }
                    }
                }
            }
        }
        trackSheetType?.let { type ->
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                NetmaxTrackSelectionSheet(player = player, trackType = type, onDismiss = { trackSheetType = null })
            }
        }
        playbackError?.let { error ->
            NetmaxPlayerError(
                "Playback error: $error",
                onBack = { navController.popBackStack() },
                onRetry = { player.prepare(); player.play() },
                onBackup = if (fallbackUrls.isNotEmpty()) ({ switchToBackup() }) else null,
            )
        }
    }
}

@Composable
fun NetmaxWebPlayerScreen(navController: NavController, title: String, sourceUrl: String) {
    val context = LocalContext.current
    val safeUrl = sourceUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    if (safeUrl == null) {
        NetmaxPlayerError("This embedded player URL is not valid.", onBack = { navController.popBackStack() }, onRetry = null)
        return
    }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = webView?.canGoBack() == true) { webView?.goBack() }
    DisposableEffect(Unit) {
        onDispose { webView?.stopLoading(); webView?.destroy() }
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                WebView(viewContext).also { view ->
                    webView = view
                    view.settings.javaScriptEnabled = true
                    view.settings.domStorageEnabled = true
                    view.settings.mediaPlaybackRequiresUserGesture = false
                    view.settings.setSupportMultipleWindows(false)
                    view.settings.userAgentString = "NETMAX/1.0 Android In-App Player"
                    view.webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false
                    }
                    view.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            // Keep normal http(s) playback navigation inside NETMAX; deny non-web schemes by default.
                            return request.url.scheme !in setOf("http", "https")
                        }
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) { loading = true; error = null }
                        override fun onPageFinished(view: WebView?, url: String?) { loading = false }
                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, issue: WebResourceError?) {
                            if (request?.isForMainFrame == true) { loading = false; error = issue?.description?.toString() ?: "Embedded player failed to load." }
                        }
                    }
                    view.loadUrl(safeUrl)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        PlayerTopBar(title = title, onBack = { if (webView?.canGoBack() == true) webView?.goBack() else navController.popBackStack() }, onPictureInPicture = null)
        if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NetmaxRed) }
        error?.let { message -> NetmaxPlayerError(message, onBack = { navController.popBackStack() }, onRetry = { webView?.reload() }) }
    }
}

@Composable
private fun PlayerQuickControls(
    speed: Float,
    hasBackup: Boolean,
    onSpeed: (Float) -> Unit,
    onSubtitleTracks: () -> Unit,
    onAudioTracks: () -> Unit,
    onBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = Color(0xD9111111), shape = CircleShape, modifier = modifier) {
        Row(modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onSubtitleTracks) { Text("CC", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
            TextButton(onClick = onAudioTracks) { Text("Audio", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                TextButton(onClick = { onSpeed(value) }) {
                    Text("${value}×", color = if (speed == value) NetmaxRed else Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            if (hasBackup) TextButton(onClick = onBackup) { Text("Backup", color = NetmaxRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun NetmaxTrackSelectionSheet(player: Player, trackType: Int, onDismiss: () -> Unit) {
    val groups = player.currentTracks.groups.filter { it.type == trackType }
    Surface(color = Color(0xF9151515), shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().padding(18.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(if (trackType == C.TRACK_TYPE_TEXT) "Subtitles" else "Audio tracks", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            if (groups.isEmpty()) {
                Text("This source does not expose ${if (trackType == C.TRACK_TYPE_TEXT) "subtitle" else "audio"} tracks.", color = NetmaxMuted, modifier = Modifier.padding(top = 10.dp))
            } else {
                groups.forEach { group ->
                    repeat(group.length) { index ->
                        if (group.isTrackSupported(index)) {
                            val format = group.getTrackFormat(index)
                            val label = format.label ?: format.language ?: "Track ${index + 1}"
                            TextButton(onClick = {
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(index)))
                                    .build()
                                onDismiss()
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(label, color = Color.White, modifier = Modifier.weight(1f))
                                Text(format.language ?: "", color = NetmaxMuted)
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Done", color = NetmaxRed) }
        }
    }
}

@Composable
private fun PlayerTopBar(title: String, onBack: () -> Unit, onPictureInPicture: (() -> Unit)?) {
    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = Color(0xAA000000), shape = CircleShape) { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) } }
        Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
        if (onPictureInPicture != null) Surface(color = Color(0xAA000000), shape = CircleShape) { IconButton(onClick = onPictureInPicture) { Icon(Icons.Outlined.PlayArrow, "Picture in Picture", tint = Color.White) } }
    }
}

@Composable
private fun NetmaxPlayerError(message: String, onBack: () -> Unit, onRetry: (() -> Unit)?, onBackup: (() -> Unit)? = null) {
    Surface(color = Color(0xF51A1A1A), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(35.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = NetmaxRed, modifier = Modifier.size(42.dp))
            Text("Playback needs attention", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
            Text(message, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Row(modifier = Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = NetmaxElevated, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), modifier = Modifier.padding(0.dp)) { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) } }
                if (onRetry != null) Surface(color = NetmaxRed, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) { IconButton(onClick = onRetry) { Icon(Icons.Outlined.Refresh, "Retry", tint = Color.White) } }
                if (onBackup != null) TextButton(onClick = onBackup) { Text("Backup server", color = NetmaxRed) }
            }
        }
    }
}

private class NetmaxPlaybackStore(context: Context) {
    private val preferences = context.getSharedPreferences("netmax_playback", Context.MODE_PRIVATE)
    fun position(type: String, id: Long): Long = preferences.getLong("$type-$id-position", 0L)
    fun save(type: String, id: Long, position: Long, duration: Long) {
        if (duration > 0 && position >= duration - 5_000L) preferences.edit().remove("$type-$id-position").apply()
        else preferences.edit().putLong("$type-$id-position", position.coerceAtLeast(0L)).apply()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
