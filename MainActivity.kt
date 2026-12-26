package com.quranaudio.muslimpro

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class AdhanJsBridge(
    private val activity: MainActivity
) {
    @JavascriptInterface
    fun syncPrayerTimes(lat: Double, lng: Double, method: Int, school: Int) {
        PrayerScheduler.saveConfig(activity, lat, lng, method, school, true)
        PrayerScheduler.syncAndScheduleAsync(activity) { msg ->
            activity.runOnUiThread {
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun testAlarmIn10Seconds() {
        PrayerScheduler.scheduleTestAlarm(activity, 10)
        activity.runOnUiThread {
            Toast.makeText(activity, "Alarm tes disetel! Tutup aplikasi sekarang, bunyi dalam 10 detik.", Toast.LENGTH_LONG).show()
        }
    }

    @JavascriptInterface
    fun updateMediaNotification(title: String, artist: String, isPlaying: Boolean) {
        activity.runOnUiThread {
            activity.showMediaNotification(title, artist, isPlaying)
        }
    }

    @JavascriptInterface
    fun clearMediaNotification() {
        activity.runOnUiThread {
            activity.cancelMediaNotification()
        }
    }
}

class MainActivity : AppCompatActivity() {
    companion object {
        private const val APP_URL = "https://quran-audio-web.vercel.app/"
        private const val REQ_PERMS = 101
        private const val MEDIA_CHANNEL_ID = "quran_media_channel"
        private const val MEDIA_NOTIF_ID = 2002
        private const val ACTION_MEDIA_PREV = "com.quranaudio.muslimpro.MEDIA_PREV"
        private const val ACTION_MEDIA_TOGGLE = "com.quranaudio.muslimpro.MEDIA_TOGGLE"
        private const val ACTION_MEDIA_NEXT = "com.quranaudio.muslimpro.MEDIA_NEXT"
    }

    private lateinit var webView: WebView

    private val mediaControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_MEDIA_PREV -> webView.evaluateJavascript("window.__mediaPrev && window.__mediaPrev()", null)
                ACTION_MEDIA_TOGGLE -> webView.evaluateJavascript("window.__mediaToggle && window.__mediaToggle()", null)
                ACTION_MEDIA_NEXT -> webView.evaluateJavascript("window.__mediaNext && window.__mediaNext()", null)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        createMediaNotificationChannel()
        registerMediaReceiver()

        webView = findViewById(R.id.webview)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            setGeolocationEnabled(true)
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.addJavascriptInterface(AdhanJsBridge(this), "AndroidAdhan")
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                callback.invoke(origin, true, false)
            }
        }

        webView.loadUrl(APP_URL)

        requestRequiredPermissions()
        PrayerScheduler.syncAndScheduleAsync(this)
    }

    private fun createMediaNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                MEDIA_CHANNEL_ID,
                "Pemutar Murottal",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menampilkan surat dan qari yang sedang diputar"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun registerMediaReceiver() {
        val filter = IntentFilter().apply {
            addAction(ACTION_MEDIA_PREV)
            addAction(ACTION_MEDIA_TOGGLE)
            addAction(ACTION_MEDIA_NEXT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(mediaControlReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(mediaControlReceiver, filter)
        }
    }

    fun showMediaNotification(title: String, artist: String, isPlaying: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(this, 0, openIntent, flags)
        val prevPi = PendingIntent.getBroadcast(this, 1, Intent(ACTION_MEDIA_PREV).setPackage(packageName), flags)
        val togglePi = PendingIntent.getBroadcast(this, 2, Intent(ACTION_MEDIA_TOGGLE).setPackage(packageName), flags)
        val nextPi = PendingIntent.getBroadcast(this, 3, Intent(ACTION_MEDIA_NEXT).setPackage(packageName), flags)

        val notif = NotificationCompat.Builder(this, MEDIA_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_qamp)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(contentPi)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Sebelumnya", prevPi)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Jeda" else "Putar",
                togglePi
            )
            .addAction(android.R.drawable.ic_media_next, "Berikutnya", nextPi)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(MEDIA_NOTIF_ID, notif)
    }

    fun cancelMediaNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(MEDIA_NOTIF_ID)
    }

    override fun onDestroy() {
        try { unregisterReceiver(mediaControlReceiver) } catch (_: Exception) {}
        cancelMediaNotification()
        super.onDestroy()
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQ_PERMS)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (_: Exception) {}
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
