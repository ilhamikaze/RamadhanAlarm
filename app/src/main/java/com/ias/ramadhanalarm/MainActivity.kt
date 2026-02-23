package com.ias.ramadhanalarm

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ias.ramadhanalarm.alarm.AlarmRescheduler
import com.ias.ramadhanalarm.alarm.AlarmScheduler
import com.ias.ramadhanalarm.data.LocationProvider
import com.ias.ramadhanalarm.domain.PrayerCalculator
import com.ias.ramadhanalarm.domain.model.PrayerRow
import com.ias.ramadhanalarm.work.WorkSchedulers
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreenAuto()
                }
            }
        }
    }
}

@Composable
private fun MainScreenAuto() {
    val context = LocalContext.current

    fun hasLocationPermissionNow(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(hasLocationPermissionNow()) }
    var statusText by remember {
        mutableStateOf(
            if (hasLocationPermission) "Detecting location..." else "Request location permission to start"
        )
    }
    var lastScheduledText by remember { mutableStateOf<String?>(null) }

    var loading by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<PrayerRow>>(emptyList()) }
    var currentArea by remember { mutableStateOf<String?>(null) }

    val locationLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->
            val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            hasLocationPermission = fine || coarse
            statusText = if (hasLocationPermission) "Detecting location..." else "Permission denied"
        }

    val notifLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            statusText = if (isGranted) "Notification granted" else "Notification denied"
        }

    fun requestLocationPermission() {
        locationLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            statusText = "Notification not required (< Android 13)"
        }
    }

    fun reverseGeocode(lat: Double, lon: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val results = geocoder.getFromLocation(lat, lon, 1)
            val a = results?.firstOrNull() ?: return null
            val city = a.locality ?: a.subAdminArea
            val state = a.adminArea
            val country = a.countryName
            listOfNotNull(city, state, country).joinToString(", ").ifBlank { null }
        } catch (_: Throwable) {
            null
        }
    }

    fun anyTimeToMillis(value: Any?, zoneId: ZoneId): Long {
        return when (value) {
            null -> 0L
            is Long -> value
            is Int -> value.toLong()
            is Date -> value.time
            is Instant -> value.toEpochMilli()
            is ZonedDateTime -> value.toInstant().toEpochMilli()
            is LocalDateTime -> value.atZone(zoneId).toInstant().toEpochMilli()
            else -> 0L
        }
    }

    // AUTO LOAD: deteksi lokasi -> hitung jadwal -> schedule alarm -> pasang worker harian
    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            rows = emptyList()
            loading = false
            lastScheduledText = null
            return@LaunchedEffect
        }

        loading = true
        rows = emptyList()

        val provider = LocationProvider(context)

        var loc = provider.getCurrentLatLon(timeoutMs = 8_000L)
        if (loc == null) {
            delay(1200)
            loc = provider.getCurrentLatLon(timeoutMs = 8_000L)
        }

        if (loc == null) {
            loading = false
            statusText = "Lokasi belum terbaca. Aktifkan GPS / set lokasi emulator (Extended controls > Location)."
            return@LaunchedEffect
        }

        val zoneId = ZoneId.systemDefault()

        val times = PrayerCalculator().calculateToday(
            lat = loc.lat,
            lon = loc.lon,
            zoneId = zoneId,
            imsakMinutesBeforeFajr = 10
        )

        rows = listOf(
            PrayerRow("IMSAK", "Imsak", anyTimeToMillis(times.imsak, zoneId)),
            PrayerRow("FAJR", "Subuh", anyTimeToMillis(times.fajr, zoneId)),
            PrayerRow("DHUHR", "Dzuhur", anyTimeToMillis(times.dhuhr, zoneId)),
            PrayerRow("ASR", "Ashar", anyTimeToMillis(times.asr, zoneId)),
            PrayerRow("MAGHRIB", "Maghrib", anyTimeToMillis(times.maghrib, zoneId)),
            PrayerRow("ISHA", "Isya", anyTimeToMillis(times.isha, zoneId)),
        )

        currentArea = reverseGeocode(loc.lat, loc.lon)
        statusText = buildString {
            append("Lokasi: ")
            append(String.format(Locale.getDefault(), "%.5f, %.5f", loc.lat, loc.lon))
            if (!currentArea.isNullOrBlank()) append(" • ").append(currentArea)
        }

        // Auto schedule alarm IMSAK + IFTAR hari ini
        val scheduleResult = AlarmRescheduler(context).scheduleImsakAndIftarToday()
        statusText = scheduleResult
        lastScheduledText = "Last scheduled: " + SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
            .format(Date())

        // Pastikan reschedule harian jam 00:05 (jadwal berubah tiap hari)
        WorkSchedulers.ensureDailyReschedule(context)

        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Ramadhan Alarm", style = MaterialTheme.typography.headlineSmall)
        Text("Location permission: ${if (hasLocationPermission) "Granted" else "Not granted"}")
        Text("Status: $statusText")

        if (!currentArea.isNullOrBlank()) {
            Text("Current area: $currentArea")
        }
        if (!lastScheduledText.isNullOrBlank()) {
            Text(lastScheduledText!!)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { requestLocationPermission() },
                enabled = !hasLocationPermission
            ) {
                Text(if (hasLocationPermission) "Location Granted" else "Request Location")
            }

            OutlinedButton(onClick = { requestNotificationPermission() }) {
                Text("Request Notification")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    // test IMSAK 20 detik
                    AlarmScheduler(context).scheduleInMillis("IMSAK", System.currentTimeMillis() + 20_000)
                    // test IFTAR 40 detik
                    AlarmScheduler(context).scheduleInMillis("IFTAR", System.currentTimeMillis() + 40_000)
                    statusText = "TEST scheduled: IMSAK(20s) & IFTAR(40s)"
                }
            ) { Text("Test Alarm (20/40s)") }

            OutlinedButton(
                onClick = {
                    AlarmRescheduler(context).cancelRamadhanAlarms()
                    statusText = "Alarm IMSAK & IFTAR canceled"
                }
            ) {
                Text("Cancel Alarms")
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        if (rows.isEmpty() && !loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Jadwal belum tampil. Izinkan lokasi dan pastikan GPS aktif.")
            }
        } else if (rows.isNotEmpty()) {
            ScheduleList(rows = rows)
        }
    }
}

@Composable
private fun ScheduleList(rows: List<PrayerRow>) {
    val sdf = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(rows) { row ->
            val timeText = if (row.timeMillis > 0) sdf.format(Date(row.timeMillis)) else "-"

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(row.label)
                    Text(timeText)
                }
            }
        }
    }
}