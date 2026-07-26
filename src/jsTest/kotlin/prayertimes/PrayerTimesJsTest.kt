package prayertimes

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Proves the JS-exported facade produces the same vector as the cross-target golden test
 * (see PrayerTimesGoldenTest), via the config object with BOTH a preset and a
 * dynamically-built MethodParamsJs — so TS consumers get the same math as native consumers.
 */
class PrayerTimesJsTest {
  private val tol = 1e-6

  private fun tashkentConfig() = PrayerTimeConfigJs(41.31, 69.24, 5 * 3600).apply {
    asrJuristic = 2
  }

  private fun assertGolden(t: PrayerTimesJs) {
    assertEquals(2.79453946196319, t.fajr, tol, "fajr")
    assertEquals(12.433710509572768, t.dhuhr, tol, "dhuhr")
    assertEquals(17.56154382211784, t.asr, tol, "asr")
    assertEquals(19.8400628097884, t.maghrib, tol, "maghrib")
    assertEquals(21.484280270705554, t.isha, tol, "isha")
  }

  @Test
  fun presetPathMatchesGoldenVector() {
    val c = tashkentConfig().apply { methodParams = methodParamsPreset("default") }
    assertGolden(computePrayerTimes(c, 2024, 6, 1))
  }

  @Test
  fun dynamicParamsPathMatchesGoldenVector() {
    // The "default" method built by hand — the dynamic path dhikr will use (params from a DB).
    val c = tashkentConfig().apply {
      methodParams = MethodParamsJs(
        fajrIsAngle = true, fajrValue = 18.0,
        asrIsAngle = true, asrValue = 1,
        maghribIsAngle = false, maghribValue = 0.0,
        ishaIsAngle = true, ishaValue = 15.0,
      )
    }
    assertGolden(computePrayerTimes(c, 2024, 6, 1))
  }

  @Test
  fun ishaPresetChangesTheResult() {
    val base = tashkentConfig().apply { methodParams = methodParamsPreset("default") }
    val isna = tashkentConfig().apply { methodParams = methodParamsPreset("isna") }
    val a = computePrayerTimes(base, 2024, 6, 1)
    val b = computePrayerTimes(isna, 2024, 6, 1)
    // ISNA fajr is a 15° angle vs default 18° — the params must actually drive the math.
    assertTrue(kotlin.math.abs(a.fajr - b.fajr) > tol, "ISNA fajr should differ from default")
  }

  @Test
  fun zonedApiDiffersFromOffsetApiAcrossACairoTransition() {
    // Cairo falls back at 2026-10-29T21:00Z, from UTC+3 to UTC+2.
    val result = computePrayerTimesZoned(
      PrayerTimeConfigJsZoned(30.04, 31.24, "Africa/Cairo"),
      2026,
      10,
      29,
    )
    val offsetSeconds = 3 * 3600
    val offsetBased = computePrayerTimes(
      PrayerTimeConfigJs(30.04, 31.24, offsetSeconds),
      2026,
      10,
      29,
    )
    val offsetBasedIshaMillis = (
      LocalDateTime(2026, 10, 29, 0, 0)
        .toInstant(FixedOffsetTimeZone(UtcOffset(seconds = offsetSeconds))) +
        offsetBased.isha.hours
      ).toEpochMilliseconds().toDouble()

    assertTrue(
      abs(result.isha - offsetBasedIshaMillis) > 60_000.0,
      "Isha must reflect Cairo's changing offset",
    )
  }

  @Test
  fun zonedPathMatchesTashkentGoldenVector() {
    val result = computePrayerTimesZoned(
      PrayerTimeConfigJsZoned(41.31, 69.24, "Asia/Tashkent").apply {
        countryCode = "UZ"
      },
      2026,
      6,
      1,
    )

    assertEquals(1_780_264_080_000.0, result.fajr, "fajr")
    assertEquals(1_780_271_520_000.0, result.sunrise, "sunrise")
    assertEquals(1_780_278_360_000.0, result.duha, "duha")
    assertEquals(1_780_298_760_000.0, result.dhuhr, "dhuhr")
    assertEquals(1_780_317_180_000.0, result.asr, "asr")
    assertEquals(1_780_325_400_000.0, result.sunset, "sunset")
    assertEquals(1_780_325_400_000.0, result.maghrib, "maghrib")
    assertEquals(1_780_331_340_000.0, result.isha, "isha")
    assertEquals(1_780_344_120_000.0, result.tahajjud, "tahajjud")
  }

  @Test
  fun zonedApiRejectsAnInvalidZoneId() {
    val badId = "Nope/Nope"
    val error = assertFailsWith<IllegalArgumentException> {
      computePrayerTimesZoned(PrayerTimeConfigJsZoned(0.0, 0.0, badId), 2026, 1, 1)
    }

    assertTrue(error.message.orEmpty().contains(badId), "error must name the invalid zone id")
  }
}
