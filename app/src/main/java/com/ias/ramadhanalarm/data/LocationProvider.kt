package com.ias.ramadhanalarm.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

data class LatLon(val lat: Double, val lon: Double)

class LocationProvider(private val context: Context) {

    private fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Ambil lokasi dari GPS/device secara aktif (single update).
     * Return null jika permission belum ada / provider off / timeout.
     */
    suspend fun getCurrentLatLon(timeoutMs: Long = 8_000L): LatLon? {
        if (!hasPermission()) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val provider = when {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        } ?: return null

        // Coba last known dulu (cepat), kalau null baru request update
        val last = try {
            lm.getLastKnownLocation(provider)
        } catch (_: Throwable) {
            null
        }
        if (last != null) return LatLon(last.latitude, last.longitude)

        return suspendCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    try {
                        lm.removeUpdates(this)
                    } catch (_: Throwable) {
                    }
                    cont.resume(LatLon(location.latitude, location.longitude))
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}

                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            try {
                lm.requestLocationUpdates(
                    provider,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            } catch (_: Throwable) {
                cont.resume(null)
                return@suspendCoroutine
            }

            // timeout manual sederhana
            android.os.Handler(Looper.getMainLooper()).postDelayed({
                try {
                    lm.removeUpdates(listener)
                } catch (_: Throwable) {
                }
                cont.resume(null)
            }, timeoutMs)
        }
    }
}