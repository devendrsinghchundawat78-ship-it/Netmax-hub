package iad1tya.echo.music.netmax.cloud

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import iad1tya.echo.music.netmax.auth.NetmaxAuthUser
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import iad1tya.echo.music.netmax.data.NetmaxWatchRecord
import kotlinx.coroutines.tasks.await

internal fun platformNetmaxCloudSyncProviderImpl(context: Context): NetmaxCloudSyncProvider = GmsNetmaxCloudSync()

private class GmsNetmaxCloudSync : NetmaxCloudSyncProvider {
    private val firestore = FirebaseFirestore.getInstance()
    override val isAvailable = true

    override suspend fun upsertProfile(user: NetmaxAuthUser): Result<Unit> = runCatching {
        firestore.collection("users").document(user.uid).set(
            mapOf("email" to user.email, "displayName" to user.displayName, "netmaxUpdatedAt" to System.currentTimeMillis()),
            SetOptions.merge(),
        ).await()
    }

    override suspend fun loadFavorites(uid: String): Result<List<NetmaxMedia>> = runCatching {
        firestore.collection("users").document(uid).collection("netmaxFavorites").get().await().documents
            .mapNotNull { it.get("media") as? Map<*, *> }
            .mapNotNull(::mediaFromMap)
    }

    override suspend fun setFavorite(uid: String, media: NetmaxMedia, enabled: Boolean): Result<Unit> = runCatching {
        val reference = firestore.collection("users").document(uid).collection("netmaxFavorites").document(mediaKey(media))
        if (enabled) reference.set(mapOf("media" to media.toMap(), "updatedAt" to System.currentTimeMillis())).await()
        else reference.delete().await()
    }

    override suspend fun loadWatchHistory(uid: String): Result<List<NetmaxWatchRecord>> = runCatching {
        firestore.collection("users").document(uid).collection("netmaxHistory").get().await().documents
            .mapNotNull { document ->
                val media = (document.get("media") as? Map<*, *>)?.let(::mediaFromMap) ?: return@mapNotNull null
                NetmaxWatchRecord(
                    media = media,
                    positionMs = (document.getLong("positionMs") ?: 0L).coerceAtLeast(0L),
                    durationMs = (document.getLong("durationMs") ?: 0L).coerceAtLeast(0L),
                    updatedAt = document.getLong("updatedAt") ?: 0L,
                )
            }
            .sortedByDescending { it.updatedAt }
    }

    override suspend fun saveWatchRecord(uid: String, record: NetmaxWatchRecord): Result<Unit> = runCatching {
        firestore.collection("users").document(uid).collection("netmaxHistory").document(mediaKey(record.media)).set(
            mapOf(
                "media" to record.media.toMap(),
                "positionMs" to record.positionMs,
                "durationMs" to record.durationMs,
                "updatedAt" to record.updatedAt,
            ),
            SetOptions.merge(),
        ).await()
    }

    private fun mediaKey(media: NetmaxMedia) = "${media.mediaType.name.lowercase()}_${media.id}"

    private fun NetmaxMedia.toMap(): Map<String, Any?> = mapOf(
        "id" to id, "mediaType" to mediaType.name,
        "title" to title, "overview" to overview,
        "posterPath" to posterPath, "backdropPath" to backdropPath,
        "releaseDate" to releaseDate, "voteAverage" to voteAverage,
        "voteCount" to voteCount, "genreIds" to genreIds,
        "originalLanguage" to originalLanguage, "popularity" to popularity,
        "adult" to adult,
    )

    private fun mediaFromMap(map: Map<*, *>): NetmaxMedia? = runCatching {
        val type = if (map["mediaType"].toString().equals("TV", ignoreCase = true)) NetmaxMediaType.TV else NetmaxMediaType.MOVIE
        NetmaxMedia(
            id = (map["id"] as? Number)?.toLong() ?: return null,
            mediaType = type,
            title = map["title"] as? String ?: "Untitled",
            overview = map["overview"] as? String ?: "",
            posterPath = map["posterPath"] as? String,
            backdropPath = map["backdropPath"] as? String,
            releaseDate = map["releaseDate"] as? String ?: "",
            voteAverage = (map["voteAverage"] as? Number)?.toDouble() ?: 0.0,
            voteCount = (map["voteCount"] as? Number)?.toInt() ?: 0,
            genreIds = (map["genreIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty(),
            originalLanguage = map["originalLanguage"] as? String ?: "en",
            popularity = (map["popularity"] as? Number)?.toDouble() ?: 0.0,
            adult = map["adult"] as? Boolean ?: false,
        )
    }.getOrNull()
}
