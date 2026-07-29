package iad1tya.echo.music.netmax.telemetry

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

internal fun platformNetmaxTelemetryProviderImpl(context: Context): NetmaxTelemetryProvider = GmsNetmaxTelemetry(context.applicationContext)

private class GmsNetmaxTelemetry(private val context: Context) : NetmaxTelemetryProvider {
    private val analytics = FirebaseAnalytics.getInstance(context)
    private val firestore = FirebaseFirestore.getInstance()
    override val isAvailable = true

    override fun event(name: String, properties: Map<String, String>) {
        val safeName = name.lowercase().replace(Regex("[^a-z0-9_]+"), "_").take(40)
        val bundle = Bundle().apply { properties.forEach { (key, value) -> putString(key.take(40), value.take(100)) } }
        analytics.logEvent(safeName, bundle)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        firestore.collection("users").document(uid).collection("netmaxEvents").add(
            mapOf("name" to safeName, "properties" to properties, "createdAt" to System.currentTimeMillis()),
        )
    }
}
