package prayertimes.celestial

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private fun rad(d: Double) = d * PI / 180.0
private fun deg(r: Double) = r * 180.0 / PI

/** (dec, hourAngle, latitude) in degrees -> az (0=N, clockwise) / alt in degrees. */
fun equatorialToHorizontal(declinationDeg: Double, hourAngleDeg: Double, latitudeDeg: Double): AzAlt {
    val d = rad(declinationDeg); val h = rad(hourAngleDeg); val phi = rad(latitudeDeg)
    val alt = asin(sin(phi) * sin(d) + cos(phi) * cos(d) * cos(h))
    // Meeus: azimuth measured from South, positive West; convert to from-North clockwise.
    val aSouth = atan2(sin(h), cos(h) * sin(phi) - tan(d) * cos(phi))
    val az = (deg(aSouth) + 180.0).mod(360.0)
    return AzAlt(azimuth = az, altitude = deg(alt))
}

/** Greenwich Mean Sidereal Time in degrees (Meeus 12.4). */
fun greenwichMeanSiderealTimeDeg(julianDay: Double): Double {
    val t = (julianDay - 2451545.0) / 36525.0
    val gmst = 280.46061837 + 360.98564736629 * (julianDay - 2451545.0) +
        0.000387933 * t * t - t * t * t / 38710000.0
    return gmst.mod(360.0)
}

/** Mean obliquity of the ecliptic in degrees (Meeus 22.2), julianCentury = (JD-2451545)/36525. */
fun meanObliquityDeg(julianCentury: Double): Double {
    val t = julianCentury
    return 23.43929111 - (46.8150 * t + 0.00059 * t * t - 0.001813 * t * t * t) / 3600.0
}
