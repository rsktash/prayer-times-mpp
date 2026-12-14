package prayertimes.celestial

import kotlin.time.Instant
import prayertimes.model.TimeUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

// Meeus, "Astronomical Algorithms" 2nd ed., ch. 47 — compact lunar theory.
// Table 47.A rows: D, M, Mp, F, Σl (1e-6 deg, sine arg), Σr (1e-3 km, cosine arg)
private val MOON_LR: Array<DoubleArray> = arrayOf(
  doubleArrayOf(0.0, 0.0, 1.0, 0.0, 6288774.0, -20905355.0),
  doubleArrayOf(2.0, 0.0, -1.0, 0.0, 1274027.0, -3699111.0),
  doubleArrayOf(2.0, 0.0, 0.0, 0.0, 658314.0, -2955968.0),
  doubleArrayOf(0.0, 0.0, 2.0, 0.0, 213618.0, -569925.0),
  doubleArrayOf(0.0, 1.0, 0.0, 0.0, -185116.0, 48888.0),
  doubleArrayOf(0.0, 0.0, 0.0, 2.0, -114332.0, -3149.0),
  doubleArrayOf(2.0, 0.0, -2.0, 0.0, 58793.0, 246158.0),
  doubleArrayOf(2.0, -1.0, -1.0, 0.0, 57066.0, -152138.0),
  doubleArrayOf(2.0, 0.0, 1.0, 0.0, 53322.0, -170733.0),
  doubleArrayOf(2.0, -1.0, 0.0, 0.0, 45758.0, -204586.0),
  doubleArrayOf(0.0, 1.0, -1.0, 0.0, -40923.0, -129620.0),
  doubleArrayOf(1.0, 0.0, 0.0, 0.0, -34720.0, 108743.0),
  doubleArrayOf(0.0, 1.0, 1.0, 0.0, -30383.0, 104755.0),
  doubleArrayOf(2.0, 0.0, 0.0, -2.0, 15327.0, 10321.0),
  doubleArrayOf(0.0, 0.0, 1.0, 2.0, -12528.0, 0.0),
  doubleArrayOf(0.0, 0.0, 1.0, -2.0, 10980.0, 79661.0),
  doubleArrayOf(4.0, 0.0, -1.0, 0.0, 10675.0, -34782.0),
  doubleArrayOf(0.0, 0.0, 3.0, 0.0, 10034.0, -23210.0),
  doubleArrayOf(4.0, 0.0, -2.0, 0.0, 8548.0, -21636.0),
  doubleArrayOf(2.0, 1.0, -1.0, 0.0, -7888.0, 24208.0),
  doubleArrayOf(2.0, 1.0, 0.0, 0.0, -6766.0, 30824.0),
  doubleArrayOf(1.0, 0.0, -1.0, 0.0, -5163.0, -8379.0),
  doubleArrayOf(1.0, 1.0, 0.0, 0.0, 4987.0, -16675.0),
  doubleArrayOf(2.0, -1.0, 1.0, 0.0, 4036.0, -12831.0),
  doubleArrayOf(2.0, 0.0, 2.0, 0.0, 3994.0, -10445.0),
  doubleArrayOf(4.0, 0.0, 0.0, 0.0, 3861.0, -11650.0),
  doubleArrayOf(2.0, 0.0, -3.0, 0.0, 3665.0, 14403.0),
  doubleArrayOf(0.0, 1.0, -2.0, 0.0, -2689.0, -7003.0),
  doubleArrayOf(2.0, 0.0, -1.0, 2.0, -2602.0, 0.0),
  doubleArrayOf(2.0, -1.0, -2.0, 0.0, 2390.0, 10056.0),
  doubleArrayOf(1.0, 0.0, 1.0, 0.0, -2348.0, 6322.0),
  doubleArrayOf(2.0, -2.0, 0.0, 0.0, 2236.0, -9884.0),
  doubleArrayOf(0.0, 1.0, 2.0, 0.0, -2120.0, 5751.0),
  doubleArrayOf(0.0, 2.0, 0.0, 0.0, -2069.0, 0.0),
  doubleArrayOf(2.0, -2.0, -1.0, 0.0, 2048.0, -4950.0),
  doubleArrayOf(2.0, 0.0, 1.0, -2.0, -1773.0, 4130.0),
  doubleArrayOf(2.0, 0.0, 0.0, 2.0, -1595.0, 0.0),
  doubleArrayOf(4.0, -1.0, -1.0, 0.0, 1215.0, -3958.0),
  doubleArrayOf(0.0, 0.0, 2.0, 2.0, -1110.0, 0.0),
  doubleArrayOf(3.0, 0.0, -1.0, 0.0, -892.0, 3258.0),
  doubleArrayOf(2.0, 1.0, 1.0, 0.0, -810.0, 2616.0),
  doubleArrayOf(4.0, -1.0, -2.0, 0.0, 759.0, -1897.0),
  doubleArrayOf(0.0, 2.0, -1.0, 0.0, -713.0, -2117.0),
  doubleArrayOf(2.0, 2.0, -1.0, 0.0, -700.0, 2354.0),
  doubleArrayOf(2.0, 1.0, -2.0, 0.0, 691.0, 0.0),
  doubleArrayOf(2.0, -1.0, 0.0, -2.0, 596.0, 0.0),
  doubleArrayOf(4.0, 0.0, 1.0, 0.0, 549.0, -1423.0),
  doubleArrayOf(0.0, 0.0, 4.0, 0.0, 537.0, -1117.0),
  doubleArrayOf(4.0, -1.0, 0.0, 0.0, 520.0, -1571.0),
  doubleArrayOf(1.0, 0.0, -2.0, 0.0, -487.0, -1739.0),
  doubleArrayOf(2.0, 1.0, 0.0, -2.0, -399.0, 0.0),
  doubleArrayOf(0.0, 0.0, 2.0, -2.0, -381.0, -4421.0),
  doubleArrayOf(1.0, 1.0, 1.0, 0.0, 351.0, 0.0),
  doubleArrayOf(3.0, 0.0, -2.0, 0.0, -340.0, 0.0),
  doubleArrayOf(4.0, 0.0, -3.0, 0.0, 330.0, 0.0),
  doubleArrayOf(2.0, -1.0, 2.0, 0.0, 327.0, 0.0),
  doubleArrayOf(0.0, 2.0, 1.0, 0.0, -323.0, 1165.0),
  doubleArrayOf(1.0, 1.0, -1.0, 0.0, 299.0, 0.0),
  doubleArrayOf(2.0, 0.0, 3.0, 0.0, 294.0, 0.0),
)

// Table 47.B rows: D, M, Mp, F, Σb (1e-6 deg, sine arg)
private val MOON_B: Array<DoubleArray> = arrayOf(
  doubleArrayOf(0.0, 0.0, 0.0, 1.0, 5128122.0),
  doubleArrayOf(0.0, 0.0, 1.0, 1.0, 280602.0),
  doubleArrayOf(0.0, 0.0, 1.0, -1.0, 277693.0),
  doubleArrayOf(2.0, 0.0, 0.0, -1.0, 173237.0),
  doubleArrayOf(2.0, 0.0, -1.0, 1.0, 55413.0),
  doubleArrayOf(2.0, 0.0, -1.0, -1.0, 46271.0),
  doubleArrayOf(2.0, 0.0, 0.0, 1.0, 32573.0),
  doubleArrayOf(0.0, 0.0, 2.0, 1.0, 17198.0),
  doubleArrayOf(2.0, 0.0, 1.0, -1.0, 9266.0),
  doubleArrayOf(0.0, 0.0, 2.0, -1.0, 8822.0),
  doubleArrayOf(2.0, -1.0, 0.0, -1.0, 8216.0),
  doubleArrayOf(2.0, 0.0, -2.0, -1.0, 4324.0),
  doubleArrayOf(2.0, 0.0, 1.0, 1.0, 4200.0),
  doubleArrayOf(2.0, 1.0, 0.0, -1.0, -3359.0),
  doubleArrayOf(2.0, -1.0, -1.0, 1.0, 2463.0),
  doubleArrayOf(2.0, -1.0, 0.0, 1.0, 2211.0),
  doubleArrayOf(2.0, -1.0, -1.0, -1.0, 2065.0),
  doubleArrayOf(0.0, 1.0, -1.0, -1.0, -1870.0),
  doubleArrayOf(4.0, 0.0, -1.0, -1.0, 1828.0),
  doubleArrayOf(0.0, 1.0, 0.0, 1.0, -1794.0),
  doubleArrayOf(0.0, 0.0, 0.0, 3.0, -1749.0),
  doubleArrayOf(0.0, 1.0, -1.0, 1.0, -1565.0),
  doubleArrayOf(1.0, 0.0, 0.0, 1.0, -1491.0),
  doubleArrayOf(0.0, 1.0, 1.0, 1.0, -1475.0),
  doubleArrayOf(0.0, 1.0, 1.0, -1.0, -1410.0),
  doubleArrayOf(0.0, 1.0, 0.0, -1.0, -1344.0),
  doubleArrayOf(1.0, 0.0, 0.0, -1.0, -1335.0),
  doubleArrayOf(0.0, 0.0, 3.0, 1.0, 1107.0),
  doubleArrayOf(4.0, 0.0, 0.0, -1.0, 1021.0),
  doubleArrayOf(4.0, 0.0, -1.0, 1.0, 833.0),
)

private fun norm360(x: Double): Double = x.mod(360.0)
private fun sDeg(x: Double): Double = sin(x * PI / 180.0)
private fun cDeg(x: Double): Double = cos(x * PI / 180.0)

/** Geocentric ecliptic position of the Moon. @return [lonDeg(0..360), latDeg, distanceKm]. */
internal fun moonEcliptic(julianDay: Double): DoubleArray {
  val t = (julianDay - 2451545.0) / 36525.0
  val lp = norm360(218.3164477 + 481267.88123421 * t - 0.0015786 * t * t + t * t * t / 538841.0 - t * t * t * t / 65194000.0)
  val d = norm360(297.8501921 + 445267.1114034 * t - 0.0018819 * t * t + t * t * t / 545868.0 - t * t * t * t / 113065000.0)
  val m = norm360(357.5291092 + 35999.0502909 * t - 0.0001536 * t * t + t * t * t / 24490000.0)
  val mp = norm360(134.9633964 + 477198.8675055 * t + 0.0087414 * t * t + t * t * t / 69699.0 - t * t * t * t / 14712000.0)
  val f = norm360(93.2720950 + 483202.0175233 * t - 0.0036539 * t * t - t * t * t / 3526000.0 + t * t * t * t / 863310000.0)
  val e = 1.0 - 0.002516 * t - 0.0000074 * t * t

  var sumL = 0.0
  var sumR = 0.0
  for (row in MOON_LR) {
    val arg = row[0] * d + row[1] * m + row[2] * mp + row[3] * f
    val em = when (abs(row[1])) { 1.0 -> e; 2.0 -> e * e; else -> 1.0 }
    sumL += row[4] * em * sDeg(arg)
    sumR += row[5] * em * cDeg(arg)
  }
  var sumB = 0.0
  for (row in MOON_B) {
    val arg = row[0] * d + row[1] * m + row[2] * mp + row[3] * f
    val em = when (abs(row[1])) { 1.0 -> e; 2.0 -> e * e; else -> 1.0 }
    sumB += row[4] * em * sDeg(arg)
  }

  // Additive terms (Meeus 47, planetary/flattening perturbations).
  val a1 = 119.75 + 131.849 * t
  val a2 = 53.09 + 479264.290 * t
  val a3 = 313.45 + 481266.484 * t
  sumL += 3958.0 * sDeg(a1) + 1962.0 * sDeg(lp - f) + 318.0 * sDeg(a2)
  sumB += -2235.0 * sDeg(lp) + 382.0 * sDeg(a3) + 175.0 * sDeg(a1 - f) +
    175.0 * sDeg(a1 + f) + 127.0 * sDeg(lp - mp) - 115.0 * sDeg(lp + mp)

  val lon = norm360(lp + sumL / 1_000_000.0)
  val lat = sumB / 1_000_000.0
  val dist = 385000.56 + sumR / 1000.0
  return doubleArrayOf(lon, lat, dist)
}

private const val JD_UNIX = 2440587.5
private const val EARTH_RADIUS_KM = 6378.14
private const val AU_KM = 149_597_871.0
private fun radM(d: Double) = d * PI / 180.0
private fun degM(r: Double) = r * 180.0 / PI

private fun sunEclipticLongitudeDeg(t: Double): Double { // Meeus 25, compact
  val l0 = (280.46646 + 36000.76983 * t).mod(360.0)
  val m = radM(357.52911 + 35999.05029 * t)
  val c = 1.914602 * sin(m) + 0.019993 * sin(2 * m) + 0.000289 * sin(3 * m)
  return (l0 + c).mod(360.0)
}

private fun moonEquatorial(jd: Double): Pair<Double, Double> { // [RA deg, dec deg]
  val ec = moonEcliptic(jd)
  val lon = ec[0]; val lat = ec[1]
  val eps = radM(meanObliquityDeg((jd - 2451545.0) / 36525.0))
  val l = radM(lon); val b = radM(lat)
  val alpha = degM(atan2(sin(l) * cos(eps) - tan(b) * sin(eps), cos(l))).mod(360.0)
  val delta = degM(asin(sin(b) * cos(eps) + cos(b) * sin(eps) * sin(l)))
  return alpha to delta
}

/** Geocentric apparent az/alt — internal, also used by the parallax test. */
internal fun moonGeocentricAzAltForTest(latitude: Double, longitude: Double, instant: Instant): AzAlt {
  val jd = instant.toEpochMilliseconds() / TimeUtils.DAY.toDouble() + JD_UNIX
  val (alpha, delta) = moonEquatorial(jd)
  val h = greenwichMeanSiderealTimeDeg(jd) + longitude - alpha
  return equatorialToHorizontal(delta, h, latitude)
}

fun moonPosition(latitude: Double, longitude: Double, instant: Instant): MoonState {
  val jd = instant.toEpochMilliseconds() / TimeUtils.DAY.toDouble() + JD_UNIX
  val ec = moonEcliptic(jd); val dist = ec[2]
  val (alpha, delta) = moonEquatorial(jd)
  val bigH = (greenwichMeanSiderealTimeDeg(jd) + longitude - alpha).mod(360.0)
  // Topocentric correction (Meeus 40.6/40.7), sea level.
  val sinPi = EARTH_RADIUS_KM / dist
  val u = atan(0.99664719 * tan(radM(latitude)))
  val rhoSin = 0.99664719 * sin(u); val rhoCos = cos(u)
  val hr = radM(bigH); val dr = radM(delta)
  val dAlpha = atan2(-rhoCos * sinPi * sin(hr), cos(dr) - rhoCos * sinPi * cos(hr))
  val deltaPrime = atan2((sin(dr) - rhoSin * sinPi) * cos(dAlpha), cos(dr) - rhoCos * sinPi * cos(hr))
  val hPrime = bigH - degM(dAlpha)
  val azAlt = equatorialToHorizontal(degM(deltaPrime), hPrime, latitude)
  // Illumination (Meeus 48): phase angle from elongation.
  val t = (jd - 2451545.0) / 36525.0
  val lambdaSun = sunEclipticLongitudeDeg(t)
  val psi = acos(cos(radM(ec[1])) * cos(radM(ec[0] - lambdaSun)))
  val i = atan2(AU_KM * sin(psi), dist - AU_KM * cos(psi))
  val k = (1.0 + cos(i)) / 2.0
  return MoonState(azimuth = azAlt.azimuth, altitude = azAlt.altitude, distanceKm = dist, illumination = k)
}
