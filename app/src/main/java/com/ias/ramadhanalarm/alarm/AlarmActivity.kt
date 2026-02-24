package com.ias.ramadhanalarm.alarm

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val type = intent?.getStringExtra("type") ?: "UNKNOWN"
        val title = when (type) {
            "SAHUR" -> "Waktunya Sahur"
            "IMSAK" -> "Waktu Imsak"
            "IFTAR" -> "Waktu Berbuka (Maghrib)"
            else -> "Ramadhan Alarm"
        }
        val message = when (type) {
            "SAHUR" -> "1 jam lagi Imsak. Sahur dulu ya."
            "IMSAK" -> "Saatnya bersiap puasa."
            "IFTAR" -> "Saatnya berbuka puasa."
            else -> "Reminder."
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AlarmScreen(
                        title = title,
                        message = message,
                        onStop = {
                            NotificationHelper(this).cancel(type.hashCode())
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmScreen(title: String, message: String, onStop: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onStop,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text("STOP")
        }
    }
}