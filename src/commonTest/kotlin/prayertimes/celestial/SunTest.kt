package prayertimes.celestial
import kotlinx.datetime.*
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SunTest {
  private val tz = TimeZone.of("UTC+05:00")
  @Test fun altitudeNearZeroAtSunriseAndSunset() {
    val times = PrayerTimeCalculator {
      latitude = 41.31; longitude = 69.24
      countryCode = "UZ"
      adjustHighLats = HighLatitudeMethod.None
    }.calcPrayerTimes(LocalDateTime(2024, 6, 1, 0, 0).toInstant(tz), tz).convertToDate(tz)
    assertEquals(0.0, sunPosition(41.31, 69.24, times.sunrise).altitude, 1.0, "sunrise altitude")
    assertEquals(0.0, sunPosition(41.31, 69.24, times.sunset).altitude, 1.0, "sunset altitude")
    assertTrue(sunPosition(41.31, 69.24, times.dhuhr).azimuth in 175.0..190.0, "dhuhr azimuth ~ south")
  }
}
