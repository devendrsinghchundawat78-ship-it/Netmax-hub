package iad1tya.echo.music.netmax.auth

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.gson.Gson
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal fun platformNetmaxAuthProviderImpl(context: Context): NetmaxAuthProvider = GmsNetmaxAuthProvider(context.applicationContext)

private class GmsNetmaxAuthProvider(private val appContext: Context) : NetmaxAuthProvider {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val client by lazy {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(appContext.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        GoogleSignIn.getClient(appContext, options)
    }
    private val http = OkHttpClient.Builder().build()
    private val gson = Gson()
    private val _user = MutableStateFlow(auth.currentUser?.toNetmaxUser())
    override val user = _user.asStateFlow()
    override val isAvailable = true
    private val listener = FirebaseAuth.AuthStateListener { firebase -> _user.value = firebase.currentUser?.toNetmaxUser() }

    init { auth.addAuthStateListener(listener) }

    override suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        ensureNotBanned(result.user?.uid ?: error("Firebase user missing."))
    }.map { Unit }

    override suspend fun signUp(displayName: String, email: String, password: String): Result<Unit> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        result.user?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(displayName.trim()).build())?.await()
        ensureNotBanned(result.user?.uid ?: error("Firebase user missing."))
        _user.value = result.user?.toNetmaxUser()
    }

    override suspend fun resetPassword(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email.trim()).await()
    }.map { Unit }

    override suspend fun signOut(): Result<Unit> = runCatching { auth.signOut(); client.signOut() }

    override suspend fun idToken(forceRefresh: Boolean): Result<String> = runCatching {
        auth.currentUser?.getIdToken(forceRefresh)?.await() ?: error("Sign in before requesting an admin session.")
    }

    override fun googleSignInIntent(): Intent? = runCatching { client.signInIntent }.getOrNull()

    override suspend fun completeGoogleSignIn(resultData: Intent?): Result<Unit> = runCatching {
        val account = GoogleSignIn.getSignedInAccountFromIntent(resultData).await()
        val credential = GoogleAuthProvider.getCredential(account.idToken ?: error("Google ID token was not returned."), null)
        val result = auth.signInWithCredential(credential).await()
        ensureNotBanned(result.user?.uid ?: error("Firebase user missing."))
    }.map { Unit }

    override suspend fun requestOtp(phone: String): Result<Unit> = otpRequest("request", mapOf("phone" to phone.trim()))

    override suspend fun verifyOtp(phone: String, code: String): Result<Unit> = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.NETMAX_OTP_URL.trim().trimEnd('/')
        if (!endpoint.startsWith("https://")) return@withContext Result.failure(IllegalStateException("NETMAX_OTP_URL is not configured."))
        runCatching {
            val payload = gson.toJson(mapOf("phone" to phone.trim(), "code" to code.trim()))
            val response = http.newCall(Request.Builder().url("$endpoint/verify").post(payload.toRequestBody("application/json".toMediaType())).build()).execute()
            response.use {
                val body = it.body.string()
                val data = gson.fromJson(body, OtpVerifyResponse::class.java)
                if (!it.isSuccessful || data?.firebaseCustomToken.isNullOrBlank()) error(data?.message ?: "OTP verification failed.")
                val result = auth.signInWithCustomToken(data!!.firebaseCustomToken!!).await()
                ensureNotBanned(result.user?.uid ?: error("Firebase user missing."))
            }
        }.map { Unit }
    }

    private suspend fun otpRequest(path: String, values: Map<String, String>): Result<Unit> = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.NETMAX_OTP_URL.trim().trimEnd('/')
        if (!endpoint.startsWith("https://")) return@withContext Result.failure(IllegalStateException("NETMAX_OTP_URL is not configured."))
        runCatching {
            val response = http.newCall(Request.Builder().url("$endpoint/$path").post(gson.toJson(values).toRequestBody("application/json".toMediaType())).build()).execute()
            response.use {
                val body = it.body.string()
                val data = gson.fromJson(body, OtpVerifyResponse::class.java)
                if (!it.isSuccessful) error(data?.message ?: "OTP request failed.")
            }
        }
    }

    private suspend fun ensureNotBanned(uid: String) {
        val banned = firestore.collection("users").document(uid).get().await().getBoolean("banned") ?: false
        if (banned) {
            auth.signOut()
            error("This NETMAX account has been suspended. Contact support if you believe this is an error.")
        }
    }

    private fun com.google.firebase.auth.FirebaseUser.toNetmaxUser() = NetmaxAuthUser(uid = uid, email = email, displayName = displayName)
}

private data class OtpVerifyResponse(val firebaseCustomToken: String? = null, val message: String? = null)
