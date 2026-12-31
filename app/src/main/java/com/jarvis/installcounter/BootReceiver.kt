package com.jarvis.installcounter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences("counter", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_start_enabled", false)) return

        try {
            val serviceIntent = Intent(context, InstallReceiverService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (_: RuntimeException) {
            // Android may block background service starts on some devices or OS builds.
            // The user can reopen the app and start the receiver manually.
        }
    }
}
