package com.ias.ramadhanalarm.domain

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.time.ZoneId

class PrayerCalculator {

    /**
     * Versi yang KOMPATIBEL dengan AlarmRescheduler kamu:
     * PrayerCalculator().calculateToday(
     *   lat = ...,
     *   lon = ...,
     *   zoneId = ZoneId.systemDefault(),
     *   imsakMinutesBeforeFajr = 10
     * )
     */
    fun calculateToday(
        lat: Double,
        lon: Double,
        zoneId: ZoneId,
        imsakMinutesBeforeFajr: Int = 10
    ): PrayerTimesToday {

        val tz: TimeZone = TimeZone.getTimeZone(zoneId.id)
        val cal = Calendar.getInstance(tz)

        val dateComponents = DateComponents(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1, // 0-based -> 1-based
            cal.get(Calendar.DAY_OF_MONTH)
        )

        val params: CalculationParameters = CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters

        // Adhan (Java) -> positional args
        val coordinates = Coordinates(lat, lon)
        val pt = PrayerTimes(coordinates, dateComponents, params)

        // Imsak = fajr - X menit
        val fajr = pt.fajr
        val imsak = Date(fajr.time - (imsakMinutesBeforeFajr.toLong() * 60_000L))

        return PrayerTimesToday(
            imsak = imsak,
            fajr = pt.fajr,
            dhuhr = pt.dhuhr,
            asr = pt.asr,
            maghrib = pt.maghrib,
            isha = pt.isha
        )
    }
}

/**
 * Model yang dipakai AlarmRescheduler kamu:
 * times.imsak / times.fajr / times.dhuhr / times.asr / times.maghrib / times.isha
 */
data class PrayerTimesToday(
    val imsak: Date,
    val fajr: Date,
    val dhuhr: Date,
    val asr: Date,
    val maghrib: Date,
    val isha: Date
)

/**
 * Biar kode kamu bisa pakai .timeMillis (seperti di AlarmRescheduler).
 */
val Date.timeMillis: Long
    get() = this.time