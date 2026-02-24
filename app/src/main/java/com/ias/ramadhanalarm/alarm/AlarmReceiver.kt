package com.ias.ramadhanalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: ""

        when (action) {
            "RAMADHAN_ALARM_TRIGGER" -> {
                val type = intent.getStringExtra("type") ?: "DEFAULT"
                val label = intent.getStringExtra("label") ?: "Ramadhan Alarm"

                // Tampilkan notifikasi alarm
                NotificationHelper(context).showAlarm(
                    notificationId = 9000 + type.hashCode(),
                    type = type,
                    title = label,
                    message = "Waktunya: $label"
                )
            }

            "RAMADHAN_ALARM_SNOOZE" -> {
                // implement snooze kalau kamu mau
                // (biasanya schedule ulang +5 menit)
            }

            "RAMADHAN_ALARM_STOP" -> {
                // implement stop kalau kamu mau
                // cancel notif atau stop activity alarm
            }
        }
    }
}