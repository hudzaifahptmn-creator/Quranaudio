package com.quranaudio.muslimpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Bangunkan CPU sementara (30 detik) agar tidak langsung tidur lagi saat layar mati
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "QuranAudio::AdhanReceiverWakeLock"
        )
        wakeLock.acquire(30_000L)

        try {
            val prayerName = intent.getStringExtra("prayer_name") ?: "Salat"
            val prayerTime = intent.getStringExtra("prayer_time") ?: ""

            val svcIntent = Intent(context, AdhanForegroundService::class.java).apply {
                putExtra("prayer_name", prayerName)
                putExtra("prayer_time", prayerTime)
            }
            ContextCompat.startForegroundService(context, svcIntent)

            // Jadwalkan ulang alarm salat berikutnya secara otomatis
            PrayerScheduler.syncAndScheduleAsync(context)
        } finally {
            // Biarkan WakeLock otomatis lepas dalam 30 detik agar service punya waktu cukup untuk menyalakan audio
        }
    }
}
