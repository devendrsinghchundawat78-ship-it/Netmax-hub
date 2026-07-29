package iad1tya.echo.music.netmax.bannercloud

import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import iad1tya.echo.music.netmax.data.NetmaxBanner
import iad1tya.echo.music.netmax.data.NetmaxMedia
import iad1tya.echo.music.netmax.data.NetmaxMediaType
import java.util.UUID
import kotlinx.coroutines.tasks.await

internal fun platformNetmaxBannerCloudProviderImpl(context: Context): NetmaxBannerCloudProvider = GmsNetmaxBannerCloud()

/**
 * Firestore reads are public according to the supplied rules. Writes/uploads
 * require a Firebase Auth account with the `admin` custom claim; rules enforce
 * that server-side, never through a client-only password flag.
 */
private class GmsNetmaxBannerCloud : NetmaxBannerCloudProvider {
    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    override val isAvailable = true

    override suspend fun loadBanners(): Result<List<NetmaxBanner>> = runCatching {
        firestore.collection("netmaxBanners").get().await().documents.mapNotNull { document ->
            val media = (document.get("media") as? Map<*, *>)?.let(::mediaFromMap) ?: return@mapNotNull null
            NetmaxBanner(
                id = document.id,
                media = media,
                enabled = document.getBoolean("enabled") ?: true,
                priority = document.getLong("priority")?.toInt() ?: 0,
                startsAtEpochMs = document.getLong("startsAtEpochMs"),
                endsAtEpochMs = document.getLong("endsAtEpochMs"),
                imageOverrideUrl = document.getString("imageOverrideUrl"),
                updatedAt = document.getLong("updatedAt") ?: 0L,
            )
        }.sortedWith(compareByDescending<NetmaxBanner> { it.priority }.thenByDescending { it.updatedAt })
    }

    override suspend fun upsertBanner(banner: NetmaxBanner): Result<Unit> = runCatching {
        firestore.collection("netmaxBanners").document(banner.id).set(
            mapOf(
                "media" to banner.media.toMap(),
                "enabled" to banner.enabled,
                "priority" to banner.priority,
                "startsAtEpochMs" to banner.startsAtEpochMs,
                "endsAtEpochMs" to banner.endsAtEpochMs,
                "imageOverrideUrl" to banner.imageOverrideUrl,
                "updatedAt" to banner.updatedAt,
            ),
            SetOptions.merge(),
        ).await()
    }

    override suspend fun deleteBanner(bannerId: String): Result<Unit> = runCatching {
        firestore.collection("netmaxBanners").document(bannerId).delete().await()
    }

    override suspend fun uploadBannerImage(source: Uri): Result<String> = runCatching {
        val reference = storage.reference.child("netmax-banners/${UUID.randomUUID()}.jpg")
        reference.putFile(source).await()
        reference.downloadUrl.await().toString()
    }

    private fun NetmaxMedia.toMap(): Map<String, Any?> = mapOf(
        "id" to id, "mediaType" to mediaType.name, "title" to title,
        "overview" to overview, "posterPath" to posterPath, "backdropPath" to backdropPath,
        "releaseDate" to releaseDate, "voteAverage" to voteAverage, "voteCount" to voteCount,
        "genreIds" to genreIds, "originalLanguage" to originalLanguage, "popularity" to popularity, "adult" to adult,
    )

    private fun mediaFromMap(map: Map<*, *>): NetmaxMedia? = runCatching {
        val type = if (map["mediaType"].toString().equals("TV", true)) NetmaxMediaType.TV else NetmaxMediaType.MOVIE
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
