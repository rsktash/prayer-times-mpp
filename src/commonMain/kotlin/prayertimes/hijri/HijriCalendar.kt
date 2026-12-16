package prayertimes.hijri

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber

/**
 * Umm al-Qura Hijri calendar for a civil date. Pure Kotlin — identical on all platforms
 * (Android / JVM / iOS / JS), no platform calendar APIs.
 *
 * [adjustment] (days, normally -1, 0 or +1) shifts the civil date before the Umm al-Qura
 * lookup, so the Hijri date is the Umm al-Qura date of `date + adjustment` and month and year
 * roll over correctly. The weekday of the result stays that of [date], the day the person
 * lives in. Adjustment 0 is the plain Umm al-Qura date.
 *
 * [timezone] and [sunset] are accepted for source compatibility with the previous
 * astronomical implementation but are unused: the tabular Umm al-Qura calendar depends only
 * on the calendar date.
 */
class HijriCalendar(
  date: LocalDateTime,
  timezone: Int = 0,
  sunset: Double = 0.0,
  adjustment: Int = 0,
) {
  private val hijri: HijriDate =
    UmmAlQura.fromEpochDay(
      epochDay = date.date.toEpochDays().toInt() + adjustment,
      isoDayOfWeek = date.dayOfWeek.isoDayNumber,
    )

  fun getHijriDate(): HijriDate = hijri
}
