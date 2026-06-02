package prayertimes

import kotlin.test.Test
import kotlin.test.assertEquals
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
}
