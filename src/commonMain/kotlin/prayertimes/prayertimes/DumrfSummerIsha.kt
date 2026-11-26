package prayertimes.prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlin.math.ceil
import kotlin.math.min
import prayertimes.prayertimes.PrayerTimeCalculator.Companion.fixHour

/**
 * DUM RF's summer Isha, a schedule set by date, not by any sun angle: Isha comes no later than sunset plus
 * angle/60 of the night (sunset to the true sunrise), or at the [ISHA_ANGLE] time when that is earlier. The angle
 * is [FAJR_ANGLE] through [PLATEAU_MONTH] and steps back to [ISHA_ANGLE] by one of [STEPS] equal steps every
 * [STEP_DAYS] days before and after it. On the days the angle is back at [ISHA_ANGLE] the regular Isha stands.
 * Its angles are its own: it reads none of the calculation settings.
 */
internal object DumrfSummerIsha : MethodExtension {
  const val NAME = "DUMRF_SUMMER"

  private const val ISHA_ANGLE = 15.0
  private const val FAJR_ANGLE = 18.0
  private const val PLATEAU_MONTH = 6
  private const val STEP_DAYS = 3
  private const val STEPS = 12

  override fun apply(input: ExtensionInput): UtPrayerHours {
    val angle = portionAngle(input.date)
    if (angle <= ISHA_ANGLE) return input.times
    val sun = input.sun
    val limit = angle / 60 * sun.nightLength
    val atIshaAngle = sun.timeBelowHorizonAfterSunset(ISHA_ANGLE)
    val isha =
      if (atIshaAngle.isNaN() || fixHour(atIshaAngle - sun.trueSunset) > limit) sun.trueSunset + limit
      else atIshaAngle
    return input.times.copy(isha = isha)
  }

  /** The night-portion angle for Isha on [date]. */
  private fun portionAngle(date: LocalDate): Double {
    val first = LocalDate(date.year, PLATEAU_MONTH, 1)
    val last = first.plus(DatePeriod(months = 1)).minus(1, DateTimeUnit.DAY)
    val away = when {
      date < first -> date.daysUntil(first)
      date > last -> last.daysUntil(date)
      else -> 0
    }
    val steps = min(STEPS, ceil(away.toDouble() / STEP_DAYS).toInt())
    return FAJR_ANGLE - steps * (FAJR_ANGLE - ISHA_ANGLE) / STEPS
  }
}
