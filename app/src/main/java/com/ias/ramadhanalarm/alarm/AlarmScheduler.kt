package com.ias.ramadhanalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

class AlarmScheduler(private val context: Context) {

    private val alarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleInMillis(type: String, triggerAtMillis: Long) {
        val am = alarmManager ?: return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "RAMADHAN_ALARM_$type"
            putExtra("type", type)
        }

        val pi = PendingIntent.getBroadcast(
            context,
            type.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        am.cancel(pi)

        val canExact = canScheduleExact(am)

        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                Log.d("RamadhanAlarm", "Exact alarm scheduled: $type")
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                Log.w("RamadhanAlarm", "Exact alarm not allowed, fallback set(): $type")
            }
        } catch (e: Exception) {
            Log.e("RamadhanAlarm", "Failed scheduling alarm", e)
            am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun getExactAlarmSettingsIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        } else null
    }

    private fun canScheduleExact(am: AlarmManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
    }
}