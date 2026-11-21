package prayertimes

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Cross-target golden vector: the same pure-math inputs must produce the same prayer
 * times on JVM, JS (node) and iOS. This is the divergence guard for the shared lib —
 * if JS output drifts from JVM/iOS, this test fails on that target.
 *
 * Inputs are fully deterministic: a fixed-offset TimeZone (no tzdb lookup) and an
 * explicit Instant, at a low latitude (Tashkent) so no system-timezone-dependent
 * high-latitude path is taken. The vector asserts absolute instants so it guards the
 * calculation result rather than a platform-specific clock rendering.
 */
class PrayerTimesGoldenTest {
  @Test
  fun tashkentGoldenVector() {
    val tz = TimeZone.of("UTC+05:00")
    val date = LocalDateTime(2026, 6, 1, 0, 0).toInstant(tz)
    val calc = PrayerTimeCalculator {
      latitude = 41.31
      longitude = 69.24
      countryCode = "UZ"
      adjustHighLats = HighLatitudeMethod.None
    }
    val t = calc.calcPrayerTimes(date, tz).convertToDate(tz)

    assertEquals(EXP_FAJR_MS, t.fajr.toEpochMilliseconds(), "fajr")
    assertEquals(EXP_SUNRISE_MS, t.sunrise.toEpochMilliseconds(), "sunrise")
    assertEquals(EXP_DUHA_MS, t.duha.toEpochMilliseconds(), "duha")
    assertEquals(EXP_DHUHR_MS, t.dhuhr.toEpochMilliseconds(), "dhuhr")
    assertEquals(EXP_ASR_MS, t.asr.toEpochMilliseconds(), "asr")
    assertEquals(EXP_SUNSET_MS, t.sunset.toEpochMilliseconds(), "sunset")
    assertEquals(EXP_MAGHRIB_MS, t.maghrib.toEpochMilliseconds(), "maghrib")
    assertEquals(EXP_ISHA_MS, t.isha.toEpochMilliseconds(), "isha")
    assertEquals(EXP_TAHAJJUD_MS, t.tahajjud.toEpochMilliseconds(), "tahajjud")
  }

  companion object {
    // Recorded from the calculation and cross-checked against reference-vectors.json for Tashkent on 2026-06-01.
    const val EXP_FAJR_MS = 1_780_264_140_000L       // 2026-06-01T02:49 +05:00
    const val EXP_SUNRISE_MS = 1_780_271_520_000L    // 2026-06-01T04:52 +05:00
    const val EXP_DUHA_MS = 1_780_278_360_000L       // 2026-06-01T06:46 +05:00
    const val EXP_DHUHR_MS = 1_780_298_760_000L      // 2026-06-01T12:26 +05:00
    const val EXP_ASR_MS = 1_780_317_180_000L        // 2026-06-01T17:33 +05:00
    const val EXP_SUNSET_MS = 1_780_325_400_000L     // 2026-06-01T19:50 +05:00
    const val EXP_MAGHRIB_MS = 1_780_325_400_000L    // 2026-06-01T19:50 +05:00
    const val EXP_ISHA_MS = 1_780_331_280_000L       // 2026-06-01T21:28 +05:00
    const val EXP_TAHAJJUD_MS = 1_780_344_120_000L   // 2026-06-02T01:02 +05:00
  }
}
