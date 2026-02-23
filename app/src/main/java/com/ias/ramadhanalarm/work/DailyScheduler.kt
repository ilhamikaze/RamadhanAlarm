package com.ias.ramadhanalarm.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object DailyScheduler {

    private const val WORK_NAME_DAILY = "ramadhan_daily_reschedule"

    fun scheduleDailyReschedule(context: Context) {
        val initialDelay = computeInitialDelayMinutes(hour = 0, minute = 5)

        val req = PeriodicWorkRequestBuilder<RescheduleWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME_DAILY,
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }

    private fun computeInitialDelayMinutes(hour: Int, minute: Int): Long {
        val now = ZonedDateTime.now()
        var next = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val dur = Duration.between(now, next)
        return dur.toMinutes()
    }
}