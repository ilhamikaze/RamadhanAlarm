package com.ias.ramadhanalarm.domain

import android.util.Log
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.DateComponents
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.ias.ramadhanalarm.domain.model.PrayerMoment
import com.ias.ramadhanalarm.domain.model.TodayTimes
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class PrayerCalculator {

    companion object {
        /**
         * GANTI INI:
         * Base URL endpoint proxy kamu (Vercel/Server) yang punya route /api/imsakiyah
         * Contoh: https://ramadhan-proxy.vercel.app
         */
        private const val BIMAS_BASE_URL = "https://YOUR-DEPLOY-DOMAIN.com"

        /**
         * GANTI INI:
         * Hash prov/kota dari Bimas (bukan nama "Banten/Serang")
         */
        private const val BIMAS_PROV_HASH = "PROV_HASH_DI_SINI"
        private const val BIMAS_KOTA_HASH = "KOTA_HASH_DI_SINI"

        private const val TAG = "PrayerCalculator"
    }

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Satu pintu kalkulasi:
     * 1) Coba ambil dari Bimas (proxy) -> paling akurat untuk Indonesia (sesuai Google/Bimas)
     * 2) Kalau gagal, fallback ke Adhan library (hisab)
     */
    fun calculateToday(
        lat: Double,
        lon: Double,
        zoneId: ZoneId,
        method: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        madhab: Madhab = Madhab.SHAFI,
        imsakMinutesBeforeFajr: Int = 10,
    ): TodayTimes {
        // 1) Prefer Bimas
        try {
            val bimas = fetchTodayFromBimas(
                zoneId = zoneId,
                provHash = BIMAS_PROV_HASH,
                kotaHash = BIMAS_KOTA_HASH,
                imsakMinutesBeforeFajr = imsakMinutesBeforeFajr
            )
            if (bimas != null) {
                return bimas
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bimas fetch failed, fallback to Adhan. Reason=${e.message}")
        }

        // 2) Fallback Adhan (hisab)
        return calculateTodayFromAdhan(
            lat = lat,
            lon = lon,
            zoneId = zoneId,
            method = method,
            madhab = madhab,
            imsakMinutesBeforeFajr = imsakMinutesBeforeFajr
        )
    }

    private fun calculateTodayFromAdhan(
        lat: Double,
        lon: Double,
        zoneId: ZoneId,
        method: CalculationMethod,
        madhab: Madhab,
        imsakMinutesBeforeFajr: Int,
    ): TodayTimes {
        val coords = Coordinates(latitude = lat, longitude = lon)

        // tanggal lokal sesuai timezone device
        val localDate: LocalDate = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(zoneId)
            .toLocalDate()

        val date = DateComponents(localDate.year, localDate.monthValue, localDate.dayOfMonth)

        val params: CalculationParameters = method.parameters
        params.madhab = madhab

        val pt = PrayerTimes(coordinates = coords, date = date, parameters = params)

        // Adhan library menghasilkan Date; pakai .time (millis) dari Date
        val fajrMillis = pt.fajr.time
        val dhuhrMillis = pt.dhuhr.time
        val asrMillis = pt.asr.time
        val maghribMillis = pt.maghrib.time
        val ishaMillis = pt.isha.time
        val imsakMillis = fajrMillis - (imsakMinutesBeforeFajr * 60_000L)

        return TodayTimes(
            imsak = PrayerMoment(timeMillis = imsakMillis),
            fajr = PrayerMoment(timeMillis = fajrMillis),
            dhuhr = PrayerMoment(timeMillis = dhuhrMillis),
            asr = PrayerMoment(timeMillis = asrMillis),
            maghrib = PrayerMoment(timeMillis = maghribMillis),
            isha = PrayerMoment(timeMillis = ishaMillis),
        )
    }

    /**
     * Ambil jadwal shalat bulanan dari proxy:
     * GET /api/imsakiyah?action=getShalat&prov=...&kota=...&tahun=YYYY&bulan=M
     *
     * Lalu pilih row tanggal hari ini, parse HH:mm jadi epoch millis.
     */
    private fun fetchTodayFromBimas(
        zoneId: ZoneId,
        provHash: String,
        kotaHash: String,
        imsakMinutesBeforeFajr: Int,
    ): TodayTimes? {
        if (BIMAS_BASE_URL.contains("YOUR-DEPLOY-DOMAIN", ignoreCase = true)) {
            Log.w(TAG, "BIMAS_BASE_URL belum di-set. Skip Bimas.")
            return null
        }
        if (provHash.isBlank() || kotaHash.isBlank() || provHash.contains("HASH") || kotaHash.contains("HASH")) {
            Log.w(TAG, "BIMAS_PROV_HASH / BIMAS_KOTA_HASH belum di-set. Skip Bimas.")
            return null
        }

        val today = LocalDate.now(zoneId)
        val tahun = today.year
        val bulan = today.monthValue
        val day = today.dayOfMonth

        val url =
            "$BIMAS_BASE_URL/api/imsakiyah?action=getShalat" +
                    "&prov=$provHash&kota=$kotaHash" +
                    "&tahun=$tahun&bulan=$bulan"

        val req = Request.Builder()
            .url(url)
            .get()
            .build()

        val resp = http.newCall(req).execute()
        val body = resp.body?.string().orEmpty()

        if (!resp.isSuccessful) {
            Log.w(TAG, "Bimas HTTP ${resp.code}. body=$body")
            return null
        }

        val root = JSONObject(body)
        if (!root.optBoolean("success", false)) {
            Log.w(TAG, "Bimas success=false. body=$body")
            return null
        }

        val dataAny = root.opt("data") ?: return null
        val arr: JSONArray = when (dataAny) {
            is JSONArray -> dataAny
            else -> JSONArray(dataAny.toString())
        }

        // Cari row hari ini
        val row = findBimasRowForDay(arr, day) ?: run {
            Log.w(TAG, "Bimas row not found for day=$day. body=$body")
            return null
        }

        // Field bisa beda-beda, jadi kita ambil pakai helper
        val imsakStr = pickTime(row, listOf("imsak"))
        val subuhStr = pickTime(row, listOf("subuh", "shubuh", "fajr"))
        val dzuhurStr = pickTime(row, listOf("dzuhur", "dhuhur", "zuhur", "dhuhr"))
        val asharStr = pickTime(row, listOf("ashar", "asar", "asr"))
        val maghribStr = pickTime(row, listOf("maghrib", "magrib"))
        val isyaStr = pickTime(row, listOf("isya", "isha"))

        // Wajib minimal ada subuh/maghrib untuk alarm Ramadan
        if (subuhStr == null || maghribStr == null || dzuhurStr == null || asharStr == null || isyaStr == null) {
            Log.w(TAG, "Bimas row missing required keys. row=$row")
            return null
        }

        val fajrMillis = hhmmToEpochMillis(subuhStr, zoneId)
        val imsakMillis = if (imsakStr != null) {
            hhmmToEpochMillis(imsakStr, zoneId)
        } else {
            fajrMillis - (imsakMinutesBeforeFajr * 60_000L)
        }

        val dhuhrMillis = hhmmToEpochMillis(dzuhurStr, zoneId)
        val asrMillis = hhmmToEpochMillis(asharStr, zoneId)
        val maghribMillis = hhmmToEpochMillis(maghribStr, zoneId)
        val ishaMillis = hhmmToEpochMillis(isyaStr, zoneId)

        return TodayTimes(
            imsak = PrayerMoment(timeMillis = imsakMillis),
            fajr = PrayerMoment(timeMillis = fajrMillis),
            dhuhr = PrayerMoment(timeMillis = dhuhrMillis),
            asr = PrayerMoment(timeMillis = asrMillis),
            maghrib = PrayerMoment(timeMillis = maghribMillis),
            isha = PrayerMoment(timeMillis = ishaMillis),
        )
    }

    private fun findBimasRowForDay(arr: JSONArray, day: Int): JSONObject? {
        val dayStr1 = day.toString()           // "2"
        val dayStr2 = day.toString().padStart(2, '0') // "02"

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue

            val d = obj.optString("tgl")
                .ifBlank { obj.optString("tanggal") }
                .ifBlank { obj.optString("date") }
                .trim()

            if (d == dayStr1 || d == dayStr2) return obj
        }
        return null
    }

    private fun pickTime(obj: JSONObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.optString(k).trim()
            if (v.isNotBlank() && v.contains(":")) return v
        }
        return null
    }

    private fun hhmmToEpochMillis(hhmm: String, zoneId: ZoneId): Long {
        val parts = hhmm.trim().split(":")
        val h = parts[0].toInt()
        val m = parts[1].toInt()
        val today = LocalDate.now(zoneId)
        return today.atTime(h, m).atZone(zoneId).toInstant().toEpochMilli()
    }
}