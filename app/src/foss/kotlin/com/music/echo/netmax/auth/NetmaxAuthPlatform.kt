package iad1tya.echo.music.netmax.auth

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

internal fun platformNetmaxAuthProviderImpl(context: Context): NetmaxAuthProvider = FossNetmaxAuthProvider

private object FossNetmaxAuthProvider : NetmaxAuthProvider {
    override val user = MutableStateFlow<NetmaxAuthUser?>(null)
    override val isAvailable = false
    private fun unavailable() = Result.failure<Unit>(IllegalStateException("NETMAX cloud login requires the Firebase-enabled GMS APK."))
    override suspend fun signIn(email: String, password: String) = unavailable()
    override suspend fun signUp(displayName: String, email: String, password: String) = unavailable()
    override suspend fun resetPassword(email: String) = unavailable()
    override suspend fun signOut() = Result.success(Unit)
    override suspend fun idToken(forceRefresh: Boolean) = unavailable<String>()
    override fun googleSignInIntent(): Intent? = null
    override suspend fun completeGoogleSignIn(resultData: Intent?) = unavailable<Unit>()
    override suspend fun requestOtp(phone: String) = unavailable<Unit>()
    override suspend fun verifyOtp(phone: String, code: String) = unavailable<Unit>()
}
