package com.ias.ramadhanalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.ias.ramadhanalarm.work.RescheduleWorker

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Jangan eksekusi network langsung di BroadcastReceiver.
        // Enqueue WorkManager untuk reschedule alarm.
        val work = OneTimeWorkRequestBuilder<RescheduleWorker>().build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "ramadhan_reschedule_on_boot",
            ExistingWorkPolicy.REPLACE,
            work
        )
    }
}