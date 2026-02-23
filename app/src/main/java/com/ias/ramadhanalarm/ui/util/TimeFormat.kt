package com.ias.ramadhanalarm.ui.util

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun formatHHmm(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    return Instant.ofEpochMilli(epochMillis)
        .atZone(zoneId)
        .toLocalTime()
        .format(HHMM)
}

fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diff = targetMillis - nowMillis
    val positive = diff >= 0
    val dur = Duration.ofMillis(abs(diff))

    val totalMinutes = dur.toMinutes()
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60

    val core = buildString {
        if (days > 0) append("${days}j ")
        if (hours > 0 || days > 0) append("${hours}h ")
        append("${minutes}m")
    }.trim()

    return if (positive) core else "-$core"
}