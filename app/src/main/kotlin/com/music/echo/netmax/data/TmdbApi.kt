package iad1tya.echo.music.netmax.data

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApi {
    @GET("trending/all/day")
    suspend fun trending(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("movie/popular")
    suspend fun popularMovies(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US", @Query("page") page: Int = 1): TmdbListResponse

    @GET("movie/top_rated")
    suspend fun topRatedMovies(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("movie/now_playing")
    suspend fun nowPlaying(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("tv/popular")
    suspend fun popularSeries(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("tv/top_rated")
    suspend fun topRatedSeries(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("genre/movie/list")
    suspend fun movieGenres(@Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbGenreResponse

    @GET("search/multi")
    suspend fun search(@Query("api_key") apiKey: String, @Query("query") query: String, @Query("include_adult") includeAdult: Boolean = false, @Query("language") language: String = "en-US"): TmdbListResponse

    @GET("{type}/{id}")
    suspend fun details(@Path("type") type: String, @Path("id") id: Long, @Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbDetailsDto

    @GET("tv/{id}/season/{seasonNumber}")
    suspend fun seasonEpisodes(@Path("id") id: Long, @Path("seasonNumber") seasonNumber: Int, @Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbSeasonResponse

    @GET("{type}/{id}/credits")
    suspend fun credits(@Path("type") type: String, @Path("id") id: Long, @Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbCreditsDto

    @GET("{type}/{id}/videos")
    suspend fun videos(@Path("type") type: String, @Path("id") id: Long, @Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbVideosDto

    @GET("{type}/{id}/similar")
    suspend fun similar(@Path("type") type: String, @Path("id") id: Long, @Query("api_key") apiKey: String, @Query("language") language: String = "en-US"): TmdbListResponse
}
