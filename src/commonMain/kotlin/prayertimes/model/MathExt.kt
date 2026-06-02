package prayertimes.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI

// Vendored from mt-mpp core (Utils.kt) — the only two extension helpers the prayer-time
// math references. The rest of core Utils.kt (formatting, metrics, random) is app code
// and intentionally NOT vendored.

fun Float.toRadians() = this / 180f * PI.toFloat()

fun Double.toRadians() = this / 180f * PI

fun Instant.middleOfDay(timeZone: TimeZone): Instant {
  val lt = toLocalDateTime(timeZone)
  return LocalDateTime(lt.year, lt.monthNumber, lt.dayOfMonth, 12, 0).toInstant(timeZone)
}
