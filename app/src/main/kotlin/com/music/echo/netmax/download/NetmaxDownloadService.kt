package iad1tya.echo.music.netmax.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import iad1tya.echo.music.R
import iad1tya.echo.music.netmax.data.NetmaxDownloadManager
import iad1tya.echo.music.netmax.data.NetmaxDownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Isolated NETMAX foreground service. It protects video download work when the
 * app is backgrounded and never shares Echoora's music download service/state.
 */
class NetmaxDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collector: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        startForeground(NOTIFICATION_ID, notification("Preparing NETMAX downloads…", 0, 0))
        NetmaxDownloadManager.restore(this)
        if (collector == null) {
            collector = scope.launch {
                NetmaxDownloadManager.observe(this@NetmaxDownloadService).collectLatest { records ->
                    val active = records.filter { it.status == NetmaxDownloadStatus.DOWNLOADING || it.status == NetmaxDownloadStatus.QUEUED }
                    if (active.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        val downloaded = active.sumOf { it.downloadedBytes }
                        val total = active.filter { it.totalBytes > 0 }.sumOf { it.totalBytes }
                        val title = if (active.size == 1) active.first().title else "${active.size} NETMAX downloads active"
                        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                        manager.notify(NOTIFICATION_ID, notification(title, downloaded, total))
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        collector?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "NETMAX downloads", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(title: String, downloaded: Long, total: Long): android.app.Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_play)
            .setContentTitle("NETMAX Download Manager")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (total > 0) builder.setProgress(total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), downloaded.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), false)
        else builder.setProgress(0, 0, true)
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "netmax_download_foreground"
        private const val NOTIFICATION_ID = 91204
        fun start(context: Context) {
            val intent = Intent(context, NetmaxDownloadService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
        }
    }
}
