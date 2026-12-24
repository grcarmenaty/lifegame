package com.grcarmenaty.lifegame.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Days as the user lives them: a count that turns at local midnight.
 * Stored next to timestamps so "distinct days" stays a plain GROUP BY
 * and a later trip to another time zone doesn't move past acts.
 */
object LocalDay {
    fun of(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    fun date(day: Long): LocalDate = LocalDate.ofEpochDay(day)

    fun startMillis(day: Long): Long =
        date(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
