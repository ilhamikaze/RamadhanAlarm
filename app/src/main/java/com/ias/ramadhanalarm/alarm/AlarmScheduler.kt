package com.ias.ramadhanalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ias.ramadhanalarm.domain.model.PrayerRow

object AlarmScheduler {

    fun scheduleAll(context: Context, rows: List<PrayerRow>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()

        rows.forEach { row ->
            // skip jadwal yang sudah lewat
            if (row.timeMillis <= now) return@forEach

            val pi = buildPendingIntent(context, row)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, row.timeMillis, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, row.timeMillis, pi)
            }
        }
    }

    fun cancelAll(context: Context, rows: List<PrayerRow>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        rows.forEach { row ->
            val pi = buildPendingIntent(context, row)
            am.cancel(pi)
        }
    }

    private fun buildPendingIntent(context: Context, row: PrayerRow): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "RAMADHAN_ALARM_TRIGGER"
            putExtra("type", row.key)   // SAHUR/IMSAK/MAGHRIB/...
            putExtra("label", row.label)
            putExtra("timeMillis", row.timeMillis)
        }

        val reqCode = (10000 + row.key.hashCode()).absoluteValue()

        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun Int.absoluteValue(): Int = if (this < 0) -this else this
}