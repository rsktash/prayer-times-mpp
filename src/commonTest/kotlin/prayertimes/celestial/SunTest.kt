package prayertimes.celestial
import kotlinx.datetime.*
import kotlin.time.Instant
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SunTest {
  private val tz = TimeZone.of("UTC+05:00")
  private fun instantAt(localHours: Double): Instant {
    val h = floor(localHours).toInt(); val m = ((localHours - h) * 60).roundToInt().coerceIn(0, 59)
    return LocalDateTime(2024, 6, 1, h, m).toInstant(tz)
  }
  @Test fun altitudeNearZeroAtSunriseAndSunset() {
    val raw = PrayerTimeCalculator {
      latitude = 41.31; longitude = 69.24; timeZoneOffset = 5 * 3600
      countryCode = "UZ"
      adjustHighLats = HighLatitudeMethod.None
    }.calcPrayerTimes(LocalDateTime(2024, 6, 1, 0, 0).toInstant(tz), tz)
    assertEquals(0.0, sunPosition(41.31, 69.24, instantAt(raw.sunrise)).altitude, 1.0, "sunrise altitude")
    assertEquals(0.0, sunPosition(41.31, 69.24, instantAt(raw.sunset)).altitude, 1.0, "sunset altitude")
    assertTrue(sunPosition(41.31, 69.24, instantAt(raw.dhuhr)).azimuth in 175.0..190.0, "dhuhr azimuth ~ south")
  }
}
