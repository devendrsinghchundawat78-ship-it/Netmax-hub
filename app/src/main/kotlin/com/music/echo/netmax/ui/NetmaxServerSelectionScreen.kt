package iad1tya.echo.music.netmax.ui

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import iad1tya.echo.music.netmax.data.NetmaxDownloadManager
import iad1tya.echo.music.netmax.data.NetmaxDownloadServer
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxPlaybackMode
import iad1tya.echo.music.netmax.data.NetmaxServerStore
import iad1tya.echo.music.netmax.data.NetmaxStreamServer
import iad1tya.echo.music.netmax.catalogcloud.NetmaxCatalogCloud

@Composable
fun NetmaxServerSelectionScreen(
    navController: NavController,
    title: String,
    mediaType: NetmaxMediaType,
    mediaId: Long,
) {
    val context = LocalContext.current
    val store = remember { NetmaxServerStore(context.applicationContext) }
    val cloud = remember { NetmaxCatalogCloud.provider(context.applicationContext) }
    var servers by remember(mediaType, mediaId) { mutableStateOf(store.streams(mediaType, mediaId)) }
    LaunchedEffect(mediaType, mediaId) {
        if (cloud.isAvailable) cloud.loadSources(mediaType, mediaId).onSuccess { remote ->
            store.saveStreams(mediaType, mediaId, remote.streams)
            store.saveDownloads(mediaType, mediaId, remote.downloads)
            servers = store.streams(mediaType, mediaId)
        }
    }

    NetmaxAmbientBackground(Modifier.fillMaxSize()) {
        Column {
            NetmaxSubHeader(title = "Choose a server", subtitle = title, onBack = { navController.popBackStack() })
            if (servers.isEmpty()) {
                NetmaxSourceEmpty(
                    icon = Icons.Outlined.Storage,
                    title = "No streaming source available",
                    copy = "A NETMAX administrator must attach an authorized Native Player or Embedded Web Player server for this title.",
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(servers, key = { it.id }) { server ->
                        NetmaxServerCard(server = server, onPlay = {
                            navController.openNetmaxPlayer(title, mediaType, mediaId, server, servers)
                        })
                    }
                }
            }
        }
    }
}

@Composable
fun NetmaxDownloadSelectionScreen(
    navController: NavController,
    title: String,
    mediaType: NetmaxMediaType,
    mediaId: Long,
) {
    val context = LocalContext.current
    val store = remember { NetmaxServerStore(context.applicationContext) }
    val cloud = remember { NetmaxCatalogCloud.provider(context.applicationContext) }
    var servers by remember(mediaType, mediaId) { mutableStateOf(store.downloads(mediaType, mediaId)) }
    LaunchedEffect(mediaType, mediaId) {
        if (cloud.isAvailable) cloud.loadSources(mediaType, mediaId).onSuccess { remote ->
            store.saveStreams(mediaType, mediaId, remote.streams)
            store.saveDownloads(mediaType, mediaId, remote.downloads)
            servers = store.downloads(mediaType, mediaId)
        }
    }
    NetmaxAmbientBackground(Modifier.fillMaxSize()) {
        Column {
            NetmaxSubHeader(title = "Download options", subtitle = title, onBack = { navController.popBackStack() })
            if (servers.isEmpty()) {
                NetmaxSourceEmpty(
                    icon = Icons.Outlined.Download,
                    title = "No offline source available",
                    copy = "Only an administrator can add authorized progressive download links. TMDB titles never provide download files.",
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(servers, key = { it.id }) { server ->
                        NetmaxDownloadServerCard(server) {
                            runCatching {
                                NetmaxDownloadManager.enqueue(
                                    context = context.applicationContext,
                                    mediaId = mediaId,
                                    mediaType = mediaType,
                                    title = title,
                                    posterPath = null,
                                    server = server,
                                )
                            }.onSuccess {
                                Toast.makeText(context, "Added to NETMAX download queue", Toast.LENGTH_SHORT).show()
                            }.onFailure { error ->
                                Toast.makeText(context, error.message ?: "Could not queue download", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetmaxSubHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 20.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text(subtitle, color = NetmaxMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun NetmaxServerCard(server: NetmaxStreamServer, onPlay: () -> Unit) {
    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxCardShape) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = NetmaxRed.copy(alpha = 0.18f), shape = RoundedCornerShape(11.dp), modifier = Modifier.size(39.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(if (server.playbackMode == NetmaxPlaybackMode.NATIVE) Icons.Outlined.PlayArrow else Icons.Outlined.Language, null, tint = NetmaxRed) }
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(server.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(server.sourceName, color = NetmaxMuted, style = MaterialTheme.typography.labelMedium)
                }
                Surface(color = NetmaxElevated, shape = RoundedCornerShape(9.dp)) {
                    Text(server.quality, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                }
            }
            Row(modifier = Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetmaxServerFact("Language", server.language)
                NetmaxServerFact("Size", server.fileSize)
                NetmaxServerFact("Mode", if (server.playbackMode == NetmaxPlaybackMode.NATIVE) "Native" else "Web")
            }
            Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.fillMaxWidth().padding(top = 15.dp)) {
                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("Play on ${server.name}")
            }
        }
    }
}

@Composable
private fun NetmaxDownloadServerCard(server: NetmaxDownloadServer, onDownload: () -> Unit) {
    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxCardShape) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = NetmaxRed.copy(alpha = 0.18f), shape = RoundedCornerShape(11.dp), modifier = Modifier.size(39.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Download, null, tint = NetmaxRed) }
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(server.quality, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(server.mirrorName, color = NetmaxMuted, style = MaterialTheme.typography.labelMedium)
                }
                Text(server.fileSize, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onDownload, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.fillMaxWidth().padding(top = 15.dp)) {
                Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("Download")
            }
        }
    }
}

@Composable
private fun NetmaxServerFact(label: String, value: String) {
    NetmaxInfoPill("$label: $value")
}

@Composable
private fun NetmaxSourceEmpty(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    copy: String,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(35.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(color = NetmaxRed.copy(alpha = 0.18f), shape = RoundedCornerShape(24.dp), modifier = Modifier.size(82.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = NetmaxRed, modifier = Modifier.size(35.dp)) }
        }
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        Text(copy, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
}

