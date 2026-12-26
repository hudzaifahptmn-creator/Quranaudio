package com.quranaudio.muslimpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra("prayer_name") ?: "Salat"
        val prayerTime = intent.getStringExtra("prayer_time") ?: ""

        val svcIntent = Intent(context, AdhanForegroundService::class.java).apply {
            putExtra("prayer_name", prayerName)
            putExtra("prayer_time", prayerTime)
        }
        ContextCompat.startForegroundService(context, svcIntent)

        // Reschedule upcoming prayer alarms automatically for the next day
        PrayerScheduler.syncAndScheduleAsync(context)
    }
}
