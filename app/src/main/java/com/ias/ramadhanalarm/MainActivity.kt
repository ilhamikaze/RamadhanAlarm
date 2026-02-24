package com.ias.ramadhanalarm

import android.Manifest
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.ias.ramadhanalarm.network.ApiClient
import com.ias.ramadhanalarm.ui.RamadanHeader
import com.ias.ramadhanalarm.work.WorkSchedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Locale
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    MainScreen()
                }
            }
        }
    }
}

private data class UiRow(val label: String, val timeText: String)

@Composable
private fun MainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasLocationPermission by remember { mutableStateOf(false) }
    var hasNotifPermission by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Idle") }

    var areaText by remember { mutableStateOf("-") }
    var rows by remember { mutableStateOf<List<UiRow>>(emptyList()) }

    var nextPrayerName by remember { mutableStateOf("-") }
    var nextPrayerTime by remember { mutableStateOf("--:--") }

    var remainingIftar by remember { mutableStateOf("--:--:--") }
    var remainingImsak by remember { mutableStateOf("--:--:--") }

    // Jam sekarang auto
    val timeStringNow by produceState(initialValue = "") {
        while (true) {
            value = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            delay(1_000)
        }
    }

    // Hijri auto
    val hijriString by remember { mutableStateOf(buildHijriString()) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission =
            (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                    (perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    // Auto request permission (hanya kalau belum granted)
    LaunchedEffect(hasLocationPermission, hasNotifPermission) {
        if (!hasLocationPermission) {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
        if (Build.VERSION.SDK_INT >= 33 && !hasNotifPermission) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (Build.VERSION.SDK_INT < 33) {
            hasNotifPermission = true
        }
    }

    suspend fun loadAll() {
        loading = true
        try {
            if (!hasLocationPermission) {
                status = "Location permission not granted"
                rows = emptyList()
                nextPrayerName = "-"
                nextPrayerTime = "--:--"
                remainingIftar = "--:--:--"
                remainingImsak = "--:--:--"
                return
            }

            val loc = getCurrentLatLon(context)
            if (loc == null) {
                status = "Lokasi belum tersedia."
                rows = emptyList()
                nextPrayerName = "-"
                nextPrayerTime = "--:--"
                remainingIftar = "--:--:--"
                remainingImsak = "--:--:--"
                return
            }

            val lat = loc.first
            val lon = loc.second

            areaText = reverseGeocode(context, lat, lon) ?: "Unknown"

            // ====== AlAdhan API ======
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

            if (apiRes.code != 200) {
                throw IllegalStateException("AlAdhan API error: ${apiRes.status}")
            }

            val t = apiRes.data.timings

            // Simpan raw string (parser akan ambil HH:mm)
            rows = listOf(
                UiRow("Imsak", t.imsak),
                UiRow("Subuh", t.fajr),
                UiRow("Dzuhur", t.dhuhr),
                UiRow("Ashar", t.asr),
                UiRow("Maghrib", t.maghrib),
                UiRow("Isya", t.isha),
            )

            status = "Jadwal loaded"

            WorkSchedulers.ensureDailyReschedule(context)
            WorkSchedulers.runOnceNow(context)
        } catch (e: Throwable) {
            status = "Error: ${e.message}"
        } finally {
            loading = false
        }
    }

    // Load otomatis setelah lokasi granted
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) loadAll()
    }

    // Countdown + Next Prayer (robust parser, no crash)
    LaunchedEffect(rows) {

        fun extractHHmm(raw: String): String? {
            val m = Regex("""\b(\d{2}:\d{2})\b""").find(raw)
            return m?.groupValues?.get(1)
        }

        fun parseTodayMillis(rawTime: String): Long {
            val hhmm = extractHHmm(rawTime) ?: return 0L
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val t = LocalTime.parse(hhmm)
            return ZonedDateTime.of(today, t, zone).toInstant().toEpochMilli()
        }

        while (true) {
            try {
                val now = System.currentTimeMillis()

                val imsakStr = rows.firstOrNull { it.label.equals("Imsak", true) }?.timeText ?: "--:--"
                val maghribStr = rows.firstOrNull { it.label.equals("Maghrib", true) }?.timeText ?: "--:--"

                val imsakMs = parseTodayMillis(imsakStr)
                val maghribMs = parseTodayMillis(maghribStr)

                remainingImsak = formatRemaining(imsakMs - now)
                remainingIftar = formatRemaining(maghribMs - now)

                val ordered: List<Pair<String, Long>> = rows.mapNotNull { r ->
                    val ms = parseTodayMillis(r.timeText)
                    if (ms > 0L) r.label to ms else null
                }.sortedBy { it.second }

                val next: Pair<String, Long>? =
                    ordered.firstOrNull { it.second > now } ?: ordered.firstOrNull()

                if (next != null) {
                    nextPrayerName = next.first
                    nextPrayerTime = Instant.ofEpochMilli(next.second)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                } else {
                    nextPrayerName = "-"
                    nextPrayerTime = "--:--"
                }

            } catch (_: Throwable) {
                // swallow error to avoid crash
            }

            delay(1_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        RamadanHeader(
            title = "Ramadhan Alarm",
            location = shortLocation(areaText),
            hijriDate = hijriString,
            currentTime = timeStringNow,
            nextPrayerLabel = "Next Prayer: $nextPrayerName",
            nextPrayerTime = nextPrayerTime,
            remainingIftar = remainingIftar,
            remainingImsak = remainingImsak,
            onMenuClick = { }
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {

            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { scope.launch { loadAll() } },
                enabled = hasLocationPermission && !loading
            ) { Text("Refresh") }

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                    if (Build.VERSION.SDK_INT >= 33) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        hasNotifPermission = true
                    }
                },
                enabled = (!hasLocationPermission) || (Build.VERSION.SDK_INT >= 33 && !hasNotifPermission)
            ) { Text("Enable Permission") }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Loading jadwal...")
            }
        } else if (!hasLocationPermission) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Permission dibutuhkan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Aplikasi membutuhkan Location untuk menghitung jadwal sholat sesuai lokasi.")
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(r.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                r.timeText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shortLocation(area: String?): String {
    if (area.isNullOrBlank() || area == "-") return "Lokasi"
    val parts = area.split(",").map { it.trim() }
    return when {
        parts.size >= 3 -> "${parts[1]}, ${parts[2]}"
        parts.size >= 2 -> "${parts[0]}, ${parts[1]}"
        else -> parts[0]
    }
}

private fun formatRemaining(diffMillis: Long): String {
    if (diffMillis <= 0L) return "00:00:00"
    val totalSec = diffMillis / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format("%02d:%02d:%02d", h, m, s)
}

private fun buildHijriString(): String {
    val hd = HijrahDate.now()
    val day = hd.get(ChronoField.DAY_OF_MONTH)
    val month = hd.get(ChronoField.MONTH_OF_YEAR)
    val year = hd.get(ChronoField.YEAR)

    val monthName = when (month) {
        1 -> "Muharram"
        2 -> "Safar"
        3 -> "Rabi' al-Awwal"
        4 -> "Rabi' al-Thani"
        5 -> "Jumada al-Ula"
        6 -> "Jumada al-Akhirah"
        7 -> "Rajab"
        8 -> "Sha'ban"
        9 -> "Ramadan"
        10 -> "Shawwal"
        11 -> "Dhu al-Qi'dah"
        12 -> "Dhu al-Hijjah"
        else -> "Hijri"
    }
    return "$day $monthName $year"
}

private suspend fun getCurrentLatLon(context: android.content.Context): Pair<Double, Double>? {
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

private suspend fun reverseGeocode(
    context: android.content.Context,
    lat: Double,
    lon: Double
): String? = withContext(Dispatchers.IO) {
    try {
        val geocoder = Geocoder(context, Locale.getDefault())
        @Suppress("DEPRECATION")
        val list = geocoder.getFromLocation(lat, lon, 1)
        list?.firstOrNull()?.let { a ->
            listOfNotNull(a.locality, a.subAdminArea, a.adminArea, a.countryName)
                .distinct()
                .joinToString(", ")
        }
    } catch (_: Throwable) {
        null
    }
}