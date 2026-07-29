package iad1tya.echo.music.netmax.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import iad1tya.echo.music.netmax.data.NetmaxEpisode
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxSeason
import iad1tya.echo.music.netmax.data.TmdbRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun NetmaxEpisodesScreen(navController: NavController, showId: Long, title: String) {
    var seasons by remember { mutableStateOf<List<NetmaxSeason>>(emptyList()) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var episodes by remember { mutableStateOf<List<NetmaxEpisode>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(showId, retryNonce) {
        loading = true
        runCatching { withContext(Dispatchers.IO) { TmdbRepository.instance.seasons(showId) } }
            .onSuccess { result ->
                seasons = result
                selectedSeason = result.firstOrNull()?.seasonNumber ?: 1
            }
            .onFailure { error = it.message ?: "Could not load seasons." }
        loading = false
    }
    LaunchedEffect(showId, selectedSeason, retryNonce) {
        if (seasons.isEmpty()) return@LaunchedEffect
        loading = true
        runCatching { withContext(Dispatchers.IO) { TmdbRepository.instance.episodes(showId, selectedSeason) } }
            .onSuccess { episodes = it; error = null }
            .onFailure { error = it.message ?: "Could not load episodes." }
        loading = false
    }

    NetmaxAmbientBackground(Modifier.fillMaxSize()) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 20.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White) }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Episodes", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(title, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (seasons.isNotEmpty()) {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons, key = { it.seasonNumber }) { season ->
                        FilterChip(selected = selectedSeason == season.seasonNumber, onClick = { selectedSeason = season.seasonNumber }, label = { Text("${season.name} · ${season.episodeCount}") })
                    }
                }
            }
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NetmaxRed) }
                error != null -> NetmaxEpisodeError(error.orEmpty(), { retryNonce++ })
                else -> LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(episodes, key = { it.id }) { episode -> NetmaxEpisodeRow(episode) { navController.openNetmaxServerSelection(episode.title, NetmaxMediaType.TV, episode.id) } }
                }
            }
        }
    }
}

@Composable
private fun NetmaxEpisodeRow(episode: NetmaxEpisode, onPlay: () -> Unit) {
    NetmaxGlassCard(modifier = Modifier.fillMaxWidth(), shape = NetmaxSmallShape) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.width(118.dp).height(70.dp).clip(NetmaxSmallShape).background(NetmaxElevated)) {
                NetmaxImage(episode.stillPath, Modifier.fillMaxSize(), ContentScale.Crop)
                Surface(color = Color.Black.copy(alpha = 0.60f), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)) { Text("E${episode.episodeNumber}", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                Text(episode.title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(episode.overview.ifBlank { "No episode overview available." }, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            IconButton(onClick = onPlay) { Icon(Icons.Outlined.PlayArrow, "Play episode", tint = NetmaxRed) }
        }
    }
}

@Composable
private fun NetmaxEpisodeError(message: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Episodes unavailable", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text(message, color = NetmaxMuted, modifier = Modifier.padding(top = 8.dp))
        androidx.compose.material3.TextButton(onClick = onRetry) { Text("Retry", color = NetmaxRed) }
    }
}
