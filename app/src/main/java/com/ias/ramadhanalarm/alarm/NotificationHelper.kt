package com.ias.ramadhanalarm.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ias.ramadhanalarm.MainActivity
import com.ias.ramadhanalarm.R

class NotificationHelper(private val context: Context) {

    private val channelDefault = "ramadhan_alarm_default"
    private val channelImsak = "ramadhan_alarm_imsak"
    private val channelIftar = "ramadhan_alarm_iftar"

    private fun buildSoundUri(type: String): Uri? {
        return try {
            val resId = when (type) {
                "IMSAK" -> R.raw.imsak
                "IFTAR" -> R.raw.iftar
                else -> 0
            }
            if (resId == 0) android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
            else Uri.parse("android.resource://${context.packageName}/$resId")
        } catch (_: Throwable) {
            android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
        }
    }

    private fun ensureChannel(type: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        fun createIfNotExist(id: String, name: String, desc: String, sound: Uri?) {
            // NOTE: channel tidak bisa diubah suaranya setelah dibuat.
            // Kalau kamu ubah sound, harus uninstall app / hapus channel.
            val existing = nm.getNotificationChannel(id)
            if (existing != null) return

            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(id, name, importance).apply {
                description = desc
                enableVibration(true)
                setShowBadge(true)

                if (sound != null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(sound, attrs)
                }
            }
            nm.createNotificationChannel(channel)
        }

        createIfNotExist(
            channelDefault,
            "Ramadhan Alarm",
            "Notifikasi Ramadhan Alarm",
            android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
        )

        createIfNotExist(
            channelImsak,
            "Ramadhan Alarm - Imsak",
            "Alarm waktu Imsak",
            buildSoundUri("IMSAK")
        )

        createIfNotExist(
            channelIftar,
            "Ramadhan Alarm - Iftar",
            "Alarm waktu Iftar",
            buildSoundUri("IFTAR")
        )
    }

    fun showAlarm(notificationId: Int, type: String, title: String, message: String) {
        ensureChannel(type)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPi = PendingIntent.getActivity(
            context,
            1001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = "RAMADHAN_ALARM_STOP"
            putExtra("type", type)
        }
        val stopPi = PendingIntent.getBroadcast(
            context,
            2001 + type.hashCode(),
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = "RAMADHAN_ALARM_SNOOZE"
            putExtra("type", type)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            2101 + type.hashCode(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fsIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("type", type)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            3001 + type.hashCode(),
            fsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelForNotif = when (type) {
            "IMSAK" -> channelImsak
            "IFTAR" -> channelIftar
            else -> channelDefault
        }

        val builder = NotificationCompat.Builder(context, channelForNotif)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(openAppPi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(longArrayOf(0, 700, 250, 700, 250, 700))
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, "SNOOZE 5m", snoozePi)
            .addAction(0, "STOP", stopPi)

        // Android < O: sound bisa per-notification
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(buildSoundUri(type))
        }

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    fun cancel(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}