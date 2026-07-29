@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package iad1tya.echo.music.netmax.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.waitForUpOrCancellation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import iad1tya.echo.music.netmax.data.NetmaxDetails
import iad1tya.echo.music.netmax.data.NetmaxDownloadManager
import iad1tya.echo.music.netmax.data.NetmaxDownloadRecord
import iad1tya.echo.music.netmax.data.NetmaxDownloadStatus
import iad1tya.echo.music.netmax.data.NetmaxDownloadSettingsStore
import iad1tya.echo.music.netmax.data.NetmaxDownloadSettings
import iad1tya.echo.music.netmax.data.NetmaxRuntimeControlsStore
import iad1tya.echo.music.netmax.data.NetmaxRemoteConfigGateway
import iad1tya.echo.music.netmax.data.NetmaxWatchHistoryStore
import iad1tya.echo.music.netmax.data.NetmaxWatchRecord
import iad1tya.echo.music.netmax.data.NetmaxSearchFilters
import iad1tya.echo.music.netmax.data.NetmaxSearchType
import iad1tya.echo.music.netmax.data.NetmaxBanner
import iad1tya.echo.music.netmax.auth.NetmaxAuth
import iad1tya.echo.music.netmax.auth.NetmaxAuthDialog
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.TmdbRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private const val ImageBaseUrl = "https://image.tmdb.org/t/p/"

private enum class NetmaxTab(val label: String) { HOME("Home"), SEARCH("Search"), LIST("My List"), DOWNLOADS("Downloads"), PROFILE("Profile") }

@Composable
fun NetmaxScreen(navController: NavController) {
    val viewModel: NetmaxViewModel = viewModel()
    val appContext = LocalContext.current.applicationContext
    val controls by NetmaxRuntimeControlsStore.observe(appContext).collectAsStateWithLifecycle()
    val continueWatching by NetmaxWatchHistoryStore.observe(appContext).collectAsStateWithLifecycle()
    val managedBanners by viewModel.banners.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { NetmaxRemoteConfigGateway.refresh(appContext) }
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAdminGate by remember { mutableStateOf(false) }
    val tab = NetmaxTab.entries[tabIndex]

    NetmaxAmbientBackground(Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                NetmaxModeHeader(onMusicMode = {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                })
                if (controls.announcementEnabled && (controls.announcementTitle.isNotBlank() || controls.announcementBody.isNotBlank())) {
                    NetmaxAnnouncementBanner(controls.announcementTitle, controls.announcementBody)
                }
                AnimatedContent(targetState = tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "netmax-tab") { selected ->
                    when (selected) {
                        NetmaxTab.HOME -> NetmaxHome(viewModel, navController, continueWatching, managedBanners, onSearch = { tabIndex = NetmaxTab.entries.indexOf(NetmaxTab.SEARCH) })
                        NetmaxTab.SEARCH -> NetmaxSearch(viewModel, navController)
                        NetmaxTab.LIST -> NetmaxFavorites(viewModel, navController)
                        NetmaxTab.DOWNLOADS -> NetmaxDownloads(navController)
                        NetmaxTab.PROFILE -> NetmaxProfile()
                    }
                }
            }
            NetmaxFloatingBar(
                selected = tab,
                onSelect = { tabIndex = NetmaxTab.entries.indexOf(it) },
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp, vertical = 18.dp),
                onAdminRequest = { showAdminGate = true },
            )
            if (controls.maintenance) {
                NetmaxMaintenanceOverlay(controls.maintenanceMessage)
            } else if (controls.forceUpdate && controls.minimumVersionCode > iad1tya.echo.music.BuildConfig.VERSION_CODE) {
                NetmaxForceUpdateOverlay(controls.updateUrl)
            }
            if (showAdminGate) {
                NetmaxAdminPasswordDialog(
                    onDismiss = { showAdminGate = false },
                    onGranted = {
                        showAdminGate = false
                        navController.navigate("netmax/admin")
                    },
                )
            }
        }
    }
}

@Composable
private fun NetmaxAnnouncementBanner(title: String, body: String) {
    NetmaxGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), shape = NetmaxSmallShape) {
        Row(modifier = Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = NetmaxRed.copy(alpha = 0.18f), shape = RoundedCornerShape(9.dp), modifier = Modifier.size(30.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Notifications, null, tint = NetmaxRed, modifier = Modifier.size(16.dp)) } }
            Column(modifier = Modifier.weight(1f).padding(start = 9.dp)) {
                if (title.isNotBlank()) Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                if (body.isNotBlank()) Text(body, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NetmaxModeHeader(onMusicMode: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = NetmaxRed, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(34.dp), shadowElevation = 9.dp) {
                Box(contentAlignment = Alignment.Center) { Text("N", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge) }
            }
            Spacer(Modifier.width(9.dp))
            Column {
                Row { Text("NET", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge); Text("MAX", color = NetmaxRed, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge) }
                Text("CINEMA MODE", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            }
        }
        Surface(color = NetmaxSurface, shape = RoundedCornerShape(18.dp), modifier = Modifier.border(1.dp, NetmaxBorder, RoundedCornerShape(18.dp)).clickable(onClick = onMusicMode)) {
            Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Movie, contentDescription = null, tint = NetmaxRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("MUSIC", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun NetmaxHome(viewModel: NetmaxViewModel, navController: NavController, continueWatching: List<NetmaxWatchRecord>, managedBanners: List<NetmaxBanner>, onSearch: () -> Unit) {
    val state by viewModel.home.collectAsStateWithLifecycle()
    when {
        state.loading && state.content == null -> NetmaxLoading()
        state.error != null && state.content == null -> NetmaxError(state.error.orEmpty(), onRetry = { viewModel.refreshHome() })
        else -> {
            val content = state.content ?: return
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                item {
                    Text("Your premium cinema", color = NetmaxMuted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    Text("What will you watch?", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 20.dp))
                    Surface(
                        color = Color(0xB01C1C1C),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).clickable(onClick = onSearch),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Search, null, tint = NetmaxMuted, modifier = Modifier.size(19.dp))
                            Text("Movies, series, people…", color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            Surface(color = NetmaxRed.copy(alpha = 0.2f), shape = CircleShape) { Icon(Icons.Outlined.Search, null, tint = NetmaxRed, modifier = Modifier.padding(7.dp).size(15.dp)) }
                        }
                    }
                    val heroItems = managedBanners.filter { it.isActive() }
                        .map { NetmaxHeroItem(it.media, it.imageOverrideUrl) }
                        .ifEmpty { content.trending.take(7).map { NetmaxHeroItem(it) } }
                    NetmaxHeroCarousel(heroItems, onOpen = { navController.openNetmaxDetails(it) })
                }
                if (continueWatching.any { it.progress < 0.96f }) {
                    netmaxContinueRow(continueWatching, navController)
                }
                netmaxRow("Trending now", content.trending, navController)
                netmaxRow("Recently added", content.recentlyAdded, navController)
                netmaxRow("Popular movies", content.popularMovies, navController)
                netmaxRow("Top rated", content.topRatedMovies, navController)
                netmaxRow("Latest series", content.popularSeries, navController)
                val viewedGenres = continueWatching.flatMap { it.media.genreIds }.groupingBy { it }.eachCount().keys
                val recommendations = (content.topRatedSeries + content.popularMovies)
                    .distinctBy { "${it.mediaType}-${it.id}" }
                    .sortedByDescending { candidate -> candidate.genreIds.count { it in viewedGenres } }
                netmaxRow(if (continueWatching.isEmpty()) "Recommended" else "Because you watched", recommendations, navController)
                item {
                    NetmaxSectionHeader("Genres", eyebrow = "EXPLORE", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(content.genres) { genre ->
                            Surface(color = NetmaxElevated, shape = RoundedCornerShape(13.dp)) {
                                Text(genre.name, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                        }
                    }
                }
                item {
                    NetmaxSectionHeader("Streaming services", eyebrow = "YOUR PLAYBACK", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item { NetmaxServicePill("Native", "HLS · MP4") }
                        item { NetmaxServicePill("Embedded", "In-app WebView") }
                        item { NetmaxServicePill("Offline", "Authorized sources") }
                    }
                }
                if (state.error != null) item { Text("Showing last available catalogue. Pull to refresh when your connection returns.", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(20.dp)) }
            }
        }
    }
}

@Composable
private fun NetmaxServicePill(name: String, detail: String) {
    NetmaxGlassCard(modifier = Modifier.width(154.dp).height(78.dp), shape = NetmaxSmallShape) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.Center) {
            Text(name, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(detail, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.netmaxContinueRow(
    records: List<NetmaxWatchRecord>,
    navController: NavController,
) {
    item {
        NetmaxSectionHeader("Continue watching", eyebrow = "PICK UP WHERE YOU LEFT OFF", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(records.filter { it.progress < 0.96f }, key = { "${it.media.mediaType}-${it.media.id}" }) { record ->
                NetmaxContinueCard(record, onOpen = { navController.openNetmaxDetails(record.media) })
            }
        }
    }
}

@Composable
private fun NetmaxContinueCard(record: NetmaxWatchRecord, onOpen: () -> Unit) {
    Column(modifier = Modifier.width(235.dp).clickable(onClick = onOpen)) {
        Box(modifier = Modifier.fillMaxWidth().height(132.dp).clip(NetmaxSmallShape).border(1.dp, NetmaxBorder.copy(alpha = 0.8f), NetmaxSmallShape).background(NetmaxElevated)) {
            NetmaxImage(record.media.backdropPath ?: record.media.posterPath, Modifier.fillMaxSize(), ContentScale.Crop)
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBA000000)))))
            Surface(color = Color.Black.copy(alpha = 0.58f), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.BottomStart).padding(9.dp)) {
                Text("${(record.progress * 100).toInt()}% watched", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
            }
            Box(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.24f))) {
                Box(modifier = Modifier.fillMaxWidth(record.progress).height(4.dp).background(NetmaxRed))
            }
        }
        Text(record.media.title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text("Resume your ${if (record.media.mediaType == NetmaxMediaType.TV) "series" else "movie"}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.netmaxRow(
    title: String,
    media: List<NetmaxMedia>,
    navController: NavController,
) {
    item {
        NetmaxSectionHeader(title = title, eyebrow = "NETMAX COLLECTION", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(media, key = { "${it.mediaType}-${it.id}" }) { item -> NetmaxPosterCard(item, onOpen = { navController.openNetmaxDetails(item) }) }
        }
    }
}

private data class NetmaxHeroItem(val media: NetmaxMedia, val imageOverrideUrl: String? = null)

@Composable
private fun NetmaxHeroCarousel(items: List<NetmaxHeroItem>, onOpen: (NetmaxMedia) -> Unit) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()
    LaunchedEffect(items.size) {
        while (isActive && items.size > 1) {
            delay(5_500)
            scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size) }
        }
    }
    Column {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(325.dp).padding(horizontal = 16.dp, vertical = 15.dp)) { page ->
            val hero = items[page]
            val item = hero.media
            Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)).clickable { onOpen(item) }.background(NetmaxElevated)) {
                NetmaxImage(path = hero.imageOverrideUrl ?: item.backdropPath ?: item.posterPath, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000), Color(0xF6000000)))))
                Surface(color = Color.Black.copy(alpha = 0.42f), shape = RoundedCornerShape(12.dp), modifier = Modifier.align(Alignment.TopEnd).padding(13.dp)) {
                    Text("${page + 1}/${items.size}", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(19.dp)) {
                    Surface(color = NetmaxRed, shape = RoundedCornerShape(7.dp)) { Text("NETMAX FEATURED", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) }
                    Spacer(Modifier.height(8.dp))
                    Text(item.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        NetmaxInfoPill("★ ${formatRating(item.voteAverage)}")
                        NetmaxInfoPill(if (item.mediaType == NetmaxMediaType.TV) "Series" else "Movie")
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(items.size) { index ->
                Surface(color = if (pagerState.currentPage == index) NetmaxRed else Color.White.copy(alpha = 0.28f), shape = RoundedCornerShape(6.dp), modifier = Modifier.padding(horizontal = 3.dp).width(if (pagerState.currentPage == index) 19.dp else 6.dp).height(6.dp)) {}
            }
        }
    }
}

@Composable
private fun NetmaxSearch(viewModel: NetmaxViewModel, navController: NavController) {
    val state by viewModel.search.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val trendingSearches by viewModel.trendingSearches.collectAsStateWithLifecycle()
    val home by viewModel.home.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    val genres = home.content?.genres.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            NetmaxSectionHeader("Search", eyebrow = "DISCOVER NETMAX", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { viewModel.updateSearch(it) },
                    modifier = Modifier.weight(1f),
                    leadingIcon = { Icon(Icons.Outlined.Search, null, tint = NetmaxMuted) },
                    placeholder = { Text("Movies, series, people…", color = NetmaxMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                Surface(color = if (showFilters) NetmaxRed else NetmaxSurface, shape = RoundedCornerShape(15.dp), modifier = Modifier.padding(start = 9.dp).size(52.dp).border(1.dp, NetmaxBorder, RoundedCornerShape(15.dp)).clickable { showFilters = !showFilters }) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, "Filters", tint = Color.White) }
                }
            }
            if (state.query.isNotBlank()) {
                Text(
                    buildString {
                        append(if (state.results.size == 1) "1 result" else "${state.results.size} results")
                        if (state.filters.type != NetmaxSearchType.ALL) append(" · ${state.filters.type.name.lowercase().replaceFirstChar { it.titlecase() }}")
                        if (state.filters.genreId != null) append(" · filter active")
                    },
                    color = NetmaxMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            when {
                state.loading -> NetmaxLoading()
                state.error != null -> NetmaxError(state.error.orEmpty(), onRetry = { viewModel.updateSearch(state.query) })
                state.query.isBlank() -> NetmaxSearchDiscovery(
                    recent = recentSearches,
                    trending = trendingSearches,
                    onSearch = { viewModel.updateSearch(it) },
                    onClearRecent = viewModel::clearSearchHistory,
                )
                state.results.isEmpty() -> NetmaxEmpty(Icons.Outlined.Search, "No matching titles", "Try a shorter title or adjust your filters.")
                else -> LazyColumn(contentPadding = PaddingValues(vertical = 18.dp, bottom = 112.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.results, key = { "${it.mediaType}-${it.id}" }) { item -> NetmaxSearchItem(item, onOpen = { navController.openNetmaxDetails(item) }) }
                }
            }
        }
        if (showFilters) {
            NetmaxSearchFilterSheet(
                filters = state.filters,
                genres = genres,
                onChange = viewModel::updateSearchFilters,
                onClose = { showFilters = false },
            )
        }
    }
}

@Composable
private fun NetmaxSearchDiscovery(
    recent: List<String>,
    trending: List<String>,
    onSearch: (String) -> Unit,
    onClearRecent: () -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(top = 22.dp, bottom = 112.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (recent.isNotEmpty()) {
            item {
                NetmaxSectionHeader("Recent searches", eyebrow = "YOUR HISTORY", action = "Clear", onAction = onClearRecent, modifier = Modifier.padding(bottom = 4.dp))
            }
            items(recent, key = { "recent-$it" }) { term -> NetmaxQueryRow(term, false) { onSearch(term) } }
        }
        item { NetmaxSectionHeader("Trending searches", eyebrow = "POPULAR NOW", modifier = Modifier.padding(top = if (recent.isEmpty()) 0.dp else 18.dp, bottom = 4.dp)) }
        if (trending.isEmpty()) {
            item { Text("Trending searches will load when NETMAX connects to TMDB.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall) }
        } else {
            items(trending, key = { "trending-$it" }) { term -> NetmaxQueryRow(term, true) { onSearch(term) } }
        }
    }
}

@Composable
private fun NetmaxQueryRow(term: String, trending: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(NetmaxSmallShape).border(1.dp, NetmaxBorder.copy(alpha = 0.7f), NetmaxSmallShape).background(NetmaxSurface).clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (trending) Icons.Outlined.Movie else Icons.Outlined.Search, null, tint = if (trending) NetmaxRed else NetmaxMuted, modifier = Modifier.size(18.dp))
        Text(term, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Search", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun NetmaxSearchFilterSheet(
    filters: NetmaxSearchFilters,
    genres: List<iad1tya.echo.music.netmax.data.TmdbGenreDto>,
    onChange: (NetmaxSearchFilters) -> Unit,
    onClose: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)).clickable(onClick = onClose)) {
        NetmaxGlassCard(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(26.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Search filters", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text("Refine your NETMAX discovery", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { onChange(NetmaxSearchFilters()); onClose() }) { Text("Reset", color = NetmaxRed) }
                }
                Text("TYPE", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 7.dp)) {
                    NetmaxSearchType.entries.forEach { type ->
                        FilterChip(selected = filters.type == type, onClick = { onChange(filters.copy(type = type)) }, label = { Text(if (type == NetmaxSearchType.ALL) "Everything" else if (type == NetmaxSearchType.TV) "Series" else "Movies") })
                    }
                }
                Text("GENRE", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filters.genreId == null, onClick = { onChange(filters.copy(genreId = null)) }, label = { Text("All") })
                    genres.take(10).forEach { genre -> FilterChip(selected = filters.genreId == genre.id, onClick = { onChange(filters.copy(genreId = genre.id)) }, label = { Text(genre.name) }) }
                }
                Text("YEAR", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 7.dp)) {
                    listOf<String?>(null, "2026", "2025", "2024", "2023", "2022").forEach { year -> FilterChip(selected = filters.year == year, onClick = { onChange(filters.copy(year = year)) }, label = { Text(year ?: "Any") }) }
                }
                Text("LANGUAGE", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 7.dp)) {
                    listOf(null to "Any", "en" to "English", "hi" to "Hindi", "ja" to "Japanese", "ko" to "Korean").forEach { (code, label) -> FilterChip(selected = filters.language == code, onClick = { onChange(filters.copy(language = code)) }, label = { Text(label) }) }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) { Text("Include adult titles", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); Text("Use only on age-appropriate accounts", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall) }
                    Switch(checked = filters.includeAdult, onCheckedChange = { onChange(filters.copy(includeAdult = it)) })
                }
                Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("Show results") }
            }
        }
    }
}

@Composable
private fun NetmaxFavorites(viewModel: NetmaxViewModel, navController: NavController) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    if (favorites.isEmpty()) {
        NetmaxEmpty(icon = Icons.Outlined.Favorite, title = "Your list is waiting", text = "Save movies and series from their detail page. Your list is kept locally in this first native NETMAX module.")
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("My List", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 4.dp)) }
            items(favorites, key = { "${it.mediaType}-${it.id}" }) { item -> NetmaxSearchItem(item, onOpen = { navController.openNetmaxDetails(item) }) }
        }
    }
}

@Composable
private fun NetmaxDownloads(navController: NavController) {
    val context = LocalContext.current
    val downloads by NetmaxDownloadManager.observe(context.applicationContext).collectAsStateWithLifecycle()
    val downloadSettings by NetmaxDownloadSettingsStore.observe(context.applicationContext).collectAsStateWithLifecycle()
    val completedBytes = remember(downloads) { NetmaxDownloadManager.completedStorageBytes(context.applicationContext) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            NetmaxSectionHeader("Downloads", eyebrow = "OFFLINE LIBRARY", modifier = Modifier.padding(bottom = 2.dp))
            NetmaxGlassCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = NetmaxSmallShape) {
                Column(modifier = Modifier.padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${formatBytes(completedBytes)} stored offline", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("${downloads.count { it.status == NetmaxDownloadStatus.COMPLETED }} completed · ${downloads.size} total", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(checked = downloadSettings.wifiOnly, onCheckedChange = { NetmaxDownloadSettingsStore.update(context.applicationContext, NetmaxDownloadSettings(wifiOnly = it)) })
                    }
                    Text("Wi‑Fi only", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                    if (downloads.isNotEmpty()) {
                        Row(modifier = Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { NetmaxDownloadManager.clearCompleted(context.applicationContext) }) { Text("Clear completed", color = NetmaxRed) }
                            TextButton(onClick = { NetmaxDownloadManager.clearAll(context.applicationContext) }) { Text("Clear all", color = NetmaxMuted) }
                        }
                    }
                }
            }
        }
        if (downloads.isEmpty()) {
            item { NetmaxEmpty(icon = Icons.Outlined.Download, title = "Offline library is empty", text = "Choose an authorized download source from a NETMAX title to watch it later.") }
        } else {
            items(downloads, key = { it.id }) { record ->
                NetmaxDownloadRow(
                    record = record,
                    onPause = { NetmaxDownloadManager.pause(context.applicationContext, record.id) },
                    onResume = { NetmaxDownloadManager.resume(context.applicationContext, record.id) },
                    onRetry = { NetmaxDownloadManager.retry(context.applicationContext, record.id) },
                    onCancel = { NetmaxDownloadManager.cancel(context.applicationContext, record.id) },
                    onPlayOffline = { navController.openNetmaxOfflinePlayer(record) },
                )
            }
        }
    }
}

@Composable
private fun NetmaxDownloadRow(
    record: NetmaxDownloadRecord,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onPlayOffline: () -> Unit,
) {
    val progress = if (record.totalBytes > 0L) (record.downloadedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    Surface(color = NetmaxSurface, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth().border(1.dp, NetmaxBorder.copy(alpha = 0.72f), RoundedCornerShape(17.dp))) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.title, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${record.quality} · ${record.sourceName} · ${record.fileSizeLabel}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                }
                Surface(color = NetmaxElevated, shape = RoundedCornerShape(9.dp)) { Text(record.status.name.lowercase().replaceFirstChar { it.titlecase() }, color = if (record.status == NetmaxDownloadStatus.FAILED) NetmaxRed else Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) }
            }
            androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 13.dp), color = NetmaxRed, trackColor = NetmaxElevated)
            val speed = if (record.bytesPerSecond > 0L) " · ${formatBytes(record.bytesPerSecond)}/s" else ""
            val remaining = if (record.totalBytes > 0L && record.bytesPerSecond > 0L) " · ${formatRemaining((record.totalBytes - record.downloadedBytes) / record.bytesPerSecond)} left" else ""
            Text("${formatBytes(record.downloadedBytes)} / ${if (record.totalBytes > 0L) formatBytes(record.totalBytes) else "Unknown"}$speed$remaining", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (record.status) {
                    NetmaxDownloadStatus.DOWNLOADING -> TextButton(onClick = onPause) { Text("Pause", color = NetmaxRed) }
                    NetmaxDownloadStatus.PAUSED, NetmaxDownloadStatus.QUEUED -> TextButton(onClick = onResume) { Text("Resume", color = NetmaxRed) }
                    NetmaxDownloadStatus.FAILED -> TextButton(onClick = onRetry) { Text("Retry", color = NetmaxRed) }
                    NetmaxDownloadStatus.COMPLETED -> {
                        Text("Ready offline", color = NetmaxSuccess, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(8.dp))
                        TextButton(onClick = onPlayOffline) { Text("Play offline", color = NetmaxRed) }
                    }
                }
                if (record.status != NetmaxDownloadStatus.COMPLETED) TextButton(onClick = onCancel) { Text("Cancel", color = NetmaxMuted) }
            }
            if (record.error != null) Text(record.error, color = NetmaxRed, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun NetmaxProfile() {
    val context = LocalContext.current
    val provider = remember { NetmaxAuth.provider(context.applicationContext) }
    val user by provider.user.collectAsStateWithLifecycle()
    var showAuth by remember { mutableStateOf(false) }
    val authScope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Profile & settings", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        Text("NETMAX PERSONAL SPACE", color = NetmaxRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 3.dp))
        Spacer(Modifier.height(17.dp))
        NetmaxGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = NetmaxRed.copy(alpha = 0.18f), shape = CircleShape, modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center) { Text((user?.displayName ?: user?.email ?: "G").take(1).uppercase(), color = NetmaxRed, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black) } }
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(user?.displayName ?: if (provider.isAvailable) "Guest viewer" else "GMS build required", color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    Text(user?.email ?: if (provider.isAvailable) "Sign in to sync your NETMAX data" else "Firebase cloud login unavailable in FOSS build", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
                }
                if (user == null) Button(onClick = { showAuth = true }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed)) { Text("Sign in") }
                else TextButton(onClick = { authScope.launch { provider.signOut() } }) { Text("Log out", color = NetmaxRed) }
            }
        }
        NetmaxGlassCard(modifier = Modifier.fillMaxWidth().padding(top = 13.dp)) {
            Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 5.dp)) {
                NetmaxSetting("Theme", "Pure Black")
                NetmaxSetting("Streaming quality", "Auto")
                NetmaxSetting("Subtitle preference", "English")
                NetmaxSetting("Cloud sync", if (user == null) "Off" else "Connected")
                NetmaxSetting("Data source", "TMDB metadata")
            }
        }
        NetmaxGlassCard(modifier = Modifier.fillMaxWidth().padding(top = 13.dp), shape = NetmaxSmallShape) {
            Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = NetmaxRed.copy(alpha = 0.16f), shape = RoundedCornerShape(11.dp), modifier = Modifier.size(35.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, null, tint = NetmaxRed, modifier = Modifier.size(18.dp)) } }
                Text("NETMAX identity, favourites and watch progress sync only after Firebase GMS sign-in.", color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 10.dp).weight(1f))
            }
        }
    }
    if (showAuth) NetmaxAuthDialog(provider = provider, onDismiss = { showAuth = false })
}
@Composable
private fun NetmaxSetting(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(value, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(color = NetmaxBorder.copy(alpha = 0.75f))
}

@Composable
private fun NetmaxPosterCard(media: NetmaxMedia, onOpen: () -> Unit) {
    Column(modifier = Modifier.width(142.dp).clickable(onClick = onOpen)) {
        Box(modifier = Modifier.fillMaxWidth().height(207.dp).clip(RoundedCornerShape(17.dp)).border(1.dp, NetmaxBorder.copy(alpha = 0.7f), RoundedCornerShape(17.dp)).background(NetmaxElevated)) {
            NetmaxImage(media.posterPath, Modifier.fillMaxSize(), ContentScale.Crop)
            Surface(color = Color(0xBD000000), shape = RoundedCornerShape(7.dp), modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                Text("★ ${formatRating(media.voteAverage)}", color = Color(0xFFF3D36B), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }
        Text(media.title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        Text("${yearOf(media.releaseDate)} · ${if (media.mediaType == NetmaxMediaType.TV) "Series" else "Movie"}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun NetmaxSearchItem(media: NetmaxMedia, onOpen: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(NetmaxSmallShape).border(1.dp, NetmaxBorder.copy(alpha = 0.7f), NetmaxSmallShape).background(NetmaxSurface).clickable(onClick = onOpen).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(58.dp).height(78.dp).clip(RoundedCornerShape(10.dp)).background(NetmaxElevated)) { NetmaxImage(media.posterPath, Modifier.fillMaxSize(), ContentScale.Crop) }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(media.title, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${yearOf(media.releaseDate)} · ${if (media.mediaType == NetmaxMediaType.TV) "Series" else "Movie"} · ★ ${formatRating(media.voteAverage)}", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            Text(media.overview, color = NetmaxMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        Icon(Icons.Outlined.PlayArrow, null, tint = NetmaxRed)
    }
}

@Composable
internal fun NetmaxImage(path: String?, modifier: Modifier, contentScale: ContentScale) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context).data(path?.let { if (it.startsWith("https://") || it.startsWith("http://")) it else "$ImageBaseUrl${if (it.contains("backdrop")) "w780" else "w500"}$it" }).memoryCachePolicy(CachePolicy.ENABLED).diskCachePolicy(CachePolicy.ENABLED).crossfade(true).build(),
        contentDescription = null,
        modifier = modifier,
        contentScale = contentScale,
    )
}

@Composable
private fun NetmaxFloatingBar(
    selected: NetmaxTab,
    onSelect: (NetmaxTab) -> Unit,
    modifier: Modifier = Modifier,
    onAdminRequest: () -> Unit,
) {
    Surface(
        color = Color(0xEF1B1B1B),
        contentColor = Color.White,
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 18.dp,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth().height(64.dp).border(1.dp, NetmaxBorder.copy(alpha = 0.95f), RoundedCornerShape(30.dp)),
    ) {
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            NetmaxTab.entries.forEach { tab ->
                val icon = when (tab) {
                    NetmaxTab.HOME -> Icons.Outlined.Home
                    NetmaxTab.SEARCH -> Icons.Outlined.Search
                    NetmaxTab.LIST -> Icons.Outlined.Favorite
                    NetmaxTab.DOWNLOADS -> Icons.Outlined.Download
                    NetmaxTab.PROFILE -> Icons.Outlined.Person
                }
                val active = tab == selected
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                        .netmaxTabGesture(tab, onSelect, onAdminRequest)
                        .padding(vertical = 6.dp),
                ) {
                    Surface(color = if (active) NetmaxRed else Color.Transparent, shape = CircleShape) {
                        Icon(icon, contentDescription = tab.label, tint = Color.White, modifier = Modifier.padding(6.dp).size(18.dp))
                    }
                    Text(tab.label, color = if (active) Color.White else NetmaxMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

private fun Modifier.netmaxTabGesture(
    tab: NetmaxTab,
    onSelect: (NetmaxTab) -> Unit,
    onAdminRequest: () -> Unit,
): Modifier = pointerInput(tab) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        if (tab != NetmaxTab.HOME) {
            waitForUpOrCancellation()?.let { onSelect(tab) }
        } else {
            val releasedBeforeAdminGesture = withTimeoutOrNull(5_000L) { waitForUpOrCancellation() }
            if (releasedBeforeAdminGesture == null) {
                onAdminRequest()
                waitForUpOrCancellation()
            } else {
                onSelect(tab)
            }
        }
    }
}

@Composable
private fun NetmaxLoading() = NetmaxLoadingSkeleton()

@Composable
private fun NetmaxError(message: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.Movie, null, tint = NetmaxRed, modifier = Modifier.size(45.dp))
        Text("NETMAX needs a moment", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
        Text(message, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 7.dp))
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.padding(top = 18.dp)) { Text("Try again") }
    }
}

@Composable
private fun NetmaxEmpty(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String) {
    Column(modifier = Modifier.fillMaxSize().padding(35.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = Color(0x33E50914), shape = CircleShape, modifier = Modifier.size(80.dp)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = NetmaxRed, modifier = Modifier.size(35.dp)) } }
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 15.dp))
        Text(text, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 7.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun NetmaxMaintenanceOverlay(message: String) {
    Surface(color = Color(0xFA000000), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(34.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = NetmaxRed.copy(alpha = 0.16f), shape = RoundedCornerShape(26.dp), modifier = Modifier.size(84.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, null, tint = NetmaxRed, modifier = Modifier.size(38.dp)) } }
            Text("We’ll be right back", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
            Text(message, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun NetmaxForceUpdateOverlay(updateUrl: String) {
    Surface(color = Color(0xFA000000), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(34.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = NetmaxRed.copy(alpha = 0.16f), shape = RoundedCornerShape(26.dp), modifier = Modifier.size(84.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Download, null, tint = NetmaxRed, modifier = Modifier.size(38.dp)) } }
            Text("Update required", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
            Text(if (updateUrl.isBlank()) "A newer NETMAX version is required. Contact the app administrator for the update link." else "Install the latest NETMAX version to continue.", color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun NavController.openNetmaxDetails(media: NetmaxMedia) {
    navigate("netmax/details/${media.mediaType.name.lowercase(Locale.US)}/${media.id}")
}

@Composable
fun NetmaxDetailsScreen(navController: NavController, mediaType: NetmaxMediaType, id: Long) {
    var state by remember { mutableStateOf<NetmaxDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    val viewModel: NetmaxViewModel = viewModel()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val controls by NetmaxRuntimeControlsStore.observe(context.applicationContext).collectAsStateWithLifecycle()
    LaunchedEffect(id, mediaType) {
        loading = true
        runCatching { TmdbRepository.instance.details(id, mediaType) }
            .onSuccess { state = it }
            .onFailure { error = it.message ?: "Could not load this title." }
        loading = false
    }
    when {
        loading -> NetmaxLoading()
        state == null -> NetmaxError(error.orEmpty(), onRetry = { navController.popBackStack() })
        else -> {
            val detail = state ?: return
            val isFavorite = favorites.any { it.id == detail.media.id && it.mediaType == detail.media.mediaType }
            LazyColumn(modifier = Modifier.fillMaxSize().background(NetmaxBlack), contentPadding = PaddingValues(bottom = 34.dp)) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(320.dp).background(NetmaxElevated)) {
                        NetmaxImage(detail.media.backdropPath ?: detail.media.posterPath, Modifier.fillMaxSize(), ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x88000000), NetmaxBlack))))
                        IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.align(Alignment.TopStart).padding(16.dp).background(Color(0xB6000000), CircleShape)) { Icon(Icons.Outlined.Home, "Back", tint = Color.White) }
                        Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp).offset(y = 47.dp).width(112.dp).height(164.dp).clip(NetmaxSmallShape).border(1.dp, Color.White.copy(alpha = 0.25f), NetmaxSmallShape).background(NetmaxElevated)) {
                            NetmaxImage(detail.media.posterPath, Modifier.fillMaxSize(), ContentScale.Crop)
                        }
                    }
                }
                item {
                    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 63.dp)) {
                        Text(detail.media.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            NetmaxInfoPill(yearOf(detail.media.releaseDate))
                            NetmaxInfoPill(runtime(detail.runtimeMinutes))
                            NetmaxInfoPill("★ ${formatRating(detail.media.voteAverage)}")
                        }
                        if (!detail.tagline.isNullOrBlank()) Text("“${detail.tagline}”", color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 13.dp))
                        Row(modifier = Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(onClick = { NetmaxWatchHistoryStore.markStarted(context.applicationContext, detail.media); navController.openNetmaxServerSelection(detail.media.title, detail.media.mediaType, detail.media.id) }, enabled = controls.streamingEnabled, colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed), modifier = Modifier.weight(1.15f)) { Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("Play") }
                            Button(onClick = { navController.openNetmaxDownloadSelection(detail.media.title, detail.media.mediaType, detail.media.id) }, enabled = controls.downloadsEnabled, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(3.dp)); Text("Download") }
                        }
                        Row(modifier = Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(onClick = { viewModel.toggleFavorite(detail.media) }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Favorite, null, tint = if (isFavorite) NetmaxRed else Color.White); Spacer(Modifier.width(4.dp)); Text(if (isFavorite) "Saved" else "My List") }
                            Button(onClick = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Discover ${detail.media.title} on NETMAX") }, "Share NETMAX title")) }, colors = ButtonDefaults.buttonColors(containerColor = NetmaxElevated), modifier = Modifier.weight(1f)) { Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(4.dp)); Text("Share") }
                        }
                        if (detail.trailer != null) {
                            TextButton(onClick = { detail.trailer.let { trailer -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${trailer.key}"))) } }, modifier = Modifier.padding(top = 5.dp)) { Text("Watch official trailer", color = NetmaxRed) }
                        }
                        if (detail.media.mediaType == NetmaxMediaType.TV) {
                            TextButton(onClick = { navController.openNetmaxEpisodes(detail.media.id, detail.media.title) }, modifier = Modifier.padding(top = 2.dp)) { Text("Browse seasons & episodes", color = NetmaxRed) }
                        }
                        NetmaxSectionHeader("Overview", eyebrow = "STORY", modifier = Modifier.padding(top = 27.dp, bottom = 8.dp))
                        Text(detail.media.overview.ifBlank { "No overview is available." }, color = NetmaxMuted, style = MaterialTheme.typography.bodyMedium)
                        if (detail.genres.isNotEmpty()) {
                            Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                detail.genres.take(4).forEach { genre -> NetmaxInfoPill(genre.name) }
                            }
                        }
                    }
                }
                item { NetmaxCastSection(detail.cast) }
                item { NetmaxPeopleSection("Crew", detail.crew.map { it.name to it.job.orEmpty() }) }
                item {
                    if (detail.similar.isNotEmpty()) {
                        NetmaxSectionHeader("More like this", eyebrow = "KEEP WATCHING", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 25.dp, bottom = 12.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(detail.similar) { item -> NetmaxPosterCard(item, onOpen = { navController.openNetmaxDetails(item) }) } }
                    }
                }
                item {
                    Text("Playback is enabled only when your NETMAX Firebase catalogue attaches an authorized source. TMDB is used for metadata, images, cast and trailers—not movie files.", color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(20.dp))
                }
            }
        }
    }
}

@Composable
private fun NetmaxCastSection(cast: List<iad1tya.echo.music.netmax.data.TmdbPersonDto>) {
    if (cast.isEmpty()) return
    Column(modifier = Modifier.padding(top = 18.dp)) {
        NetmaxSectionHeader("Cast", eyebrow = "ON SCREEN", modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            items(cast.take(14), key = { it.id }) { person ->
                Column(modifier = Modifier.width(86.dp)) {
                    Box(modifier = Modifier.width(86.dp).height(104.dp).clip(NetmaxSmallShape).border(1.dp, NetmaxBorder, NetmaxSmallShape).background(NetmaxElevated)) {
                        NetmaxImage(person.profilePath, Modifier.fillMaxSize(), ContentScale.Crop)
                    }
                    Text(person.name, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                    Text(person.character.orEmpty(), color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun NetmaxPeopleSection(title: String, people: List<Pair<String, String>>) {
    if (people.isEmpty()) return
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        NetmaxSectionHeader(title, eyebrow = "CREDITS", modifier = Modifier.padding(bottom = 8.dp))
        people.take(8).forEach { (name, role) ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(role, color = NetmaxMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp))
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format(Locale.US, "%.1f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
    else -> "$bytes B"
}
private fun formatRemaining(seconds: Long): String = if (seconds < 60) "${seconds}s" else "${seconds / 60}m ${seconds % 60}s"
private fun formatRating(value: Double): String = String.format(Locale.US, "%.1f", value)
private fun yearOf(value: String): String = value.take(4).ifBlank { "—" }
private fun runtime(minutes: Int?): String = if (minutes == null || minutes <= 0) "—" else "${minutes / 60}h ${minutes % 60}m"
