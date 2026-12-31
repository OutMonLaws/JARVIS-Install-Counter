package com.jarvis.installcounter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.security.SecureRandom
import android.util.Base64

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("counter", MODE_PRIVATE) }
    private lateinit var countView: TextView
    private lateinit var statusView: TextView
    private lateinit var tokenView: TextView
    private lateinit var tunnelView: TextView
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshTask = object : Runnable {
        override fun run() {
            if (::countView.isInitialized) refresh()
            refreshHandler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!prefs.contains("token")) rotateToken()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }
        countView = TextView(this).apply { textSize = 42f; text = "0"; gravity = android.view.Gravity.CENTER }
        statusView = TextView(this).apply { textSize = 16f; gravity = android.view.Gravity.CENTER }
        tokenView = TextView(this).apply { textSize = 12f; setTextIsSelectable(true) }
        tunnelView = TextView(this).apply { textSize = 13f; setTextIsSelectable(true) }
        val start = Button(this).apply { text = "Запустить приём событий"; setOnClickListener { startReceiver() } }
        val stop = Button(this).apply {
            text = "Остановить"
            setOnClickListener {
                prefs.edit().putBoolean("auto_start_enabled", false).apply()
                stopService(Intent(this@MainActivity, InstallReceiverService::class.java))
                statusView.text = "Приём остановлен. Автозапуск отключён."
            }
        }
        val copy = Button(this).apply {
            text = "Скопировать ключ доступа"
            setOnClickListener {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Install counter token", prefs.getString("token", "")))
                statusView.text = "Ключ скопирован"
            }
        }
        val copyTunnel = Button(this).apply {
            text = "Скопировать адрес туннеля"
            setOnClickListener {
                val url = prefs.getString("tunnel_url", "").orEmpty()
                if (url.isNotBlank()) {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Tunnel URL", url))
                    statusView.text = "Адрес туннеля скопирован"
                } else {
                    statusView.text = "Туннель ещё не подключён"
                }
            }
        }
        val rotate = Button(this).apply {
            text = "СМЕНИТЬ СЕКРЕТНЫЙ КЛЮЧ"
            setOnClickListener {
                rotateToken()
                statusView.text = "Ключ заменён. Старый ключ больше не действует."
            }
        }
        root.addView(TextView(this).apply { text = "J.A.R.V.I.S Install Counter"; textSize = 22f })
        root.addView(countView)
        root.addView(TextView(this).apply { text = "Всего принятых событий INSTALL"; gravity = android.view.Gravity.CENTER })
        root.addView(statusView)
        root.addView(tunnelView)
        root.addView(start)
        root.addView(stop)
        root.addView(copy)
        root.addView(copyTunnel)
        root.addView(rotate)
        root.addView(TextView(this).apply { text = "Секретный ключ для отправителей:" })
        root.addView(tokenView)
        setContentView(root)
        refresh()
    }

    private fun rotateToken() {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val token = Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)
        prefs.edit().putString("token", token).apply()
        if (::tokenView.isInitialized) tokenView.text = token
    }

    private fun startReceiver() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
        try {
            startForegroundService(Intent(this, InstallReceiverService::class.java))
            prefs.edit().putBoolean("auto_start_enabled", true).apply()
            statusView.text = "Приём запущен. Автозапуск после перезагрузки включён."
        } catch (_: RuntimeException) {
            prefs.edit().putBoolean("auto_start_enabled", false).apply()
            statusView.text = "Не удалось запустить службу. Открой приложение и попробуй снова."
        }
    }

    private fun refresh() {
        countView.text = prefs.getLong("count", 0L).toString()
        tokenView.text = prefs.getString("token", "")
        val tunnelStatus = prefs.getString("tunnel_status", "not_started")
        val tunnelUrl = prefs.getString("tunnel_url", "").orEmpty()
        tunnelView.text = when (tunnelStatus) {
            "connected" -> "Туннель подключён:\\n$tunnelUrl"
            "error" -> "Туннель: ошибка подключения"
            "stopped" -> "Туннель остановлен"
            else -> "Туннель: подключение не установлено"
        }
    }

    override fun onResume() { super.onResume(); refreshHandler.post(refreshTask) }

    override fun onPause() { refreshHandler.removeCallbacks(refreshTask); super.onPause() }
}
