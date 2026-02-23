package com.ias.ramadhanalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ias.ramadhanalarm.work.WorkSchedulers

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            Log.d("RamadhanAlarm", "BootReceiver: ensure daily worker + run once")
            WorkSchedulers.ensureDailyReschedule(context)
            WorkSchedulers.runOnceNow(context)
        }
    }
}