package com.ias.ramadhanalarm.domain

import java.time.LocalDateTime
import java.time.ZoneId

fun LocalDateTime.toMillis(zoneId: ZoneId): Long {
    return this.atZone(zoneId).toInstant().toEpochMilli()
}