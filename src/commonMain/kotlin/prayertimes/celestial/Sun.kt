package prayertimes.celestial
import kotlin.time.Instant
import prayertimes.model.TimeUtils

private const val JD_UNIX_EPOCH = 2440587.5

fun sunPosition(latitude: Double, longitude: Double, instant: Instant): AzAlt {
  val millis = instant.toEpochMilliseconds()
  val jd = millis / TimeUtils.DAY.toDouble() + JD_UNIX_EPOCH
  val arr = SolarPosition.declinationAndEqT(jd)
  val declination = arr[0]; val eqT = arr[1]
  val utcHours = (millis.mod(TimeUtils.DAY.toLong())) / TimeUtils.HOUR.toDouble()
  val localApparentSolarTime = utcHours + longitude / 15.0 + eqT
  val hourAngle = 15.0 * (localApparentSolarTime - 12.0)
  return equatorialToHorizontal(declination, hourAngle, latitude)
}
