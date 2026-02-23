package com.ias.ramadhanalarm.data

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

data class LatLon(val lat: Double, val lon: Double)

class LocationProvider(private val context: Context) {

    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLatLon(): LatLon? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val loc = client.lastLocation.await() ?: return null
        return LatLon(loc.latitude, loc.longitude)
    }
}