package com.ias.ramadhanalarm.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

object WorkScheduler {

    private const val WORK_NAME_RESCHEDULE = "ramadhan_reschedule_today"

    fun enqueueRescheduleNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<RescheduleWorker>().build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME_RESCHEDULE,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}