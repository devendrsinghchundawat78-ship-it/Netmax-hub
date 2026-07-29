package iad1tya.echo.music.netmax.auth

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

data class NetmaxAuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
)

interface NetmaxAuthProvider {
    val user: StateFlow<NetmaxAuthUser?>
    val isAvailable: Boolean
    suspend fun signIn(email: String, password: String): Result<Unit>
    suspend fun signUp(displayName: String, email: String, password: String): Result<Unit>
    suspend fun resetPassword(email: String): Result<Unit>
    suspend fun signOut(): Result<Unit>
    suspend fun idToken(forceRefresh: Boolean = false): Result<String>
    fun googleSignInIntent(): Intent?
    suspend fun completeGoogleSignIn(resultData: Intent?): Result<Unit>
    suspend fun requestOtp(phone: String): Result<Unit>
    suspend fun verifyOtp(phone: String, code: String): Result<Unit>
}

/** Platform implementation: Firebase in the GMS variant, safe no-op in FOSS. */
object NetmaxAuth {
    @Volatile private var provider: NetmaxAuthProvider? = null
    fun provider(context: Context): NetmaxAuthProvider = provider ?: synchronized(this) {
        provider ?: platformNetmaxAuthProvider(context.applicationContext).also { provider = it }
    }
}

// Defined separately by app/src/foss and app/src/gms. Both variants contain
// exactly one implementation at compile time.
internal fun platformNetmaxAuthProvider(context: Context): NetmaxAuthProvider = platformNetmaxAuthProviderImpl(context)
