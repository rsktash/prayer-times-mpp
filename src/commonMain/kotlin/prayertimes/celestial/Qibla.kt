package prayertimes.celestial
import kotlinx.datetime.Instant
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val KAABA_LAT = 21.4225
private const val KAABA_LNG = 39.8262
private fun rad(d: Double) = d * PI / 180.0
private fun deg(r: Double) = r * 180.0 / PI

/** Great-circle initial bearing to the Kaaba (0=N, clockwise), degrees. */
fun qiblaBearing(latitude: Double, longitude: Double): Double {
  val phi1 = rad(latitude); val phi2 = rad(KAABA_LAT); val dl = rad(KAABA_LNG - longitude)
  val y = sin(dl) * cos(phi2)
  val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dl)
  return deg(atan2(y, x)).mod(360.0)
}

fun shadowAzimuth(sunAzimuth: Double): Double = (sunAzimuth + 180.0).mod(360.0)

/** Signed degrees (−180..180) to turn from [referenceAzimuth] to face qibla. */
fun qiblaOffset(qiblaBearing: Double, referenceAzimuth: Double): Double =
  (qiblaBearing - referenceAzimuth + 540.0).mod(360.0) - 180.0

fun usableBodies(latitude: Double, longitude: Double, instant: Instant): UsableBodies {
  val sun = sunPosition(latitude, longitude, instant)
  val moon = moonPosition(latitude, longitude, instant)
  return UsableBodies(
    sun = sun.altitude > 0.0,
    moon = moon.altitude > 5.0 && moon.illumination > 0.1,
  )
}
