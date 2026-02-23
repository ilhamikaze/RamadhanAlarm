package com.ias.ramadhanalarm.alarm

import android.content.Context
import android.util.Log
import com.ias.ramadhanalarm.data.LocationProvider
import com.ias.ramadhanalarm.domain.PrayerCalculator
import com.ias.ramadhanalarm.domain.model.PrayerRow
import java.time.ZoneId

class AlarmRescheduler(private val context: Context) {

    suspend fun scheduleImsakAndIftarToday(): String {
        Log.d("RamadhanAlarm", "Rescheduling Imsak/Iftar via AlarmRescheduler...")

        val loc = LocationProvider(context).getLastKnownLatLon()
            ?: return "Lokasi belum tersedia (nyalakan GPS lalu coba lagi)."

        val zoneId = ZoneId.systemDefault()

        val times = PrayerCalculator().calculateToday(
            lat = loc.lat,
            lon = loc.lon,
            zoneId = zoneId,
            imsakMinutesBeforeFajr = 10
        )

        val scheduler = AlarmScheduler(context)

        // Pakai timeMillis (bukan .time)
        scheduler.scheduleInMillis("IMSAK", times.imsak.timeMillis)
        scheduler.scheduleInMillis("IFTAR", times.maghrib.timeMillis)

        Log.d(
            "RamadhanAlarm",
            "Scheduled IMSAK=${times.imsak.timeMillis} IFTAR=${times.maghrib.timeMillis}"
        )

        return "Alarm set: IMSAK & IFTAR (hari ini)."
    }

    // Step 12.3 helper untuk UI (jadwal hari ini)
    suspend fun getTodayScheduleRows(): List<PrayerRow>? {
        val loc = LocationProvider(context).getLastKnownLatLon() ?: return null
        val zoneId = ZoneId.systemDefault()

        val times = PrayerCalculator().calculateToday(
            lat = loc.lat,
            lon = loc.lon,
            zoneId = zoneId,
            imsakMinutesBeforeFajr = 10
        )

        return listOf(
            PrayerRow("IMSAK", "Imsak", times.imsak.timeMillis),
            PrayerRow("FAJR", "Subuh", times.fajr.timeMillis),
            PrayerRow("DHUHR", "Dzuhur", times.dhuhr.timeMillis),
            PrayerRow("ASR", "Ashar", times.asr.timeMillis),
            PrayerRow("MAGHRIB", "Maghrib", times.maghrib.timeMillis),
            PrayerRow("ISHA", "Isya", times.isha.timeMillis),
        )
    }
}