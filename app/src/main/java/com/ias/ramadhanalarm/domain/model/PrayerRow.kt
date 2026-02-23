package com.ias.ramadhanalarm.domain.model

data class PrayerRow(
    val key: String,       // "IMSAK", "FAJR", ...
    val label: String,     // "Imsak", "Subuh", ...
    val timeMillis: Long
)