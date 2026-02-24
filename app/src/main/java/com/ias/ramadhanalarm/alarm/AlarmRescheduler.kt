package com.ias.ramadhanalarm.alarm

import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.ias.ramadhanalarm.domain.model.PrayerRow
import com.ias.ramadhanalarm.network.ApiClient
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.coroutines.resume

object AlarmRescheduler {

    suspend fun rescheduleToday(context: Context) {
        val rows = getTodayScheduleRows(context)
        if (rows.isNotEmpty()) {
            AlarmScheduler.scheduleAll(context, rows)
        }
    }

    suspend fun getTodayScheduleRows(context: Context): List<PrayerRow> {
        val loc = getCurrentLatLon(context) ?: return emptyList()
        val lat = loc.first
        val lon = loc.second

        val today = LocalDate.now()
        val dateStr = String.format(
            "%02d-%02d-%04d",
            today.dayOfMonth,
            today.monthValue,
            today.year
        ) // dd-MM-yyyy

        val apiRes = ApiClient.aladhanApi.timingsByCoordinates(
            date = dateStr,
            latitude = lat,
            longitude = lon,
            method = 11
        )

        if (apiRes.code != 200) return emptyList()

        val t = apiRes.data.timings

        fun extractHHmm(raw: String): String? {
            val m = Regex("""\b(\d{2}:\d{2})\b""").find(raw)
            return m?.groupValues?.get(1)
        }

        fun todayMillisFromHHmm(hhmm: String): Long {
            val zone = ZoneId.systemDefault()
            val d = LocalDate.now(zone)
            val time = LocalTime.parse(hhmm)
            return ZonedDateTime.of(d, time, zone).toInstant().toEpochMilli()
        }

        val imsakHHmm = extractHHmm(t.imsak) ?: return emptyList()
        val fajrHHmm = extractHHmm(t.fajr) ?: return emptyList()
        val dhuhrHHmm = extractHHmm(t.dhuhr) ?: return emptyList()
        val asrHHmm = extractHHmm(t.asr) ?: return emptyList()
        val maghribHHmm = extractHHmm(t.maghrib) ?: return emptyList()
        val ishaHHmm = extractHHmm(t.isha) ?: return emptyList()

        val imsakMs = todayMillisFromHHmm(imsakHHmm)
        val sahurMs = imsakMs - (60L * 60L * 1000L) // 1 jam sebelum imsak

        return listOf(
            PrayerRow(key = "SAHUR", label = "Sahur (+1 jam)", timeMillis = sahurMs),
            PrayerRow(key = "IMSAK", label = "Imsak", timeMillis = imsakMs),
            PrayerRow(key = "SUBUH", label = "Subuh", timeMillis = todayMillisFromHHmm(fajrHHmm)),
            PrayerRow(key = "DZUHUR", label = "Dzuhur", timeMillis = todayMillisFromHHmm(dhuhrHHmm)),
            PrayerRow(key = "ASHAR", label = "Ashar", timeMillis = todayMillisFromHHmm(asrHHmm)),
            PrayerRow(key = "MAGHRIB", label = "Maghrib", timeMillis = todayMillisFromHHmm(maghribHHmm)),
            PrayerRow(key = "ISHA", label = "Isya", timeMillis = todayMillisFromHHmm(ishaHHmm)),
        )
    }

    private suspend fun getCurrentLatLon(context: Context): Pair<Double, Double>? {
        val fused = LocationServices.getFusedLocationProviderClient(context)

        val last = suspendCancellableCoroutine<android.location.Location?> { cont ->
            fused.lastLocation
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
        if (last != null) return Pair(last.latitude, last.longitude)

        return suspendCancellableCoroutine { cont ->
            fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc == null) cont.resume(null) else cont.resume(Pair(loc.latitude, loc.longitude))
                }
                .addOnFailureListener { cont.resume(null) }
        }
    }
}