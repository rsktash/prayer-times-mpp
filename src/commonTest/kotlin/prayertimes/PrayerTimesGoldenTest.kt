package prayertimes

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Cross-target golden vector: the same pure-math inputs must produce the same prayer
 * times on JVM, JS (node) and iOS. This is the divergence guard for the shared lib —
 * if JS output drifts from JVM/iOS, this test fails on that target.
 *
 * Inputs are fully deterministic: a fixed-offset TimeZone (no tzdb lookup) and an
 * explicit Instant, at a low latitude (Tashkent) so no system-timezone-dependent
 * high-latitude path is taken. Times are raw hours-of-day (Double).
 */
class PrayerTimesGoldenTest {
  @Test
  fun tashkentGoldenVector() {
    val tz = TimeZone.of("UTC+05:00")
    val date = LocalDateTime(2024, 6, 1, 0, 0).toInstant(tz)
    val calc = PrayerTimeCalculator {
      latitude = 41.31
      longitude = 69.24
      timeZoneOffset = 5 * 3600
      countryCode = "UZ"
      adjustHighLats = HighLatitudeMethod.None
    }
    val t = calc.calcPrayerTimes(date, tz)

    assertEquals(EXP_FAJR, t.fajr, TOL, "fajr")
    assertEquals(EXP_DHUHR, t.dhuhr, TOL, "dhuhr")
    assertEquals(EXP_ASR, t.asr, TOL, "asr")
    assertEquals(EXP_MAGHRIB, t.maghrib, TOL, "maghrib")
    assertEquals(EXP_ISHA, t.isha, TOL, "isha")
  }

  companion object {
    // tolerance ~3.6ms in hours — proves cross-platform equivalence while allowing
    // last-ULP trig differences between JVM / JS / Native.
    const val TOL = 1e-6

    // Golden values captured from the JVM run (Tashkent, 2024-06-01, GMT+5).
    const val EXP_FAJR = 2.79453946196319
    const val EXP_DHUHR = 12.433710509572768
    const val EXP_ASR = 17.56154382211784
    const val EXP_MAGHRIB = 19.8400628097884
    const val EXP_ISHA = 21.484280270705554
  }
}
