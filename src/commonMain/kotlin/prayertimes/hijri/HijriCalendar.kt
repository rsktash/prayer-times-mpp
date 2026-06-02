package prayertimes.hijri

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.number

/**
 * Umm al-Qura Hijri calendar for a civil date. Pure Kotlin — identical on all platforms
 * (Android / JVM / iOS / JS), no platform calendar APIs.
 *
 * [timezone], [sunset] and [adjustment] are accepted for source compatibility with the
 * previous astronomical implementation but are unused: the tabular Umm al-Qura calendar
 * depends only on the calendar date.
 */
class HijriCalendar(
  date: LocalDateTime,
  timezone: Int = 0,
  sunset: Double = 0.0,
  adjustment: Int = 0,
) {
  private val hijri: HijriDate =
    UmmAlQura.fromGregorian(date.year, date.month.number, date.day)

  fun getHijriDate(): HijriDate = hijri
}
