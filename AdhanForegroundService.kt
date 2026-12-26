package com.quranaudio.muslimpro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AdhanForegroundService : Service() {
    companion object {
        const val CHANNEL_ID = "quran_audio_adhan_channel"
        const val ACTION_STOP = "com.quranaudio.muslimpro.ACTION_STOP_ADHAN"
        private const val NOTIF_ID = 7701
    }

    private var player: MediaPlayer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAdhan()
            stopSelf()
            return START_NOT_STICKY
        }

        val prayerName = intent?.getStringExtra("prayer_name") ?: "Salat"
        val prayerTime = intent?.getStringExtra("prayer_time") ?: ""
        createChannel()

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AdhanForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_qamp)
            .setContentTitle("Waktu $prayerName Telah Tiba")
            .setContentText(if (prayerTime.isNotEmpty()) "Saatnya salat $prayerName ($prayerTime)" else "Saatnya menunaikan salat $prayerName")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Matikan Azan", stopIntent)
            .build()

        startForeground(NOTIF_ID, notif)
        startAdhanAudio()
        return START_NOT_STICKY
    }

    private fun startAdhanAudio() {
        stopAdhan()
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            // If user places res/raw/adhan.mp3 in GitHub, play it offline!
            val rawId = resources.getIdentifier("adhan", "raw", packageName)
            if (rawId != 0) {
                player = MediaPlayer.create(this, rawId)?.apply {
                    setAudioAttributes(attrs)
                    setOnCompletionListener { stopSelf() }
                    start()
                }
            } else {
                // Fallback: play Android default alarm sound reliably offline
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                player = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(this@AdhanForegroundService, uri)
                    isLooping = false
                    setOnCompletionListener { stopSelf() }
                    prepare()
                    start()
                }
            }
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private fun stopAdhan() {
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {}
        player = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Alarm Azan Otomatis",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi dan suara azan tepat waktu saat aplikasi ditutup"
                enableVibration(true)
            }
            nm.createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        stopAdhan()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
