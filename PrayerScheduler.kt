package com.quranaudio.muslimpro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

object PrayerScheduler {
    private const val PREFS = "qamp_adhan_prefs"
    private const val KEY_LAT = "lat"
    private const val KEY_LNG = "lng"
    private const val KEY_METHOD = "method"
    private const val KEY_SCHOOL = "school"
    private const val KEY_ENABLED = "enabled"

    // Default coordinates: Semarang, Jawa Tengah
    private const val DEFAULT_LAT = -6.9932
    private const val DEFAULT_LNG = 110.4203

    private val PRAYER_KEYS = listOf(
        "Fajr" to Pair("Subuh", 1001),
        "Dhuhr" to Pair("Zuhur", 1002),
        "Asr" to Pair("Asar", 1003),
        "Maghrib" to Pair("Magrib", 1004),
        "Isha" to Pair("Isya", 1005)
    )

    fun saveConfig(context: Context, lat: Double, lng: Double, method: Int = 20, school: Int = 0, enabled: Boolean = true) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAT, lat.toString())
            .putString(KEY_LNG, lng.toString())
            .putInt(KEY_METHOD, method)
            .putInt(KEY_SCHOOL, school)
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
    }

    fun syncAndScheduleAsync(context: Context, onDone: ((String) -> Unit)? = null) {
        val appCtx = context.applicationContext
        if (!isEnabled(appCtx)) {
            cancelAll(appCtx)
            onDone?.invoke("Alarm azan dinonaktifkan")
            return
        }
        val prefs = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: DEFAULT_LAT
        val lng = prefs.getString(KEY_LNG, null)?.toDoubleOrNull() ?: DEFAULT_LNG
        val method = prefs.getInt(KEY_METHOD, 20)
        val school = prefs.getInt(KEY_SCHOOL, 0)

        thread {
            try {
                val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
                val apiUrl = "https://api.aladhan.com/v1/timings/$dateStr?latitude=$lat&longitude=$lng&method=$method&school=$school"
                val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val timings = JSONObject(body).getJSONObject("data").getJSONObject("timings")
                var count = 0
                for ((key, info) in PRAYER_KEYS) {
                    val raw = timings.optString(key, "").split(" ").firstOrNull() ?: continue
                    val parts = raw.split(":")
                    if (parts.size < 2) continue
                    val h = parts[0].toIntOrNull() ?: continue
                    val m = parts[1].toIntOrNull() ?: continue
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, h)
                        set(Calendar.MINUTE, m)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) {
                            add(Calendar.DAY_OF_YEAR, 1)
                        }
                    }
                    scheduleExact(appCtx, info.second, info.first, raw, cal.timeInMillis)
                    count++
                }
                onDone?.invoke("Jadwal azan aktif ($count waktu)")
            } catch (e: Exception) {
                onDone?.invoke("Gagal sinkron jadwal azan: ${e.message}")
            }
        }
    }

    fun scheduleExact(context: Context, requestCode: Int, prayerName: String, timeStr: String, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AdhanAlarmReceiver::class.java).apply {
            putExtra("prayer_name", prayerName)
            putExtra("prayer_time", timeStr)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 10) {
        val trigger = System.currentTimeMillis() + (delaySeconds * 1000L)
        scheduleExact(context, 9999, "Tes Azan", "Sekarang", trigger)
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for ((_, info) in PRAYER_KEYS) {
            val intent = Intent(context, AdhanAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context, info.second, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }
}
