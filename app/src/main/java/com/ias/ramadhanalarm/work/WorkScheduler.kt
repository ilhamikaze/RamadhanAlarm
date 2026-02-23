package com.ias.ramadhanalarm.work

import android.content.Context
import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

object WorkSchedulers {
    private const val UNIQUE_DAILY_RESCHEDULE = "daily_reschedule_worker"

    fun ensureDailyReschedule(context: Context) {
        val wm = WorkManager.getInstance(context)

        val initialDelay = computeInitialDelayTo00_05()

        val req = PeriodicWorkRequestBuilder<RescheduleWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build()
            )
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_DAILY_RESCHEDULE,
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }

    fun runOnceNow(context: Context) {
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<RescheduleWorker>().build()
        )
    }

    private fun computeInitialDelayTo00_05(): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }
}