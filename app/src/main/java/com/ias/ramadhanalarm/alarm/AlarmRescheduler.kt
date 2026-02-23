package com.ias.ramadhanalarm.alarm

import android.content.Context
import android.util.Log
import com.ias.ramadhanalarm.data.LocationProvider
import com.ias.ramadhanalarm.domain.PrayerCalculator
import com.ias.ramadhanalarm.domain.model.PrayerRow
import com.ias.ramadhanalarm.domain.timeMillis
import java.time.ZoneId

class AlarmRescheduler(private val context: Context) {

    private val fallbackLat = -6.200000
    private val fallbackLon = 106.816666

    suspend fun scheduleImsakAndIftarToday(): String {
        return try {
            val loc = LocationProvider(context).getCurrentLatLon(timeoutMs = 8_000L)
            val lat = loc?.lat ?: fallbackLat
            val lon = loc?.lon ?: fallbackLon

            val zoneId = ZoneId.systemDefault()

            val times = PrayerCalculator().calculateToday(
                lat = lat,
                lon = lon,
                zoneId = zoneId,
                imsakMinutesBeforeFajr = 10
            )

            val scheduler = AlarmScheduler(context)

            val now = System.currentTimeMillis()
            val imsakMs = normalizeIfPast(times.imsak.timeMillis, now)
            val iftarMs = normalizeIfPast(times.maghrib.timeMillis, now)

            scheduler.scheduleInMillis("IMSAK", imsakMs)
            scheduler.scheduleInMillis("IFTAR", iftarMs)

            "Alarm set: IMSAK & IFTAR."
        } catch (t: Throwable) {
            Log.e("RamadhanAlarm", "scheduleImsakAndIftarToday error", t)
            "Error set alarm: ${t.message ?: "unknown"}"
        }
    }

    suspend fun getTodayScheduleRows(): List<PrayerRow> {
        return try {
            val loc = LocationProvider(context).getCurrentLatLon(timeoutMs = 8_000L)
            val lat = loc?.lat ?: fallbackLat
            val lon = loc?.lon ?: fallbackLon

            val zoneId = ZoneId.systemDefault()

            val times = PrayerCalculator().calculateToday(
                lat = lat,
                lon = lon,
                zoneId = zoneId,
                imsakMinutesBeforeFajr = 10
            )

            listOf(
                PrayerRow("IMSAK", "Imsak", times.imsak.timeMillis),
                PrayerRow("FAJR", "Subuh", times.fajr.timeMillis),
                PrayerRow("DHUHR", "Dzuhur", times.dhuhr.timeMillis),
                PrayerRow("ASR", "Ashar", times.asr.timeMillis),
                PrayerRow("MAGHRIB", "Maghrib", times.maghrib.timeMillis),
                PrayerRow("ISHA", "Isya", times.isha.timeMillis),
            )
        } catch (t: Throwable) {
            emptyList()
        }
    }

    fun cancelRamadhanAlarms() {
        try {
            val scheduler = AlarmScheduler(context)
            scheduler.cancel("IMSAK")
            scheduler.cancel("IFTAR")
        } catch (t: Throwable) {
            Log.e("RamadhanAlarm", "cancelRamadhanAlarms error", t)
        }
    }

    private fun normalizeIfPast(triggerAtMillis: Long, now: Long): Long {
        return if (triggerAtMillis > now) triggerAtMillis else triggerAtMillis + 24L * 60L * 60L * 1000L
    }
}