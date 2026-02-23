package com.ias.ramadhanalarm

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ias.ramadhanalarm.alarm.AlarmRescheduler
import com.ias.ramadhanalarm.domain.model.PrayerRow
import com.ias.ramadhanalarm.ui.theme.RamadhanAlarmTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            RamadhanAlarmTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { inner ->
                    MainScreen(modifier = Modifier.padding(inner))
                }
            }
        }
    }
}

@Composable
private fun MainScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf("Ready") }
    var scheduleRows by remember { mutableStateOf<List<PrayerRow>>(emptyList()) }

    val zoneId = remember { ZoneId.systemDefault() }

    val nextLine = remember(scheduleRows) {
        computeNextLine(scheduleRows, zoneId)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val okLocation =
            (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                    (result[Manifest.permission.ACCESS_COARSE_LOCATION] == true)

        val okNotif = if (Build.VERSION.SDK_INT >= 33) {
            result[Manifest.permission.POST_NOTIFICATIONS] == true
        } else true

        status = when {
            !okLocation -> "Location permission denied"
            !okNotif -> "Notification permission denied"
            else -> "Permissions granted"
        }
    }

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Ramadhan Alarm")
        Spacer(Modifier.height(2.dp))

        Text("Status: $status")
        Text("Timezone: ${zoneId.id}")
        if (nextLine.isNotBlank()) {
            Text(nextLine)
        }

        Spacer(Modifier.height(6.dp))

        Button(onClick = {
            val perms = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= 33) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(perms.toTypedArray())
        }) {
            Text("Request Permissions")
        }

        Button(onClick = {
            // test alarm: set 1 menit lagi -> pakai AlarmScheduler yang sudah ada
            // (kalau kamu sudah punya function test, panggil itu di sini)
            status = "Test Alarm: gunakan fungsi test yang sudah kamu punya"
        }) {
            Text("Test Alarm (1 menit lagi)")
        }

        Button(onClick = {
            scope.launch {
                status = "Setting alarm..."
                val msg = AlarmRescheduler(context).scheduleImsakAndIftarToday()
                status = msg
            }
        }) {
            Text("Set Imsak & Buka (hari ini)")
        }

        Button(onClick = {
            // DULU ERROR enqueueNow() -> sekarang dibuat aman.
            status = "Worker test disabled (function not found)"
        }) {
            Text("Run Worker Now (test)")
        }

        Button(onClick = {
            scope.launch {
                status = "Loading schedule..."
                val rows = AlarmRescheduler(context).getTodayScheduleRows()
                scheduleRows = rows ?: emptyList()
                status = if (rows == null) "Lokasi belum tersedia (nyalakan GPS lalu coba lagi)." else "Schedule loaded (today)"
            }
        }) {
            Text("Refresh Schedule (Today)")
        }

        Spacer(Modifier.height(10.dp))

        Text("Jadwal Hari Ini")
        if (scheduleRows.isEmpty()) {
            Text("-")
        } else {
            scheduleRows.forEach { row ->
                val hhmm = formatHHmm(row.timeMillis, zoneId)
                val countdown = formatCountdown(row.timeMillis)
                Text("${row.label}: $hhmm ($countdown)")
            }
        }
    }
}

private fun computeNextLine(rows: List<PrayerRow>, zoneId: ZoneId): String {
    if (rows.isEmpty()) return ""
    val now = System.currentTimeMillis()
    val next = rows
        .sortedBy { it.timeMillis }
        .firstOrNull { it.timeMillis > now }
        ?: return ""

    val hhmm = formatHHmm(next.timeMillis, zoneId)
    val cd = formatCountdown(next.timeMillis)
    return "Next: ${next.label} @ $hhmm (in $cd)"
}

private fun formatHHmm(epochMillis: Long, zoneId: ZoneId): String {
    val dt = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
    return dt.format(DateTimeFormatter.ofPattern("HH:mm"))
}

private fun formatCountdown(targetMillis: Long): String {
    val diff = targetMillis - System.currentTimeMillis()
    if (diff <= 0) return "0m"
    val totalMin = TimeUnit.MILLISECONDS.toMinutes(diff)
    val days = totalMin / (24 * 60)
    val hours = (totalMin % (24 * 60)) / 60
    val mins = totalMin % 60
    return when {
        days > 0 -> "${days}j ${hours}h ${mins}m lagi"
        hours > 0 -> "${hours}h ${mins}m lagi"
        else -> "${mins}m lagi"
    }
}