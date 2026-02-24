package com.ias.ramadhanalarm.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ias.ramadhanalarm.alarm.AlarmRescheduler

class RescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            // reschedule semua alarm hari ini (SAHUR, IMSAK, SUBUH, DZUHUR, ASHAR, MAGHRIB, ISHA)
            AlarmRescheduler.rescheduleToday(applicationContext)
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}