package iad1tya.echo.music.netmax.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import iad1tya.echo.music.netmax.data.NetmaxAdminGateway
import iad1tya.echo.music.netmax.data.NetmaxDownloadServer
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxPlaybackMode
import iad1tya.echo.music.netmax.data.NetmaxServerStore
import iad1tya.echo.music.netmax.data.NetmaxRuntimeControlsStore
import iad1tya.echo.music.netmax.data.NetmaxRuntimeControlsGateway
import iad1tya.echo.music.netmax.data.NetmaxAdminDashboardGateway
import iad1tya.echo.music.netmax.data.NetmaxAdminDashboard
import iad1tya.echo.music.netmax.data.NetmaxActivityEntry
import iad1tya.echo.music.netmax.data.NetmaxManagedUser
import iad1tya.echo.music.netmax.data.NetmaxBanner
import iad1tya.echo.music.netmax.data.NetmaxBannerStore
import iad1tya.echo.music.netmax.data.TmdbRepository
import iad1tya.echo.music.netmax.bannercloud.NetmaxBannerCloud
import iad1tya.echo.music.netmax.auth.NetmaxAuth
import iad1tya.echo.music.netmax.catalogcloud.NetmaxCatalogCloud
import iad1tya.echo.music.netmax.catalogcloud.NetmaxCatalogSources
import iad1tya.echo.music.netmax.push.NetmaxNotificationJob
import iad1tya.echo.music.netmax.push.NetmaxPush
import iad1tya.echo.music.netmax.data.NetmaxStreamServer
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class NetmaxAdminTab(val title: String) { DASHBOARD("Dashboard"), BANNERS("Banners"), SERVERS("Servers"), DOWNLOADS("Downloads"), USERS("Users"), NOTIFICATIONS("Push"), CONTROLS("Controls") }

@Composable
fun NetmaxAdminPasswordDialog(onDismiss: () -> Unit, onGranted: () -> Unit) {
    val context = LocalContext.current
    val auth = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by auth.user.collectAsStateWithLifecycle()
    var password by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        icon = { Icon(Icons.Outlined.Lock, null, tint = NetmaxRed) },
        title = { Text("NETMAX Studio") },
        text = {
            Column {
                Text("Enter the administrator password. Verification happens on the secure backend; the APK never stores the password.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall)
                if (user == null) Text("Sign in to Firebase NETMAX first. The server binds the admin claim to your account.", color = NetmaxRed, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 7.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Admin password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                error?.let { Text(it, color = NetmaxRed, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp)) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        val idToken = auth.idToken(forceRefresh = true).getOrElse {
                            error = it.message ?: "Firebase sign-in is required."
                            loading = false
                            return@launch
                        }
                        NetmaxAdminGateway.verifyPassword(password, idToken)
                            .onSuccess {
                                // Refresh the Firebase token so the new admin custom claim is visible to Firestore rules.
                                auth.idToken(forceRefresh = true)
                                onGranted()
                            }
                            .onFailure { error = it.message ?: "Admin access denied." }
                        loading = false
                    }
                },
                enabled = !loading && user != null,
                colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            ) {
                if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Authenticate")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancel") } },
    )
}

@Composable
fun NetmaxAdminScreen(navController: NavController) {
    if (!NetmaxAdminGateway.hasValidSession()) {
        NetmaxAdminDenied(onBack = { navController.popBackStack() })
        return
    }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = NetmaxAdminTab.entries[tabIndex]
    NetmaxAmbientBackground(Modifier.fillMaxSize()) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) }
                Column(modifier = Modifier.weight(1f)) {
                    Text("NETMAX Studio", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text("Secure administrator workspace", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                }
                Icon(Icons.Outlined.AdminPanelSettings, null, tint = NetmaxRed)
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetmaxAdminTab.entries.forEachIndexed { index, item ->
                    FilterChip(selected = index == tabIndex, onClick = { tabIndex = index }, label = { Text(item.title) })
                }
            }
            when (tab) {
                NetmaxAdminTab.DASHBOARD -> NetmaxAdminDashboard()
                NetmaxAdminTab.BANNERS -> NetmaxBannerManager()
                NetmaxAdminTab.SERVERS -> NetmaxServerManager()
                NetmaxAdminTab.DOWNLOADS -> NetmaxDownloadLinkManager()
                NetmaxAdminTab.USERS -> NetmaxUserManager()
                NetmaxAdminTab.NOTIFICATIONS -> NetmaxNotificationManager()
                NetmaxAdminTab.CONTROLS -> NetmaxAdminControls()
            }
        }
    }
}

@Composable
private fun NetmaxAdminDashboard() {
    val scope = rememberCoroutineScope()
    var metrics by remember { mutableStateOf<NetmaxAdminDashboard?>(null) }
    var activity by remember { mutableStateOf<List<NetmaxActivityEntry>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    fun refresh() {
        scope.launch {
            NetmaxAdminDashboardGateway.dashboard()
                .onSuccess { metrics = it; message = null }
                .onFailure { message = it.message ?: "Could not load analytics." }
            NetmaxAdminDashboardGateway.activity().onSuccess { activity = it.logs }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { refresh() }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("NETMAX analytics", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Secure server-side counters from NETMAX event telemetry.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        if (metrics != null) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                AdminMetricCard("Users", metrics!!.totalUsers, Modifier.weight(1f))
                AdminMetricCard("Streams", metrics!!.activeStreams, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                AdminMetricCard("Downloads", metrics!!.downloadsQueued, Modifier.weight(1f))
                AdminMetricCard("Favorites", metrics!!.favoritesSaved, Modifier.weight(1f))
            }
            AdminMetricCard("Playback errors", metrics!!.playbackErrors, Modifier.fillMaxWidth().padding(top = 9.dp))
        } else {
            Text(message ?: "Loading analytics…", color = NetmaxMuted, modifier = Modifier.padding(top = 22.dp))
        }
        if (activity.isNotEmpty()) {
            Text("Recent admin activity", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp, bottom = 7.dp))
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(activity, key = { it.id }) { event ->
                    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxSmallShape) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(event.action.replace('_', ' '), color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(event.target.ifBlank { "NETMAX" }, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Button(onClick = ::refresh, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Refresh analytics") }
    }
}

@Composable
private fun AdminMetricCard(label: String, value: Long, modifier: Modifier = Modifier) {
    NetmaxGlassCard(modifier = modifier, shape = NetmaxSmallShape) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label.uppercase(), color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            Text(value.toString(), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
private fun NetmaxBannerManager() {
    val context = LocalContext.current
    val store = remember { NetmaxBannerStore }
    val cloud = remember { NetmaxBannerCloud.provider(context.applicationContext) }
    val auth = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by auth.user.collectAsStateWithLifecycle()
    val banners by store.observe(context.applicationContext).collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var imageOverrideUrl by rememberSaveable { mutableStateOf("") }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                if (!cloud.isAvailable) message = "Custom uploads require the Firebase GMS build."
                else cloud.uploadBannerImage(uri).onSuccess { imageOverrideUrl = it; message = "Custom image uploaded." }.onFailure { message = it.message ?: "Image upload failed." }
            }
        }
    }
    var mediaIdText by rememberSaveable { mutableStateOf("") }
    var mediaType by rememberSaveable { mutableStateOf(NetmaxMediaType.MOVIE) }
    var priorityText by rememberSaveable { mutableStateOf("0") }
    var startText by rememberSaveable { mutableStateOf("") }
    var endText by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Banner manager", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Import a TMDB title, set its order, and NETMAX Home will auto-rotate active banners. Dates use Unix epoch milliseconds for scheduled release windows.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        AdminField(mediaIdText, { mediaIdText = it; message = null }, "TMDB media ID")
        AdminTypePicker(mediaType, { mediaType = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AdminField(priorityText, { priorityText = it }, "Priority", Modifier.weight(1f))
            AdminField(startText, { startText = it }, "Start epoch (optional)", Modifier.weight(1f))
        }
        AdminField(endText, { endText = it }, "End epoch (optional)")
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { pickNetmaxDateTime(context, startText.toLongOrNull()) { startText = it.toString() } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Text("Pick start time") }
            Button(onClick = { pickNetmaxDateTime(context, endText.toLongOrNull()) { endText = it.toString() } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Text("Pick end time") }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { imagePicker.launch("image/*") }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Text("Upload custom image") }
            Text(if (imageOverrideUrl.isBlank()) "TMDB backdrop" else "Custom image ready", color = if (imageOverrideUrl.isBlank()) NetmaxMuted else NetmaxSuccess, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 10.dp))
        }
        Button(
            onClick = {
                val id = mediaIdText.toLongOrNull()
                if (id == null) { message = "Enter a valid numeric TMDB media ID."; return@Button }
                scope.launch {
                    message = "Importing TMDB metadata…"
                    runCatching { withContext(Dispatchers.IO) { TmdbRepository.instance.details(id, mediaType).media } }
                        .onSuccess { media ->
                            val banner = NetmaxBanner(media = media, priority = priorityText.toIntOrNull() ?: 0, startsAtEpochMs = startText.toLongOrNull(), endsAtEpochMs = endText.toLongOrNull(), imageOverrideUrl = imageOverrideUrl.ifBlank { null })
                            store.save(context.applicationContext, listOf(banner) + banners.filterNot { it.media.id == media.id && it.media.mediaType == media.mediaType })
                            if (user != null && cloud.isAvailable) {
                                cloud.upsertBanner(banner).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" }
                            }
                            if (message == "Importing TMDB metadata…") message = "Banner imported and enabled."
                        }
                        .onFailure { message = it.message ?: "Could not import banner." }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) { Icon(Icons.Outlined.Movie, null); Spacer(Modifier.width(5.dp)); Text("Import TMDB banner") }
        message?.let { Text(it, color = if (it.startsWith("Banner")) NetmaxSuccess else NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 7.dp)) }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(top = 14.dp, bottom = 15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(banners, key = { it.id }) { banner ->
                NetmaxBannerAdminRow(
                    banner = banner,
                    onToggle = {
                        val changed = banner.copy(enabled = !banner.enabled, updatedAt = System.currentTimeMillis())
                        store.save(context.applicationContext, banners.map { if (it.id == banner.id) changed else it })
                        if (user != null && cloud.isAvailable) scope.launch { cloud.upsertBanner(changed).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" } }
                    },
                    onMove = { direction ->
                        val from = banners.indexOfFirst { it.id == banner.id }
                        val to = (from + direction).coerceIn(0, banners.lastIndex)
                        if (from != to) {
                            val reordered = banners.toMutableList().apply { val item = removeAt(from); add(to, item) }
                                .mapIndexed { index, item -> item.copy(priority = reorderedPriority(banners.size, index), updatedAt = System.currentTimeMillis()) }
                            store.save(context.applicationContext, reordered)
                            if (user != null && cloud.isAvailable) scope.launch { reordered.forEach { cloud.upsertBanner(it).onFailure { error -> message = "Saved locally. Banner cloud sync failed: ${error.message}" } } }
                        }
                    },
                    onDelete = {
                        store.save(context.applicationContext, banners.filterNot { it.id == banner.id })
                        if (user != null && cloud.isAvailable) scope.launch { cloud.deleteBanner(banner.id).onFailure { message = "Deleted locally. Cloud delete failed: ${it.message}" } }
                    },
                )
            }
        }
    }
}

@Composable
private fun NetmaxBannerAdminRow(banner: NetmaxBanner, onToggle: () -> Unit, onMove: (Int) -> Unit, onDelete: () -> Unit) {
    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxSmallShape) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = if (banner.enabled) NetmaxRed.copy(alpha = 0.18f) else NetmaxElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(38.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Movie, null, tint = if (banner.enabled) NetmaxRed else NetmaxMuted) } }
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(banner.media.title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Priority ${banner.priority} · ${if (banner.isActive()) "Active" else "Scheduled/Disabled"}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { onMove(-1) }) { Text("↑", color = Color.White) }
            TextButton(onClick = { onMove(1) }) { Text("↓", color = Color.White) }
            IconButton(onClick = onToggle) { Icon(if (banner.enabled) Icons.Outlined.Close else Icons.Outlined.Check, if (banner.enabled) "Disable" else "Enable", tint = Color.White) }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = NetmaxRed) }
        }
    }
}

private fun reorderedPriority(size: Int, index: Int): Int = (size - index) * 10

private fun pickNetmaxDateTime(context: android.content.Context, current: Long?, onSelected: (Long) -> Unit) {
    val calendar = Calendar.getInstance().apply { if (current != null && current > 0) timeInMillis = current }
    DatePickerDialog(context, { _, year, month, day ->
        calendar.set(year, month, day)
        TimePickerDialog(context, { _, hour, minute ->
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            onSelected(calendar.timeInMillis)
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
}

@Composable
private fun NetmaxServerManager() {
    val context = LocalContext.current
    val store = remember { NetmaxServerStore(context.applicationContext) }
    val cloud = remember { NetmaxCatalogCloud.provider(context.applicationContext) }
    val auth = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by auth.user.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var mediaIdText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(NetmaxMediaType.MOVIE) }
    var name by rememberSaveable { mutableStateOf("") }
    var sourceUrl by rememberSaveable { mutableStateOf("") }
    var quality by rememberSaveable { mutableStateOf("1080P") }
    var language by rememberSaveable { mutableStateOf("Hindi") }
    var size by rememberSaveable { mutableStateOf("") }
    var sourceName by rememberSaveable { mutableStateOf("") }
    var nextEpisodeTitle by rememberSaveable { mutableStateOf("") }
    var nextEpisodeUrl by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf("0") }
    var playbackMode by rememberSaveable { mutableStateOf(NetmaxPlaybackMode.NATIVE) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val mediaId = mediaIdText.toLongOrNull()
    val servers = remember(mediaId, type, refresh) { mediaId?.let { store.allStreams(type, it) }.orEmpty() }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Server manager", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Add unlimited authorized Native or WebView stream sources. Existing Echoora sources are not used.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        AdminField(mediaIdText, { mediaIdText = it; refresh++ }, "TMDB media ID")
        AdminTypePicker(type, { type = it; refresh++ })
        AdminField(name, { name = it }, "Server name")
        AdminField(sourceUrl, { sourceUrl = it }, "Authorized stream URL")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AdminField(quality, { quality = it }, "Quality", Modifier.weight(1f))
            AdminField(language, { language = it }, "Language", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AdminField(size, { size = it }, "File size", Modifier.weight(1f))
            AdminField(priority, { priority = it }, "Priority", Modifier.weight(1f))
        }
        AdminField(sourceName, { sourceName = it }, "Source name")
        AdminField(nextEpisodeTitle, { nextEpisodeTitle = it }, "Next episode title (optional)")
        AdminField(nextEpisodeUrl, { nextEpisodeUrl = it }, "Next episode stream URL (optional)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            FilterChip(selected = playbackMode == NetmaxPlaybackMode.NATIVE, onClick = { playbackMode = NetmaxPlaybackMode.NATIVE }, label = { Text("Native Player") })
            FilterChip(selected = playbackMode == NetmaxPlaybackMode.WEBVIEW, onClick = { playbackMode = NetmaxPlaybackMode.WEBVIEW }, label = { Text("Embedded Web") })
        }
        Button(
            onClick = {
                if (mediaId == null || name.isBlank() || !sourceUrl.startsWith("http")) message = "Enter media ID, server name, and an HTTP(S) URL."
                else {
                    val updatedStreams = servers + NetmaxStreamServer(name = name, streamUrl = sourceUrl, playbackMode = playbackMode, quality = quality, language = language, fileSize = size.ifBlank { "—" }, sourceName = sourceName.ifBlank { name }, priority = priority.toIntOrNull() ?: 0, nextEpisodeTitle = nextEpisodeTitle.ifBlank { null }, nextEpisodeUrl = nextEpisodeUrl.ifBlank { null })
                    store.saveStreams(type, mediaId, updatedStreams)
                    if (user != null && cloud.isAvailable) scope.launch {
                        cloud.saveSources(type, mediaId, NetmaxCatalogSources(updatedStreams, store.allDownloads(type, mediaId))).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" }
                    }
                    name = ""; sourceUrl = ""; size = ""; sourceName = ""; nextEpisodeTitle = ""; nextEpisodeUrl = ""; refresh++; message = "Server saved."
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) { Icon(Icons.Outlined.Check, null); Spacer(Modifier.width(5.dp)); Text("Save streaming server") }
        message?.let { Text(it, color = if (it.endsWith(".")) NetmaxMuted else NetmaxRed, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp)) }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(servers, key = { it.id }) { server ->
                AdminServerRow(server, onToggle = {
                    val id = mediaId ?: return@AdminServerRow
                    val updatedStreams = servers.map { if (it.id == server.id) it.copy(enabled = !it.enabled) else it }
                    store.saveStreams(type, id, updatedStreams)
                    if (user != null && cloud.isAvailable) scope.launch { cloud.saveSources(type, id, NetmaxCatalogSources(updatedStreams, store.allDownloads(type, id))).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" } }
                    refresh++
                }, onDelete = {
                    val id = mediaId ?: return@AdminServerRow
                    val updatedStreams = servers.filterNot { it.id == server.id }
                    store.saveStreams(type, id, updatedStreams)
                    if (user != null && cloud.isAvailable) scope.launch { cloud.saveSources(type, id, NetmaxCatalogSources(updatedStreams, store.allDownloads(type, id))).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" } }
                    refresh++
                })
            }
        }
    }
}

@Composable
private fun NetmaxDownloadLinkManager() {
    val context = LocalContext.current
    val store = remember { NetmaxServerStore(context.applicationContext) }
    val cloud = remember { NetmaxCatalogCloud.provider(context.applicationContext) }
    val auth = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by auth.user.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var mediaIdText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(NetmaxMediaType.MOVIE) }
    var quality by rememberSaveable { mutableStateOf("1080P") }
    var fileSize by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var mirror by rememberSaveable { mutableStateOf("Server A") }
    var priority by rememberSaveable { mutableStateOf("0") }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val mediaId = mediaIdText.toLongOrNull()
    val links = remember(mediaId, type, refresh) { mediaId?.let { store.allDownloads(type, it) }.orEmpty() }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Download links", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Only use licensed, progressive HTTP(S) files. These are separate from Echoora music downloads.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        AdminField(mediaIdText, { mediaIdText = it; refresh++ }, "TMDB media ID")
        AdminTypePicker(type, { type = it; refresh++ })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AdminField(quality, { quality = it }, "Quality", Modifier.weight(1f))
            AdminField(fileSize, { fileSize = it }, "File size", Modifier.weight(1f))
        }
        AdminField(url, { url = it }, "Authorized download URL")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AdminField(mirror, { mirror = it }, "Mirror", Modifier.weight(1f))
            AdminField(priority, { priority = it }, "Priority", Modifier.weight(1f))
        }
        Button(onClick = {
            if (mediaId == null || !url.startsWith("http")) message = "Enter media ID and an HTTP(S) download URL."
            else {
                val updatedDownloads = links + NetmaxDownloadServer(quality = quality, fileSize = fileSize.ifBlank { "—" }, downloadUrl = url, mirrorName = mirror.ifBlank { "Mirror" }, priority = priority.toIntOrNull() ?: 0)
                store.saveDownloads(type, mediaId, updatedDownloads)
                if (user != null && cloud.isAvailable) scope.launch {
                    cloud.saveSources(type, mediaId, NetmaxCatalogSources(store.allStreams(type, mediaId), updatedDownloads)).onFailure { message = "Saved locally. Cloud sync failed: ${it.message}" }
                }
                url = ""; fileSize = ""; refresh++; message = "Download link saved."
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(5.dp)); Text("Save download link") }
        message?.let { Text(it, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp)) }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(links, key = { it.id }) { link ->
                Surface(color = NetmaxSurface, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NetmaxBorder.copy(alpha = 0.75f), RoundedCornerShape(13.dp))) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Download, null, tint = NetmaxRed)
                        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) { Text("${link.quality} · ${link.fileSize}", color = Color.White, fontWeight = FontWeight.Bold); Text(link.mirrorName, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall) }
                        IconButton(onClick = {
                            val id = mediaId ?: return@IconButton
                            val updatedDownloads = links.filterNot { it.id == link.id }
                            store.saveDownloads(type, id, updatedDownloads)
                            if (user != null && cloud.isAvailable) scope.launch { cloud.saveSources(type, id, NetmaxCatalogSources(store.allStreams(type, id), updatedDownloads)).onFailure { message = "Deleted locally. Cloud sync failed: ${it.message}" } }
                            refresh++
                        }) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = NetmaxRed) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetmaxUserManager() {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var user by remember { mutableStateOf<NetmaxManagedUser?>(null) }
    var userList by remember { mutableStateOf<List<NetmaxManagedUser>>(emptyList()) }
    var nextPageToken by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("User management", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Look up a Firebase account by exact email. Ban/unban/delete actions run only in the protected Cloud Function.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        AdminField(email, { email = it; message = null }, "User email")
        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch { NetmaxAdminDashboardGateway.lookupUser(email).onSuccess { user = it; message = null }.onFailure { message = it.message ?: "User lookup failed." } } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.weight(1f)) { Text("Find user") }
            Button(onClick = { scope.launch { NetmaxAdminDashboardGateway.listUsers().onSuccess { userList = it.users; nextPageToken = it.nextPageToken }.onFailure { message = it.message } } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Text("List users") }
        }
        user?.let { account ->
            NetmaxGlassCard(modifier = Modifier.fillMaxWidth().padding(top = 15.dp), shape = NetmaxSmallShape) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(account.displayName.ifBlank { "NETMAX user" }, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(account.email, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                    Text("UID: ${account.uid}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                    Text(if (account.banned || account.disabled) "Banned / disabled" else "Active", color = if (account.banned || account.disabled) NetmaxRed else NetmaxSuccess, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 7.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        Button(onClick = { scope.launch { NetmaxAdminDashboardGateway.manageUser(account.uid, if (account.banned || account.disabled) "unban" else "ban").onSuccess { user = account.copy(banned = !(account.banned || account.disabled), disabled = !(account.banned || account.disabled)) }.onFailure { message = it.message } } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated)) { Text(if (account.banned || account.disabled) "Unban" else "Ban") }
                        if (account.admin) Button(onClick = { scope.launch { NetmaxAdminDashboardGateway.manageUser(account.uid, "revoke_admin").onSuccess { user = account.copy(admin = false); message = "Admin claim revoked." }.onFailure { message = it.message } } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated)) { Text("Revoke admin") }
                        Button(onClick = { scope.launch { NetmaxAdminDashboardGateway.manageUser(account.uid, "delete").onSuccess { user = null; message = "User deleted." }.onFailure { message = it.message } } }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed)) { Text("Delete") }
                    }
                }
            }
        }
        if (userList.isNotEmpty()) {
            Text("User page", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 15.dp))
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(userList, key = { it.uid }) { entry ->
                    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxSmallShape) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) { Text(entry.displayName.ifBlank { entry.email }, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold); Text(entry.email, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall) }
                            Text(if (entry.banned || entry.disabled) "Banned" else "Active", color = if (entry.banned || entry.disabled) NetmaxRed else NetmaxSuccess, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (nextPageToken.isNotBlank()) item { TextButton(onClick = { scope.launch { NetmaxAdminDashboardGateway.listUsers(nextPageToken).onSuccess { page -> userList = userList + page.users; nextPageToken = page.nextPageToken }.onFailure { message = it.message } } }) { Text("Load more", color = NetmaxRed) } }
            }
        }
        message?.let { Text(it, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 9.dp)) }
    }
}

@Composable
private fun NetmaxNotificationManager() {
    val context = LocalContext.current
    val push = remember { NetmaxPush.provider(context.applicationContext) }
    val auth = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by auth.user.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var scheduleText by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Push notifications", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Queue broadcast or scheduled NETMAX notification jobs. Firestore rules require a signed-in Firebase user with an admin custom claim.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
        AdminField(title, { title = it }, "Notification title")
        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(104.dp))
        AdminField(scheduleText, { scheduleText = it }, "Schedule epoch ms (empty = send now)")
        Button(
            onClick = {
                if (user == null) { message = "Sign in with Firebase before sending notifications."; return@Button }
                scope.launch {
                    if (!push.isAvailable) { message = "Push manager requires the Firebase GMS APK."; return@launch }
                    push.queueNotification(NetmaxNotificationJob(title, body, scheduleText.toLongOrNull() ?: System.currentTimeMillis()))
                        .onSuccess { message = "Notification job queued."; title = ""; body = ""; scheduleText = "" }
                        .onFailure { message = it.message ?: "Could not queue notification." }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) { Icon(Icons.Outlined.Notifications, null); Spacer(Modifier.width(5.dp)); Text("Queue notification") }
        message?.let { Text(it, color = if (it.startsWith("Notification")) NetmaxSuccess else NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun NetmaxAdminControls() {
    val context = LocalContext.current
    val controls = remember { NetmaxRuntimeControlsStore }
    val scope = rememberCoroutineScope()
    var values by remember { mutableStateOf(controls.current(context.applicationContext)) }
    var maintenanceMessage by rememberSaveable { mutableStateOf(values.maintenanceMessage) }
    var minimumVersion by rememberSaveable { mutableStateOf(values.minimumVersionCode.toString()) }
    var updateUrl by rememberSaveable { mutableStateOf(values.updateUrl) }
    var announcementTitle by rememberSaveable { mutableStateOf(values.announcementTitle) }
    var announcementBody by rememberSaveable { mutableStateOf(values.announcementBody) }
    var message by remember { mutableStateOf<String?>(null) }
    fun localUpdate(next: iad1tya.echo.music.netmax.data.NetmaxRuntimeControls) {
        values = next
        controls.replaceRemote(context.applicationContext, next)
    }
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Remote app controls", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text("Changes save locally first, then publish through the protected NETMAX Cloud Function to all clients.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp, bottom = 10.dp))
        AdminSwitch("Maintenance mode", values.maintenance) { localUpdate(values.copy(maintenance = it)) }
        if (values.maintenance) AdminField(maintenanceMessage, { maintenanceMessage = it; localUpdate(values.copy(maintenanceMessage = it)) }, "Maintenance message")
        AdminSwitch("Force update", values.forceUpdate) { localUpdate(values.copy(forceUpdate = it)) }
        if (values.forceUpdate) {
            AdminField(minimumVersion, { minimumVersion = it; localUpdate(values.copy(minimumVersionCode = it.toIntOrNull() ?: 0)) }, "Minimum version code")
            AdminField(updateUrl, { updateUrl = it; localUpdate(values.copy(updateUrl = it)) }, "Update URL")
        }
        AdminSwitch("Announcement banner", values.announcementEnabled) { localUpdate(values.copy(announcementEnabled = it)) }
        if (values.announcementEnabled) {
            AdminField(announcementTitle, { announcementTitle = it; localUpdate(values.copy(announcementTitle = it)) }, "Announcement title")
            AdminField(announcementBody, { announcementBody = it; localUpdate(values.copy(announcementBody = it)) }, "Announcement message")
        }
        AdminSwitch("Enable streaming", values.streamingEnabled) { localUpdate(values.copy(streamingEnabled = it)) }
        AdminSwitch("Enable downloads", values.downloadsEnabled) { localUpdate(values.copy(downloadsEnabled = it)) }
        AdminSwitch("Enable registration", values.registrationEnabled) { localUpdate(values.copy(registrationEnabled = it)) }
        AdminSwitch("Enable ads", values.adsEnabled) { localUpdate(values.copy(adsEnabled = it)) }
        AdminSwitch("Auto play", values.autoPlay) { localUpdate(values.copy(autoPlay = it)) }
        AdminSwitch("Auto resume", values.autoResume) { localUpdate(values.copy(autoResume = it)) }
        Button(
            onClick = {
                scope.launch {
                    NetmaxRuntimeControlsGateway.publish(values.copy(maintenanceMessage = maintenanceMessage, minimumVersionCode = minimumVersion.toIntOrNull() ?: 0, updateUrl = updateUrl, announcementTitle = announcementTitle, announcementBody = announcementBody))
                        .onSuccess { remote -> localUpdate(remote); message = "Remote controls published." }
                        .onFailure { message = it.message ?: "Could not publish controls." }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        ) { Icon(Icons.Outlined.Check, null); Spacer(Modifier.width(5.dp)); Text("Publish controls") }
        message?.let { Text(it, color = if (it.startsWith("Remote")) NetmaxSuccess else NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp)) }
    }
}
@Composable
private fun AdminField(value: String, change: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) }, singleLine = true, modifier = modifier.padding(top = 8.dp))
}

@Composable
private fun AdminTypePicker(type: NetmaxMediaType, onChange: (NetmaxMediaType) -> Unit) {
    Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = type == NetmaxMediaType.MOVIE, onClick = { onChange(NetmaxMediaType.MOVIE) }, label = { Text("Movie") })
        FilterChip(selected = type == NetmaxMediaType.TV, onClick = { onChange(NetmaxMediaType.TV) }, label = { Text("Series") })
    }
}

@Composable
private fun AdminServerRow(server: NetmaxStreamServer, onToggle: () -> Unit, onDelete: () -> Unit) {
    Surface(color = NetmaxSurface, shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NetmaxBorder.copy(alpha = 0.75f), RoundedCornerShape(13.dp))) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (server.enabled) Icons.Outlined.Check else Icons.Outlined.Close, null, tint = if (server.enabled) Color(0xFF57D991) else NetmaxRed)
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text("${server.name} · ${server.quality}", color = Color.White, fontWeight = FontWeight.Bold)
                Text("${server.language} · ${server.playbackMode.name} · P${server.priority}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onToggle) { Icon(Icons.Outlined.EditNote, if (server.enabled) "Disable" else "Enable", tint = Color.White) }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = NetmaxRed) }
        }
    }
}

@Composable
private fun AdminSwitch(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun NetmaxAdminDenied(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(35.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.Lock, null, tint = NetmaxRed, modifier = Modifier.size(42.dp))
        Text("Studio session required", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 13.dp))
        Text("Authenticate through the five-second NETMAX Home button gesture to open this secure workspace.", color = NetmaxMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) { Text("Back", color = NetmaxRed) }
    }
}

