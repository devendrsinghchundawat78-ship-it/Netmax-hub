package iad1tya.echo.music.netmax.data

import com.google.gson.Gson
import iad1tya.echo.music.BuildConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class NetmaxAdminSession(val token: String, val expiresAtEpochMs: Long?)
private data class AdminAuthResponse(val token: String? = null, val expiresAtEpochMs: Long? = null, val message: String? = null)

/**
 * Password verification is intentionally server-side. The Android APK never
 * contains an admin password/hash. The endpoint must use HTTPS, rate limit,
 * verify the credential safely, and return a short-lived token only for admins.
 */
object NetmaxAdminGateway {
    private val client = OkHttpClient.Builder().build()
    private val gson = Gson()
    @Volatile private var activeSession: NetmaxAdminSession? = null

    fun hasValidSession(): Boolean = activeSession?.let { it.expiresAtEpochMs == null || it.expiresAtEpochMs > System.currentTimeMillis() } == true
    fun sessionToken(): String? = activeSession?.takeIf { it.expiresAtEpochMs == null || it.expiresAtEpochMs > System.currentTimeMillis() }?.token
    fun clearSession() { activeSession = null }

    suspend fun verifyPassword(password: String, firebaseIdToken: String): Result<NetmaxAdminSession> = withContext(Dispatchers.IO) {
        if (password.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter the admin password."))
        if (firebaseIdToken.isBlank()) return@withContext Result.failure(IllegalStateException("Sign in with Firebase before opening NETMAX Studio."))
        val endpoint = BuildConfig.NETMAX_ADMIN_AUTH_URL.trim()
        if (!endpoint.startsWith("https://")) {
            return@withContext Result.failure(IllegalStateException("Secure admin backend is not configured. Add NETMAX_ADMIN_AUTH_URL as a GitHub secret; do not store an admin password in the APK."))
        }
        runCatching {
            val payload = gson.toJson(mapOf("password" to password, "firebaseIdToken" to firebaseIdToken))
            val request = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body.string()
                val parsed = runCatching { gson.fromJson(body, AdminAuthResponse::class.java) }.getOrNull()
                if (!response.isSuccessful || parsed?.token.isNullOrBlank()) {
                    throw IOException(parsed?.message ?: "Admin access denied.")
                }
                NetmaxAdminSession(parsed!!.token!!, parsed.expiresAtEpochMs)
            }
        }.onSuccess { session -> activeSession = session }
    }
}
