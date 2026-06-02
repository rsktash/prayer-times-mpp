package prayertimes.prayertimes

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone

data class DateAndJulian(
    val date: Instant,
    val timeZone: TimeZone,
    val jDate: Double,
)
