package iad1tya.echo.music.netmax.data

import android.content.Context
import com.google.gson.Gson
import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches public, read-only NETMAX controls. Failures intentionally preserve the
 * last locally cached safe state, so temporary network loss cannot crash the app.
 */
object NetmaxRemoteConfigGateway {
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(true).build()
    private val gson = Gson()

    suspend fun refresh(context: Context): Result<NetmaxRuntimeControls> = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.NETMAX_PUBLIC_CONFIG_URL.trim()
        if (!endpoint.startsWith("https://")) {
            return@withContext Result.failure(IllegalStateException("NETMAX public controls endpoint is not configured."))
        }
        runCatching {
            val request = Request.Builder().url(endpoint).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Remote controls returned HTTP ${response.code}")
                val controls = gson.fromJson(response.body.string(), NetmaxRuntimeControls::class.java)
                    ?: error("Remote controls response was empty.")
                NetmaxRuntimeControlsStore.replaceRemote(context.applicationContext, controls)
                controls
            }
        }
    }
}
