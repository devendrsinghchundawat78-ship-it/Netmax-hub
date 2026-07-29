package iad1tya.echo.music.netmax.data

import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class TmdbRepository private constructor(private val api: TmdbApi) {
    private val apiKey: String get() = BuildConfig.TMDB_API_KEY.trim()

    private fun requireKey() {
        check(apiKey.isNotBlank()) { "TMDB API key is missing. Configure TMDB_API_KEY as a GitHub secret or in local.properties." }
    }

    suspend fun home(): NetmaxHomePayload = coroutineScope {
        requireKey()
        val trending = async { api.trending(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.MOVIE) }.filterNot { it.adult } }
        val popular = async { api.popularMovies(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.MOVIE) } }
        val topRated = async { api.topRatedMovies(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.MOVIE) } }
        val recent = async { api.nowPlaying(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.MOVIE) } }
        val series = async { api.popularSeries(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.TV) } }
        val topSeries = async { api.topRatedSeries(apiKey).results.map { it.toNetmaxMedia(NetmaxMediaType.TV) } }
        val genres = async { api.movieGenres(apiKey).genres }
        NetmaxHomePayload(trending.await(), popular.await(), topRated.await(), recent.await(), series.await(), topSeries.await(), genres.await())
    }

    suspend fun search(query: String, filters: NetmaxSearchFilters = NetmaxSearchFilters()): List<NetmaxMedia> {
        if (query.isBlank()) return emptyList()
        requireKey()
        return api.search(apiKey, query, filters.includeAdult).results
            .filter { it.mediaType != "person" }
            .map { it.toNetmaxMedia(NetmaxMediaType.MOVIE) }
            .filter { media ->
                (filters.includeAdult || !media.adult) &&
                    (filters.type == NetmaxSearchType.ALL ||
                        (filters.type == NetmaxSearchType.MOVIE && media.mediaType == NetmaxMediaType.MOVIE) ||
                        (filters.type == NetmaxSearchType.TV && media.mediaType == NetmaxMediaType.TV)) &&
                    (filters.genreId == null || media.genreIds.contains(filters.genreId)) &&
                    (filters.year == null || media.releaseDate.startsWith(filters.year)) &&
                    (filters.language == null || media.originalLanguage.equals(filters.language, ignoreCase = true))
            }
    }

    suspend fun trendingSearches(): List<String> {
        requireKey()
        return api.trending(apiKey).results.map { it.title ?: it.name }.filterNotNull().distinct().take(10)
    }

    suspend fun seasons(showId: Long): List<NetmaxSeason> {
        requireKey()
        return api.details("tv", showId, apiKey).seasons.filter { it.seasonNumber > 0 }.map { NetmaxSeason(it.seasonNumber, it.name, it.episodeCount, it.posterPath) }
    }

    suspend fun episodes(showId: Long, seasonNumber: Int): List<NetmaxEpisode> {
        requireKey()
        return api.seasonEpisodes(showId, seasonNumber, apiKey).episodes.map { episode ->
            NetmaxEpisode(episode.id, showId, seasonNumber, episode.episodeNumber, episode.name, episode.overview.orEmpty(), episode.stillPath, episode.airDate.orEmpty(), episode.runtime)
        }
    }

    suspend fun details(id: Long, type: NetmaxMediaType): NetmaxDetails = coroutineScope {
        requireKey()
        val path = if (type == NetmaxMediaType.TV) "tv" else "movie"
        val detail = async { api.details(path, id, apiKey) }
        val credits = async { api.credits(path, id, apiKey) }
        val videos = async { api.videos(path, id, apiKey) }
        val similar = async { api.similar(path, id, apiKey).results.map { it.toNetmaxMedia(type) } }
        val detailResult = detail.await()
        val creditsResult = credits.await()
        val videoResult = videos.await()
        val media = NetmaxMedia(
            id = detailResult.id,
            mediaType = type,
            title = detailResult.title ?: detailResult.name ?: "Untitled",
            overview = detailResult.overview.orEmpty(),
            posterPath = detailResult.posterPath,
            backdropPath = detailResult.backdropPath,
            releaseDate = detailResult.releaseDate ?: detailResult.firstAirDate.orEmpty(),
            voteAverage = detailResult.voteAverage,
            voteCount = detailResult.voteCount,
            genreIds = detailResult.genres.map { it.id },
            originalLanguage = "en",
            popularity = 0.0,
            adult = false,
        )
        NetmaxDetails(
            media = media,
            tagline = detailResult.tagline,
            runtimeMinutes = detailResult.runtime ?: detailResult.episodeRunTime.firstOrNull(),
            genres = detailResult.genres,
            status = detailResult.status,
            cast = creditsResult.cast.take(18),
            crew = creditsResult.crew.filter { it.job in setOf("Director", "Creator", "Writer", "Producer", "Screenplay") }.take(12),
            trailer = videoResult.results.firstOrNull { it.site == "YouTube" && it.type in setOf("Trailer", "Teaser") },
            similar = similar.await(),
        )
    }

    companion object {
        val instance: TmdbRepository by lazy {
            val retrofit = Retrofit.Builder()
                .baseUrl("https://api.themoviedb.org/3/")
                .client(OkHttpClient.Builder().build())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
            TmdbRepository(retrofit.create(TmdbApi::class.java))
        }
    }
}

data class NetmaxHomePayload(
    val trending: List<NetmaxMedia>,
    val popularMovies: List<NetmaxMedia>,
    val topRatedMovies: List<NetmaxMedia>,
    val recentlyAdded: List<NetmaxMedia>,
    val popularSeries: List<NetmaxMedia>,
    val topRatedSeries: List<NetmaxMedia>,
    val genres: List<TmdbGenreDto>,
)
