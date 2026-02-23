package com.ias.ramadhanalarm.domain.model

data class TodayTimes(
    val imsak: PrayerMoment,
    val fajr: PrayerMoment,
    val dzuhur: PrayerMoment,
    val ashar: PrayerMoment,
    val maghrib: PrayerMoment,
    val isya: PrayerMoment,
)