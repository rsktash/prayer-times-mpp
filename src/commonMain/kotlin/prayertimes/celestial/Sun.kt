package prayertimes.celestial
import kotlinx.datetime.Instant

private const val JD_UNIX_EPOCH = 2440587.5

fun sunPosition(latitude: Double, longitude: Double, instant: Instant): AzAlt {
  val millis = instant.toEpochMilliseconds()
  val jd = millis / 86_400_000.0 + JD_UNIX_EPOCH
  val arr = SolarPosition.declinationAndEqT(jd)
  val declination = arr[0]; val eqT = arr[1]
  val utcHours = (millis.mod(86_400_000L)) / 3_600_000.0
  val localApparentSolarTime = utcHours + longitude / 15.0 + eqT
  val hourAngle = 15.0 * (localApparentSolarTime - 12.0)
  return equatorialToHorizontal(declination, hourAngle, latitude)
}
