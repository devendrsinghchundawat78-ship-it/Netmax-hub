

package iad1tya.echo.music.ui.screens

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import iad1tya.echo.music.constants.DarkModeKey
import iad1tya.echo.music.constants.PureBlackKey
import iad1tya.echo.music.ui.screens.artist.ArtistAlbumsScreen
import iad1tya.echo.music.ui.screens.artist.ArtistItemsScreen
import iad1tya.echo.music.ui.screens.artist.ArtistScreen
import iad1tya.echo.music.ui.screens.artist.ArtistSongsScreen
import iad1tya.echo.music.ui.screens.equalizer.EqScreen
import iad1tya.echo.music.ui.screens.library.LibraryScreen
import iad1tya.echo.music.ui.screens.library.LocalSongScreen
import iad1tya.echo.music.ui.screens.playlist.AutoPlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.CachePlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.LocalPlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.OnlinePlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.TopPlaylistScreen
import iad1tya.echo.music.ui.screens.search.OnlineSearchResult
import iad1tya.echo.music.ui.screens.search.SearchScreen
import iad1tya.echo.music.ui.screens.settings.AboutScreen
import iad1tya.echo.music.ui.screens.settings.AppearanceSettings
import iad1tya.echo.music.ui.screens.settings.GlassEffectSettings
import iad1tya.echo.music.ui.screens.settings.BackupAndRestore
import iad1tya.echo.music.ui.screens.settings.ContentSettings
import iad1tya.echo.music.ui.screens.settings.UptimeScreen
import iad1tya.echo.music.ui.screens.settings.DarkMode
import iad1tya.echo.music.ui.screens.settings.PlayerSettings
import iad1tya.echo.music.ui.screens.settings.PrivacySettings
import iad1tya.echo.music.ui.screens.settings.RomanizationSettings
import iad1tya.echo.music.ui.screens.settings.SettingsScreen
import iad1tya.echo.music.ui.screens.settings.EchoExtractorSettings
import iad1tya.echo.music.ui.screens.settings.AccountSettingsScreen
import iad1tya.echo.music.ui.screens.settings.StorageSettings
import iad1tya.echo.music.ui.screens.settings.ThemeScreen
import iad1tya.echo.music.ui.screens.settings.AiSettings
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.ui.NetmaxAdminScreen
import iad1tya.echo.music.netmax.ui.NetmaxDetailsScreen
import iad1tya.echo.music.netmax.ui.NetmaxEpisodesScreen
import iad1tya.echo.music.netmax.ui.NetmaxScreen
import iad1tya.echo.music.netmax.ui.NetmaxDownloadSelectionScreen
import iad1tya.echo.music.netmax.ui.NetmaxNativePlayerScreen
import iad1tya.echo.music.netmax.ui.NetmaxServerSelectionScreen
import iad1tya.echo.music.netmax.ui.NetmaxWebPlayerScreen
import iad1tya.echo.music.netmax.ui.fromNetmaxRouteValue

import iad1tya.echo.music.ui.screens.settings.integrations.ListenTogetherSettings
import iad1tya.echo.music.ui.screens.recognition.RecognitionScreen
import iad1tya.echo.music.ui.screens.recognition.RecognitionHistoryScreen
import iad1tya.echo.music.ui.screens.settings.UpdateSettings
import iad1tya.echo.music.echomusic.updater.UpdateScreen
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.echomusic.changelog.ChangelogScreen
import iad1tya.echo.music.echomusic.commitscreen.CommitScreen
import iad1tya.echo.music.ui.screens.equalizer.axion.AxionEqScreen
import iad1tya.echo.music.ui.screens.ambient.AmbientModeScreen

@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
    navController: NavHostController,
    scrollBehavior: TopAppBarScrollBehavior,
    activity: Activity,
    snackbarHostState: SnackbarHostState
) {
    composable(Screens.Home.route) {
        HomeScreen(navController = navController, snackbarHostState = snackbarHostState)
    }

    composable("settings/echo_extractor") {
        EchoExtractorSettings(navController, scrollBehavior)
    }

    composable("settings/echo_extractor") {
        EchoExtractorSettings(navController, scrollBehavior)
    }

    composable("settings/echo_extractor") {
        EchoExtractorSettings(navController, scrollBehavior)
    }

    composable(Screens.Search.route) {
        val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
        val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
        val isSystemInDarkTheme = isSystemInDarkTheme()
        val useDarkTheme = remember(darkTheme, isSystemInDarkTheme) {
            if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
        }
        val pureBlack = remember(pureBlackEnabled, useDarkTheme) {
            pureBlackEnabled && useDarkTheme
        }
        SearchScreen(
            navController = navController,
            pureBlack = pureBlack
        )
    }

    composable(Screens.Library.route) {
        LibraryScreen(navController)
    }

    // Native Kotlin/Compose NETMAX mode. It is intentionally a route in the same
    // NavHost so Echoora audio playback and its existing library remain untouched.
    composable(Screens.Netmax.route) {
        NetmaxScreen(navController)
    }

    composable(
        route = "netmax/details/{mediaType}/{mediaId}",
        arguments = listOf(
            navArgument("mediaType") { type = NavType.StringType },
            navArgument("mediaId") { type = NavType.LongType },
        ),
    ) { entry ->
        val type = if (entry.arguments?.getString("mediaType") == "tv") NetmaxMediaType.TV else NetmaxMediaType.MOVIE
        NetmaxDetailsScreen(navController, type, entry.arguments?.getLong("mediaId") ?: 0L)
    }

    composable(
        route = "netmax/episodes/{showId}/{title}",
        arguments = listOf(
            navArgument("showId") { type = NavType.LongType },
            navArgument("title") { type = NavType.StringType },
        ),
    ) { entry ->
        NetmaxEpisodesScreen(
            navController = navController,
            showId = entry.arguments?.getLong("showId") ?: 0L,
            title = entry.arguments?.getString("title")?.fromNetmaxRouteValue().orEmpty(),
        )
    }

    composable(
        route = "netmax/servers/{mediaType}/{mediaId}/{title}",
        arguments = listOf(
            navArgument("mediaType") { type = NavType.StringType },
            navArgument("mediaId") { type = NavType.LongType },
            navArgument("title") { type = NavType.StringType },
        ),
    ) { entry ->
        val type = if (entry.arguments?.getString("mediaType") == "tv") NetmaxMediaType.TV else NetmaxMediaType.MOVIE
        NetmaxServerSelectionScreen(
            navController = navController,
            title = entry.arguments?.getString("title")?.fromNetmaxRouteValue().orEmpty(),
            mediaType = type,
            mediaId = entry.arguments?.getLong("mediaId") ?: 0L,
        )
    }

    composable(
        route = "netmax/download-options/{mediaType}/{mediaId}/{title}",
        arguments = listOf(
            navArgument("mediaType") { type = NavType.StringType },
            navArgument("mediaId") { type = NavType.LongType },
            navArgument("title") { type = NavType.StringType },
        ),
    ) { entry ->
        val type = if (entry.arguments?.getString("mediaType") == "tv") NetmaxMediaType.TV else NetmaxMediaType.MOVIE
        NetmaxDownloadSelectionScreen(
            navController = navController,
            title = entry.arguments?.getString("title")?.fromNetmaxRouteValue().orEmpty(),
            mediaType = type,
            mediaId = entry.arguments?.getLong("mediaId") ?: 0L,
        )
    }

    composable("netmax/admin") {
        NetmaxAdminScreen(navController)
    }

    composable(
        route = "netmax/player/{mode}/{mediaType}/{mediaId}/{title}/{source}/{fallbacks}/{nextTitle}/{nextSource}",
        arguments = listOf(
            navArgument("mode") { type = NavType.StringType },
            navArgument("mediaType") { type = NavType.StringType },
            navArgument("mediaId") { type = NavType.LongType },
            navArgument("title") { type = NavType.StringType },
            navArgument("source") { type = NavType.StringType },
            navArgument("fallbacks") { type = NavType.StringType },
            navArgument("nextTitle") { type = NavType.StringType },
            navArgument("nextSource") { type = NavType.StringType },
        ),
    ) { entry ->
        val mode = entry.arguments?.getString("mode")
        val type = entry.arguments?.getString("mediaType").orEmpty()
        val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
        val title = entry.arguments?.getString("title")?.fromNetmaxRouteValue().orEmpty()
        val source = entry.arguments?.getString("source")?.fromNetmaxRouteValue().orEmpty()
        val fallbacks = entry.arguments?.getString("fallbacks")?.fromNetmaxRouteValue()?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
        val nextTitle = entry.arguments?.getString("nextTitle")?.fromNetmaxRouteValue().orEmpty()
        val nextSource = entry.arguments?.getString("nextSource")?.fromNetmaxRouteValue().orEmpty()
        if (mode == "web") {
            NetmaxWebPlayerScreen(navController, title, source)
        } else {
            NetmaxNativePlayerScreen(navController, title, type, mediaId, source, fallbacks, nextTitle, nextSource)
        }
    }

    composable(Screens.ListenTogether.route) {
        ListenTogetherScreen(navController, showTopBar = false)
    }

    composable(
        route = "listen_together_from_topbar",
    ) {
        ListenTogetherScreen(navController, showTopBar = true)
    }

    composable("listen_together/chat") {
        CommentTogetherScreen(navController)
    }

    composable("history") {
        HistoryScreen(navController)
    }

    composable("ambient_mode") {
        AmbientModeScreen(navController)
    }

    composable("local_songs") {
        LocalSongScreen(navController)
    }

    composable("stats") {
        StatsScreen(navController)
    }

    composable("mood_and_genres") {
        MoodAndGenresScreen(navController, scrollBehavior)
    }

    composable("account") {
        AccountScreen(navController, scrollBehavior)
    }

    composable("new_release") {
        NewReleaseScreen(navController, scrollBehavior)
    }

    composable("charts_screen") {
        ChartsScreen(navController)
    }

    composable(
        route = "browse/{browseId}",
        arguments = listOf(
            navArgument("browseId") {
                type = NavType.StringType
            }
        )
    ) {
        BrowseScreen(
            navController,
            scrollBehavior,
            it.arguments?.getString("browseId")
        )
    }

    composable(
        route = "search/{query}",
        arguments = listOf(
            navArgument("query") {
                type = NavType.StringType
            },
        ),
        enterTransition = {
            fadeIn(tween(250))
        },
        exitTransition = {
            if (targetState.destination.route?.startsWith("search/") == true) {
                fadeOut(tween(200))
            } else {
                fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
            }
        },
        popEnterTransition = {
            if (initialState.destination.route?.startsWith("search/") == true) {
                fadeIn(tween(250))
            } else {
                fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
            }
        },
        popExitTransition = {
            fadeOut(tween(200))
        },
    ) {
        OnlineSearchResult(navController)
    }

    composable(
        route = "album/{albumId}",
        arguments = listOf(
            navArgument("albumId") {
                type = NavType.StringType
            },
        ),
    ) {
        AlbumScreen(navController, scrollBehavior)
    }

    composable(
        route = "artist/{artistId}",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistScreen(navController, scrollBehavior)
    }

    composable(
        route = "artist/{artistId}/songs",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistSongsScreen(navController, scrollBehavior)
    }

    composable(
        route = "artist/{artistId}/albums",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            }
        )
    ) {
        ArtistAlbumsScreen(navController, scrollBehavior)
    }

    composable(
        route = "artist/{artistId}/items?browseId={browseId}?params={params}",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) {
        ArtistItemsScreen(navController, scrollBehavior)
    }

    composable(
        route = "online_playlist/{playlistId}",
        arguments = listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        OnlinePlaylistScreen(navController, scrollBehavior)
    }

    composable(
        route = "local_playlist/{playlistId}",
        arguments = listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        LocalPlaylistScreen(navController, scrollBehavior)
    }

    composable(
        route = "auto_playlist/{playlist}",
        arguments = listOf(
            navArgument("playlist") {
                type = NavType.StringType
            },
        ),
    ) {
        AutoPlaylistScreen(navController, scrollBehavior)
    }

    composable(
        route = "cache_playlist/{playlist}",
        arguments = listOf(
            navArgument("playlist") {
                type = NavType.StringType
            },
        ),
    ) {
        CachePlaylistScreen(navController, scrollBehavior)
    }

    composable(
        route = "top_playlist/{top}",
        arguments = listOf(
            navArgument("top") {
                type = NavType.StringType
            },
        ),
    ) {
        TopPlaylistScreen(navController, scrollBehavior)
    }

    composable(
        route = "youtube_browse/{browseId}?params={params}",
        arguments = listOf(
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) {
        YouTubeBrowseScreen(navController)
    }

    composable("settings") {
        SettingsScreen(navController, scrollBehavior)
    }


    composable(
        route = "settings/update?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
       UpdateSettings(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable(
        route = "settings/account?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        AccountSettingsScreen(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable(
        route = "settings/appearance?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        AppearanceSettings(navController, scrollBehavior, activity, snackbarHostState, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable("settings/appearance/theme") {
        ThemeScreen(navController)
    }

    composable("settings/appearance/liquidglass") {
        GlassEffectSettings(navController, scrollBehavior)
    }

    composable(
        route = "settings/content?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        ContentSettings(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable("uptime") {
        UptimeScreen(navController, scrollBehavior)
    }

    composable("settings/content/romanization") {
        RomanizationSettings(navController, scrollBehavior)
    }

    composable(
        route = "settings/ai?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        AiSettings(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }
    
    composable("settings/lossless") {
        iad1tya.echo.music.ui.screens.settings.LosslessContributeScreen(navController, scrollBehavior)
    }
    
    composable(
        route = "settings/player?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        PlayerSettings(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable(
        route = "settings/storage?autoOpenExportPicker={autoOpenExportPicker}&highlightKey={highlightKey}",
        arguments = listOf(
            navArgument("autoOpenExportPicker") {
                type = NavType.BoolType
                defaultValue = false
            },
            navArgument("highlightKey") { type = NavType.StringType; nullable = true }
        )
    ) { backStackEntry ->
        val autoOpenExportPicker =
            backStackEntry.arguments?.getBoolean("autoOpenExportPicker") ?: false
        StorageSettings(
            navController = navController,
            scrollBehavior = scrollBehavior,
            autoOpenExportPicker = autoOpenExportPicker,
            highlightKey = backStackEntry.arguments?.getString("highlightKey")
        )
    }

    composable("settings/equalizer") {
        AxionEqScreen(onBackClick = { navController.navigateUp() })
    }

    composable(
        route = "settings/privacy?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        PrivacySettings(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable(
        route = "settings/backup_restore?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        BackupAndRestore(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable("settings/discord") {
        iad1tya.echo.music.ui.screens.settings.DiscordSettings(navController, scrollBehavior)
    }

    composable("settings/lastfm") {
        com.music.echo.ui.screens.settings.LastFMSettingsScreen(navController)
    }

    composable("settings/discord/experimental") {
        com.music.echo.ui.screens.settings.DiscordExperimental(navController)
    }

    composable("settings/spotify_import") {
        SpotifyImportScreen(navController)
    }

    composable(route = "settings/integrations/listen_together") {
        ListenTogetherSettings(navController, scrollBehavior)
    }

    composable(
        route = "settings/about?highlightKey={highlightKey}",
        arguments = listOf(navArgument("highlightKey") { type = NavType.StringType; nullable = true })
    ) { backStackEntry ->
        AboutScreen(navController, scrollBehavior, highlightKey = backStackEntry.arguments?.getString("highlightKey"))
    }

    composable("update") {
        UpdateScreen(navController)
    }

    composable("login") {
        LoginScreen(navController)
    }

    dialog("equalizer") {
        EqScreen(navController = navController)
    }

    composable("recognition") {
        RecognitionScreen(navController)
    }

    composable("recognition_history") {
        RecognitionHistoryScreen(navController)
    }
    composable("settings/changelog") {
        ChangelogScreen(navController,scrollBehavior)
    }
    composable("settings/commits") {
        CommitScreen(navController, scrollBehavior)
    }
}
