package com.ias.ramadhanalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ias.ramadhanalarm.work.WorkScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            Log.d("RamadhanAlarm", "BootReceiver: enqueue reschedule worker")
            WorkScheduler.enqueueRescheduleNow(context)
        }
    }
}