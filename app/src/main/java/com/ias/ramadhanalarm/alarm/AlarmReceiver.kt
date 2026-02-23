package com.ias.ramadhanalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        val type = intent?.getStringExtra("type") ?: "UNKNOWN"

        if (action == "RAMADHAN_ALARM_STOP") {
            Log.d("RamadhanAlarm", "STOP pressed type=$type")
            // tutup notif yang terkait
            NotificationHelper(context).cancel(type.hashCode())
            return
        }

        if (action == "RAMADHAN_ALARM_SNOOZE") {
            NotificationHelper(context).cancel(type.hashCode())
            AlarmScheduler(context).scheduleInMillis(type, System.currentTimeMillis() + 5 * 60 * 1000L)
            return
        }

        val title = when (type) {
            "IMSAK" -> "Waktu Imsak"
            "IFTAR" -> "Waktu Berbuka (Maghrib)"
            "TEST" -> "Test Alarm"
            else -> "Ramadhan Alarm"
        }

        val message = when (type) {
            "IMSAK" -> "Saatnya bersiap puasa."
            "IFTAR" -> "Saatnya berbuka puasa."
            "TEST" -> "Notifikasi test berhasil."
            else -> "Reminder."
        }

        Log.d("RamadhanAlarm", "Alarm fired type=$type action=$action")

        NotificationHelper(context).showAlarm(
            notificationId = type.hashCode(),
            type = type,
            title = title,
            message = message
        )
    }
}