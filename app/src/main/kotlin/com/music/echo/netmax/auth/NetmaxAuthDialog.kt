package iad1tya.echo.music.netmax.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import iad1tya.echo.music.netmax.ui.NetmaxMuted
import iad1tya.echo.music.netmax.ui.NetmaxRed
import kotlinx.coroutines.launch

private enum class NetmaxAuthMode { SIGN_IN, SIGN_UP, RESET, OTP }

@Composable
fun NetmaxAuthDialog(provider: NetmaxAuthProvider, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf(NetmaxAuthMode.SIGN_IN) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        scope.launch {
            loading = true
            provider.completeGoogleSignIn(result.data)
                .onSuccess { feedback = "Success: signed in with Google."; onDismiss() }
                .onFailure { feedback = it.message ?: "Google sign-in failed." }
            loading = false
        }
    }

    val title = when (mode) {
        NetmaxAuthMode.SIGN_IN -> "Sign in to NETMAX"
        NetmaxAuthMode.SIGN_UP -> "Create NETMAX account"
        NetmaxAuthMode.RESET -> "Reset password"
        NetmaxAuthMode.OTP -> if (otpSent) "Verify phone OTP" else "Phone sign-in"
    }
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(title, fontWeight = FontWeight.Black) },
        text = {
            Column {
                Text(
                    if (mode == NetmaxAuthMode.OTP) "OTP is delivered and verified only by your trusted backend. SMS provider keys never enter the APK."
                    else "Your NETMAX profile securely syncs in the Firebase-enabled build.",
                    color = NetmaxMuted,
                )
                if (!provider.isAvailable) Text("Cloud authentication requires the Firebase-enabled GMS APK after google-services.json is configured.", color = NetmaxRed, modifier = Modifier.padding(top = 7.dp))
                when (mode) {
                    NetmaxAuthMode.OTP -> {
                        OutlinedTextField(value = phone, onValueChange = { phone = it; feedback = null }, label = { Text("Phone with country code, e.g. +919876543210") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                        if (otpSent) OutlinedTextField(value = otp, onValueChange = { otp = it; feedback = null }, label = { Text("Six-digit OTP") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                    }
                    else -> {
                        if (mode == NetmaxAuthMode.SIGN_UP) OutlinedTextField(value = displayName, onValueChange = { displayName = it; feedback = null }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                        OutlinedTextField(value = email, onValueChange = { email = it; feedback = null }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                        if (mode != NetmaxAuthMode.RESET) OutlinedTextField(value = password, onValueChange = { password = it; feedback = null }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                    }
                }
                feedback?.let { Text(it, color = if (it.startsWith("Success")) Color(0xFF5CDD95) else NetmaxRed, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!provider.isAvailable) { feedback = "Firebase GMS configuration is required for cloud sign-in."; return@Button }
                    scope.launch {
                        loading = true
                        val result = when (mode) {
                            NetmaxAuthMode.SIGN_IN -> provider.signIn(email, password)
                            NetmaxAuthMode.SIGN_UP -> provider.signUp(displayName, email, password)
                            NetmaxAuthMode.RESET -> provider.resetPassword(email)
                            NetmaxAuthMode.OTP -> if (otpSent) provider.verifyOtp(phone, otp) else provider.requestOtp(phone)
                        }
                        result.onSuccess {
                            when (mode) {
                                NetmaxAuthMode.RESET -> feedback = "Success: reset link sent to your email."
                                NetmaxAuthMode.OTP -> if (!otpSent) { otpSent = true; feedback = "Success: OTP sent." } else { feedback = "Success: phone verified."; onDismiss() }
                                else -> { feedback = "Success: signed in."; onDismiss() }
                            }
                        }.onFailure { feedback = it.message ?: "Authentication failed." }
                        loading = false
                    }
                },
                enabled = !loading,
                colors = ButtonDefaults.buttonColors(containerColor = NetmaxRed),
            ) {
                if (loading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.padding(2.dp))
                else Text(
                    when (mode) {
                        NetmaxAuthMode.RESET -> "Send reset link"
                        NetmaxAuthMode.SIGN_UP -> "Create account"
                        NetmaxAuthMode.OTP -> if (otpSent) "Verify OTP" else "Send OTP"
                        else -> "Sign in"
                    },
                )
            }
        },
        dismissButton = {
            Column {
                if (mode == NetmaxAuthMode.SIGN_IN && provider.isAvailable) {
                    TextButton(onClick = {
                        val intent = provider.googleSignInIntent()
                        if (intent == null) feedback = "Google sign-in is not configured. Check google-services.json."
                        else googleLauncher.launch(intent)
                    }) { Text("Continue with Google", color = NetmaxRed) }
                }
                TextButton(onClick = {
                    mode = when (mode) {
                        NetmaxAuthMode.SIGN_IN, NetmaxAuthMode.OTP -> NetmaxAuthMode.SIGN_UP
                        else -> NetmaxAuthMode.SIGN_IN
                    }
                    otpSent = false; feedback = null
                }) { Text(if (mode == NetmaxAuthMode.SIGN_IN || mode == NetmaxAuthMode.OTP) "Create account" else "Back to sign in", color = NetmaxRed) }
                if (mode == NetmaxAuthMode.SIGN_IN) {
                    TextButton(onClick = { mode = NetmaxAuthMode.OTP; feedback = null }) { Text("Use phone OTP", color = NetmaxRed) }
                    TextButton(onClick = { mode = NetmaxAuthMode.RESET; feedback = null }) { Text("Forgot password?", color = NetmaxMuted) }
                }
                if (mode == NetmaxAuthMode.OTP) TextButton(onClick = { mode = NetmaxAuthMode.SIGN_IN; otpSent = false; feedback = null }) { Text("Use email instead", color = NetmaxMuted) }
            }
        },
    )
}
