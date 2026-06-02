package prayertimes.celestial

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Shared source of truth for the sun's declination + equation of time (Meeus low-precision). */
object SolarPosition {
  /** @return [declinationDeg, eqTHours] for the given Julian Day. */
  fun declinationAndEqT(julianDay: Double): DoubleArray {
    val D = julianDay - 2451545.0
    val g = fixAngle(357.529 + 0.98560028 * D)
    val q = fixAngle(280.459 + 0.98564736 * D)
    val L = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
    val e = 23.439 - 0.00000036 * D
    val d = darcsin(dsin(e) * dsin(L))
    var RA = darctan2(dcos(e) * dsin(L), dcos(L)) / 15.0
    RA = fixHour(RA)
    val EqT = q / 15.0 - RA
    return doubleArrayOf(d, EqT)
  }

  private fun dtr(d: Double) = d * PI / 180.0
  private fun rtd(r: Double) = r * 180.0 / PI
  private fun dsin(d: Double) = sin(dtr(d))
  private fun dcos(d: Double) = cos(dtr(d))
  private fun darcsin(x: Double) = rtd(asin(x))
  private fun darctan2(y: Double, x: Double) = rtd(atan2(y, x))
  private fun fixAngle(a: Double): Double {
    var x = a - 360.0 * floor(a / 360.0)
    if (x < 0) x += 360.0
    return x
  }
  private fun fixHour(a: Double): Double {
    var x = a - 24.0 * floor(a / 24.0)
    if (x < 0) x += 24.0
    return x
  }
}
