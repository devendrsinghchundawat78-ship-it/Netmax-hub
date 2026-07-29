package iad1tya.echo.music.netmax.data

import com.google.gson.Gson
import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class NetmaxAdminDashboard(
    val totalUsers: Long = 0,
    val activeStreams: Long = 0,
    val downloadsQueued: Long = 0,
    val favoritesSaved: Long = 0,
    val playbackErrors: Long = 0,
)
data class NetmaxManagedUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val disabled: Boolean,
    val banned: Boolean,
    val admin: Boolean = false,
)
data class NetmaxPagedUsers(val users: List<NetmaxManagedUser> = emptyList(), val nextPageToken: String = "")
data class NetmaxActivityEntry(val id: String = "", val uid: String = "", val action: String = "", val target: String = "", val createdAt: Long = 0)
data class NetmaxActivityResponse(val logs: List<NetmaxActivityEntry> = emptyList())

/** Calls protected Firebase Functions using the short-lived NETMAX Studio session. */
object NetmaxAdminDashboardGateway {
    private val client = OkHttpClient.Builder().build()
    private val gson = Gson()

    suspend fun dashboard(): Result<NetmaxAdminDashboard> = withContext(Dispatchers.IO) {
        request(BuildConfig.NETMAX_ADMIN_DASHBOARD_URL, "GET", null, NetmaxAdminDashboard::class.java)
    }

    suspend fun lookupUser(email: String): Result<NetmaxManagedUser> = withContext(Dispatchers.IO) {
        request(BuildConfig.NETMAX_ADMIN_USERS_URL, "POST", mapOf("operation" to "lookup", "email" to email.trim()), NetmaxManagedUser::class.java)
    }

    suspend fun manageUser(uid: String, operation: String): Result<Unit> = withContext(Dispatchers.IO) {
        request(BuildConfig.NETMAX_ADMIN_USERS_URL, "POST", mapOf("operation" to operation, "uid" to uid), Map::class.java).map { Unit }
    }

    suspend fun listUsers(pageToken: String = ""): Result<NetmaxPagedUsers> = withContext(Dispatchers.IO) {
        request(BuildConfig.NETMAX_ADMIN_USERS_URL, "POST", mapOf("operation" to "list", "pageToken" to pageToken), NetmaxPagedUsers::class.java)
    }

    suspend fun activity(): Result<NetmaxActivityResponse> = withContext(Dispatchers.IO) {
        request(BuildConfig.NETMAX_ADMIN_ACTIVITY_URL, "GET", null, NetmaxActivityResponse::class.java)
    }

    private fun <T> request(url: String, method: String, payload: Any?, type: Class<T>): Result<T> {
        val token = NetmaxAdminGateway.sessionToken() ?: return Result.failure(IllegalStateException("A valid NETMAX Studio session is required."))
        if (!url.trim().startsWith("https://")) return Result.failure(IllegalStateException("Admin analytics/users endpoint is not configured."))
        return runCatching {
            val builder = Request.Builder().url(url).header("Authorization", "Bearer $token")
            when (method) {
                "GET" -> builder.get()
                else -> builder.post(gson.toJson(payload).toRequestBody("application/json".toMediaType()))
            }
            client.newCall(builder.build()).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) error(runCatching { gson.fromJson(body, Map::class.java)["message"].toString() }.getOrDefault("Admin request failed."))
                gson.fromJson(body, type) ?: error("Server response was empty.")
            }
        }
    }
}
