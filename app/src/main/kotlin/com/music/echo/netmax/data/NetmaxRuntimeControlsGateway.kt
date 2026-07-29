package iad1tya.echo.music.netmax.data

import com.google.gson.Gson
import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Publishes runtime controls through the protected Cloud Function admin session. */
object NetmaxRuntimeControlsGateway {
    private val client = OkHttpClient.Builder().build()
    private val gson = Gson()

    suspend fun publish(controls: NetmaxRuntimeControls): Result<NetmaxRuntimeControls> = withContext(Dispatchers.IO) {
        val token = NetmaxAdminGateway.sessionToken()
            ?: return@withContext Result.failure(IllegalStateException("A valid NETMAX Studio session is required."))
        val endpoint = BuildConfig.NETMAX_ADMIN_CONFIG_URL.trim()
        if (!endpoint.startsWith("https://")) return@withContext Result.failure(IllegalStateException("NETMAX_ADMIN_CONFIG_URL is not configured."))
        runCatching {
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $token")
                .put(gson.toJson(controls).toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) error(runCatching { gson.fromJson(body, Map::class.java)["message"].toString() }.getOrDefault("Cloud controls update failed."))
                gson.fromJson(body, NetmaxRuntimeControls::class.java) ?: error("Cloud controls response was empty.")
            }
        }
    }
}
