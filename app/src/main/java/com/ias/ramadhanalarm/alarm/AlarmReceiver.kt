package com.ias.ramadhanalarm.alarm

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type") ?: "GENERAL"

        NotificationHelper.ensureChannel(context)

        val title = when (type) {
            "IMSAK" -> "Waktu Imsak"
            "IFTAR" -> "Waktu Berbuka"
            else -> "Reminder"
        }

        val text = when (type) {
            "IMSAK" -> "Sudah masuk waktu imsak."
            "IFTAR" -> "Sudah masuk waktu berbuka."
            else -> "Pengingat."
        }

        // Android 13+ requires POST_NOTIFICATIONS permission
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notif = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(type.hashCode(), notif)
    }
}