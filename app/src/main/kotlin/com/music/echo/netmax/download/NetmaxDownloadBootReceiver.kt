package iad1tya.echo.music.netmax.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restores queued/running NETMAX video downloads after device reboot. */
class NetmaxDownloadBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NetmaxDownloadService.start(context.applicationContext)
        }
    }
}
