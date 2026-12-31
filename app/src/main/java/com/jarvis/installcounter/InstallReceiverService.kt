package com.jarvis.installcounter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import fi.iki.elonen.NanoHTTPD
import java.security.MessageDigest

class InstallReceiverService : Service() {
    private var server: InstallHttpServer? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Install counter", NotificationManager.IMPORTANCE_LOW))
        val notification: Notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("J.A.R.V.I.S Install Counter")
            .setContentText("Приём событий установки активен")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(7, notification)
        }
        server = InstallHttpServer(this).also { it.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }

        // Start the outbound Quick Tunnel only after the authenticated local
        // receiver is listening. The tunnel forwards to 127.0.0.1:8765.
        Thread({
            try {
                System.loadLibrary("jarvis_tunnel")
                val publicUrl = nativeStart(8765)
                getSharedPreferences("counter", 0).edit()
                    .putString("tunnel_url", publicUrl)
                    .putString("tunnel_status", "connected")
                    .apply()
                val updated = Notification.Builder(this, CHANNEL)
                    .setContentTitle("J.A.R.V.I.S Install Counter")
                    .setContentText("Туннель подключён")
                    .setSmallIcon(android.R.drawable.stat_notify_sync)
                    .build()
                getSystemService(NotificationManager::class.java).notify(7, updated)
            } catch (error: Throwable) {
                getSharedPreferences("counter", 0).edit()
                    .putString("tunnel_url", "")
                    .putString("tunnel_status", "error")
                    .apply()
                android.util.Log.e("InstallCounter", "Quick Tunnel failed to start", error)
            }
        }, "jarvis-quick-tunnel").start()
    }

    private external fun nativeStart(port: Int): String?

    private external fun nativeStop()

    override fun onDestroy() {
        try {
            nativeStop()
        } catch (_: UnsatisfiedLinkError) {
            // Native library was not loaded or tunnel never started.
        }
        getSharedPreferences("counter", 0).edit()
            .putString("tunnel_url", "")
            .putString("tunnel_status", "stopped")
            .apply()
        server?.stop()
        server = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object { private const val CHANNEL = "install_counter" }
}

private class InstallHttpServer(private val service: InstallReceiverService) : NanoHTTPD("127.0.0.1", 8765) {
    override fun serve(session: IHTTPSession): Response {
        if (session.method != Method.POST || session.uri != "/install") {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "NOT_FOUND")
        }
        val expected = service.getSharedPreferences("counter", 0).getString("token", null)
            ?: return newFixedLengthResponse(Response.Status.UNAUTHORIZED, MIME_PLAINTEXT, "UNAUTHORIZED")
        val authorization = session.headers["authorization"].orEmpty()
        val supplied = if (authorization.startsWith("Bearer ", ignoreCase = true)) authorization.substring(7) else ""
        if (!MessageDigest.isEqual(expected.toByteArray(), supplied.toByteArray())) {
            return newFixedLengthResponse(Response.Status.UNAUTHORIZED, MIME_PLAINTEXT, "UNAUTHORIZED")
        }
        val body = HashMap<String, String>()
        return try {
            session.parseBody(body)
            if (body["postData"]?.trim() != "INSTALL") {
                newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "INVALID_EVENT")
            } else {
                val prefs = service.getSharedPreferences("counter", 0)
                val count = prefs.getLong("count", 0L) + 1L
                prefs.edit().putLong("count", count).apply()
                newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "OK")
            }
        } catch (_: Exception) {
            newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "BAD_REQUEST")
        }
    }
}
