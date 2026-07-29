package iad1tya.echo.music.netmax.data

import com.google.gson.annotations.SerializedName

data class TmdbListResponse(
    @SerializedName("results") val results: List<TmdbMediaDto> = emptyList(),
    @SerializedName("page") val page: Int = 1,
    @SerializedName("total_pages") val totalPages: Int = 1,
)

data class TmdbMediaDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    @SerializedName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerializedName("original_language") val originalLanguage: String = "en",
    val popularity: Double = 0.0,
    val adult: Boolean = false,
    @SerializedName("media_type") val mediaType: String? = null,
)

data class TmdbGenreResponse(val genres: List<TmdbGenreDto> = emptyList())
data class TmdbGenreDto(val id: Int, val name: String)

data class TmdbDetailsDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    val tagline: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    val runtime: Int? = null,
    @SerializedName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    val genres: List<TmdbGenreDto> = emptyList(),
    val status: String? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int = 0,
    val seasons: List<TmdbSeasonDto> = emptyList(),
)

data class TmdbCreditsDto(
    val cast: List<TmdbPersonDto> = emptyList(),
    val crew: List<TmdbPersonDto> = emptyList(),
)
data class TmdbPersonDto(
    val id: Long,
    val name: String,
    val character: String? = null,
    val job: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
)

data class TmdbVideosDto(val results: List<TmdbVideoDto> = emptyList())
data class TmdbVideoDto(
    val key: String,
    val site: String,
    val type: String,
    val name: String,
    val official: Boolean = false,
)

data class TmdbSeasonDto(
    val id: Long = 0,
    @SerializedName("season_number") val seasonNumber: Int = 0,
    val name: String = "Season",
    @SerializedName("episode_count") val episodeCount: Int = 0,
    @SerializedName("poster_path") val posterPath: String? = null,
)
data class TmdbSeasonResponse(val episodes: List<TmdbEpisodeDto> = emptyList())
data class TmdbEpisodeDto(
    val id: Long,
    val name: String,
    val overview: String? = null,
    @SerializedName("still_path") val stillPath: String? = null,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("episode_number") val episodeNumber: Int = 0,
    val runtime: Int? = null,
)
data class NetmaxSeason(val seasonNumber: Int, val name: String, val episodeCount: Int, val posterPath: String?)
data class NetmaxEpisode(val id: Long, val showId: Long, val seasonNumber: Int, val episodeNumber: Int, val title: String, val overview: String, val stillPath: String?, val airDate: String, val runtimeMinutes: Int?)

enum class NetmaxMediaType { MOVIE, TV }

data class NetmaxMedia(
    val id: Long,
    val mediaType: NetmaxMediaType,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String,
    val voteAverage: Double,
    val voteCount: Int,
    val genreIds: List<Int>,
    val originalLanguage: String,
    val popularity: Double,
    val adult: Boolean,
)

data class NetmaxDetails(
    val media: NetmaxMedia,
    val tagline: String?,
    val runtimeMinutes: Int?,
    val genres: List<TmdbGenreDto>,
    val status: String?,
    val cast: List<TmdbPersonDto>,
    val crew: List<TmdbPersonDto>,
    val trailer: TmdbVideoDto?,
    val similar: List<NetmaxMedia>,
)

fun TmdbMediaDto.toNetmaxMedia(fallbackType: NetmaxMediaType): NetmaxMedia {
    val type = if (mediaType == "tv" || (title == null && name != null)) NetmaxMediaType.TV else fallbackType
    return NetmaxMedia(
        id = id,
        mediaType = type,
        title = title ?: name ?: "Untitled",
        overview = overview.orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate ?: firstAirDate.orEmpty(),
        voteAverage = voteAverage,
        voteCount = voteCount,
        genreIds = genreIds,
        originalLanguage = originalLanguage,
        popularity = popularity,
        adult = adult,
    )
}
