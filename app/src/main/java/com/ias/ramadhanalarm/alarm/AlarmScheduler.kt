package com.ias.ramadhanalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun buildPendingIntent(type: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("type", type)
        }

        return PendingIntent.getBroadcast(
            context,
            type.hashCode(), // konsisten untuk IMSAK/IFTAR/TEST
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Jadwalkan alarm pada epochMillis tertentu (UTC millis).
     */
    fun scheduleInMillis(type: String, triggerAtMillis: Long) {
        // Android 12+ exact alarm rules: kalau tidak diizinkan, log saja
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val canExact = alarmManager.canScheduleExactAlarms()
            if (!canExact) {
                Log.w(
                    "RamadhanAlarm",
                    "Exact alarm not allowed. User may need to enable exact alarm permission in settings."
                )
                // app tetap jalan, tapi alarm exact bisa tidak akurat.
            }
        }

        val pi = buildPendingIntent(type)

        // Cancel dulu supaya tidak double
        alarmManager.cancel(pi)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pi
            )
        } else {
            alarmManager.setExact(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pi
            )
        }

        Log.d("RamadhanAlarm", "Exact alarm scheduled type=$type at=$triggerAtMillis")
    }

    /**
     * Cancel alarm berdasarkan type.
     */
    fun cancel(type: String) {
        val pi = buildPendingIntent(type)
        alarmManager.cancel(pi)
        Log.d("RamadhanAlarm", "Alarm canceled type=$type")
    }

    /**
     * Helper kalau kamu mau arahkan user ke settings exact alarm (Android 12+)
     * (opsional dipakai dari UI).
     */
    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }
}