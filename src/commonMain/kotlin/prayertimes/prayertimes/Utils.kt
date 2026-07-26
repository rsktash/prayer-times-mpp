package prayertimes.prayertimes

import prayertimes.model.TimeName
import kotlin.time.Instant

val Instant.Companion.year2100: Instant get() = fromEpochMilliseconds(4102444800000L)

fun PrayerTimesDate.getTime(prayer: TimeName): Instant =
  when (prayer) {
    TimeName.Fajr -> fajr
    TimeName.Sunrise -> sunrise
    TimeName.Duha -> duha
    TimeName.Dhuhr -> dhuhr
    TimeName.Asr -> asr
    TimeName.Sunset -> sunset
    TimeName.Maghrib -> maghrib
    TimeName.Isha -> isha
    TimeName.Tahajjud -> tahajjud
    else -> Instant.year2100
  }
