package prayertimes

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import prayertimes.hijri.HijriDateInfo
import prayertimes.hijri.HijriHoliday
import prayertimes.hijri.UmmAlQura
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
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

  @Test
  fun deprecatedOffsetApiWarnsOnlyOnce() {
    val warnings = mutableListOf<String>()
    val originalWarn = js("console.warn")
    js("console").warn = { message: Any? -> warnings += message.toString() }

    try {
      computePrayerTimes(tashkentConfig(), 2024, 6, 1)
      computePrayerTimes(tashkentConfig(), 2024, 6, 2)
    } finally {
      js("console").warn = originalWarn
    }

    assertEquals(1, warnings.size)
    assertTrue(warnings.single().contains("PrayerTimeConfigJsZoned"))
    assertTrue(warnings.single().contains("cannot express daylight saving"))
  }

  private fun assertGolden(t: PrayerTimesJs) {
    assertEquals(2.8018755579920693, t.fajr, tol, "fajr")
    assertEquals(12.432438156531424, t.dhuhr, tol, "dhuhr")
    assertEquals(17.55783531992704, t.asr, tol, "asr")
    assertEquals(19.834136426428792, t.maghrib, tol, "maghrib")
    assertEquals(21.47583330465099, t.isha, tol, "isha")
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
  fun zonedApiRendersCairoIshaWithThePostTransitionOffset() {
    /*
     * Prayer instants are zone-independent by design; the zone affects rendering
     * and calendar-day selection only. Cairo falls back at 2026-10-29T21:00Z,
     * from UTC+3 to UTC+2, so this Isha instant is after the boundary and renders
     * one hour earlier in Africa/Cairo than under the stale fixed +3 offset.
     */
    val cairoIsha = Instant.fromEpochMilliseconds(
      computePrayerTimesZoned(
        PrayerTimeConfigJsZoned(30.04, 31.24, "Africa/Cairo"),
        2026,
        10,
        30,
      ).isha.toLong(),
    )
    val cairoLocal = cairoIsha.toLocalDateTime(TimeZone.of("Africa/Cairo"))
    val fixedPlusThreeLocal = cairoIsha.toLocalDateTime(
      FixedOffsetTimeZone(UtcOffset(seconds = 3 * 3600)),
    )

    assertEquals(Instant.parse("2026-10-30T16:17:00Z"), cairoIsha)
    assertEquals(LocalDateTime(2026, 10, 30, 18, 17), cairoLocal)
    assertEquals(LocalDateTime(2026, 10, 30, 19, 17), fixedPlusThreeLocal)
    assertEquals(
      1.hours,
      fixedPlusThreeLocal.toInstant(TimeZone.UTC) - cairoLocal.toInstant(TimeZone.UTC),
      "fixed +3 must render the same instant one wall-clock hour later",
    )

    val tashkentIsha = Instant.fromEpochMilliseconds(
      computePrayerTimesZoned(
        PrayerTimeConfigJsZoned(41.31, 69.24, "Asia/Tashkent"),
        2026,
        10,
        30,
      ).isha.toLong(),
    )
    val tashkentLocal = tashkentIsha.toLocalDateTime(TimeZone.of("Asia/Tashkent"))
    val fixedPlusFiveLocal = tashkentIsha.toLocalDateTime(
      FixedOffsetTimeZone(UtcOffset(seconds = 5 * 3600)),
    )

    assertEquals(Instant.parse("2026-10-30T13:38:00Z"), tashkentIsha)
    assertEquals(LocalDateTime(2026, 10, 30, 18, 38), tashkentLocal)
    assertEquals(tashkentLocal, fixedPlusFiveLocal, "Tashkent must have no rendering difference")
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

    assertEquals(1_780_264_140_000.0, result.fajr, "fajr")
    assertEquals(1_780_271_520_000.0, result.sunrise, "sunrise")
    assertEquals(1_780_278_360_000.0, result.duha, "duha")
    assertEquals(1_780_298_760_000.0, result.dhuhr, "dhuhr")
    assertEquals(1_780_317_180_000.0, result.asr, "asr")
    assertEquals(1_780_325_400_000.0, result.sunset, "sunset")
    assertEquals(1_780_325_400_000.0, result.maghrib, "maghrib")
    assertEquals(1_780_331_280_000.0, result.isha, "isha")
    assertEquals(1_780_344_120_000.0, result.tahajjud, "tahajjud")
  }

  @Test
  fun zonedApiGivesTromsoMidwinterSixBoardTimesInOrder() {
    val zone = TimeZone.of("Europe/Oslo")
    val result = computePrayerTimesZoned(
      PrayerTimeConfigJsZoned(69.6489, 18.95508, "Europe/Oslo").apply {
        methodParams = MethodParamsJs(
          fajrIsAngle = true, fajrValue = 18.0,
          asrIsAngle = true, asrValue = 1,
          maghribIsAngle = false, maghribValue = 0.0,
          ishaIsAngle = true, ishaValue = 17.0,
        )
        asrJuristic = 1
        highLatitudeMethod = "angleBased"
        countryCode = "NO"
        maghribMinutes = 2.0
      },
      2026,
      12,
      18,
    )
    val requestedDateFill = LocalDateTime(2026, 12, 18, 12, 0).toInstant(zone).toEpochMilliseconds().toDouble()
    val board = listOf(result.fajr, result.sunrise, result.dhuhr, result.asr, result.maghrib, result.isha)

    board.forEach { assertTrue(it != requestedDateFill, "board time $it is the requested-date fill") }
    assertTrue(board.zipWithNext().all { (a, b) -> a < b }, "board times must be in strict order: $board")
  }

  private fun moscowIsha(extension: String?, month: Int, day: Int): Instant = Instant.fromEpochMilliseconds(
    computePrayerTimesZoned(
      PrayerTimeConfigJsZoned(55.7558, 37.6173, "Europe/Moscow").apply {
        methodParams = MethodParamsJs(
          fajrIsAngle = true, fajrValue = 18.0,
          asrIsAngle = true, asrValue = 1,
          maghribIsAngle = false, maghribValue = 0.0,
          ishaIsAngle = true, ishaValue = 15.0,
        ).apply { this.extension = extension }
        asrJuristic = 1
        highLatitudeMethod = "angleBased"
        countryCode = "RU"
        sunriseMinutes = -5.0
        maghribMinutes = 5.0
      },
      2026,
      month,
      day,
    ).isha.toLong(),
  )

  @Test
  fun zonedMethodParamsCarryTheExtensionName() {
    // The JVM's Moscow Isha with the method naming DUMRF_SUMMER (MethodExtensionTest).
    val jvmIsha = listOf(
      Triple(6, 15, LocalDateTime(2026, 6, 15, 23, 12)),
      Triple(7, 15, LocalDateTime(2026, 7, 15, 23, 2)),
      Triple(7, 30, LocalDateTime(2026, 7, 30, 22, 42)),
    )
    val moscow = TimeZone.of("Europe/Moscow")
    for ((month, day, local) in jvmIsha) {
      assertEquals(local, moscowIsha("DUMRF_SUMMER", month, day).toLocalDateTime(moscow), "DUMRF_SUMMER Isha 2026-$month-$day")
      assertEquals(moscowIsha(null, month, day), moscowIsha("NO_SUCH_EXTENSION", month, day), "unknown name Isha 2026-$month-$day")
    }
  }

  @Test
  fun zonedMeccahRamadanGivesIsha120MinutesAfterMaghribInRamadanOnly() {
    val config = PrayerTimeConfigJsZoned(21.3891, 39.8579, "Asia/Riyadh").apply {
      methodParams = MethodParamsJs(
        fajrIsAngle = true, fajrValue = 18.5,
        asrIsAngle = true, asrValue = 1,
        maghribIsAngle = false, maghribValue = 0.0,
        ishaIsAngle = false, ishaValue = 90.0,
      ).apply { extension = "MECCAH_RAMADAN" }
      asrJuristic = 1
      countryCode = "SA"
      maghribMinutes = 2.0
      ishaMinutes = 2.0
    }
    // Ramadan 1448 runs from 8 February to 8 March 2027.
    val minutesAfterMaghrib = listOf(
      LocalDate(2027, 2, 7) to 90.0,
      LocalDate(2027, 2, 8) to 120.0,
      LocalDate(2027, 3, 8) to 120.0,
      LocalDate(2027, 3, 9) to 90.0,
      LocalDate(2027, 7, 15) to 90.0,
    )
    for ((date, minutes) in minutesAfterMaghrib) {
      val times = computePrayerTimesZoned(config, date.year, date.month.ordinal + 1, date.day)
      assertEquals(minutes, (times.isha - times.maghrib) / 60_000, "Isha after Maghrib on $date")
    }
  }

  @Test
  fun hijriHolidayMatchesTheHijriDateInfoRuleForEveryDateFrom2025To2028() {
    var date = LocalDate(2025, 1, 1)
    val last = LocalDate(2028, 12, 31)
    var count = 0
    val seen = mutableSetOf<String>()
    while (date <= last) {
      val h = UmmAlQura.fromGregorian(date.year, date.month.ordinal + 1, date.day)
      val expected = HijriDateInfo(date, h.year, h.month, h.day, h.lastOfMonth).holiday?.name
      val actual = gregorianToHijri(date.year, date.month.ordinal + 1, date.day).holiday
      assertEquals(expected, actual, "holiday of $date")
      if (actual != null) seen += actual
      count++
      date = date.plus(DatePeriod(days = 1))
    }
    println("hijri holiday dates checked: $count")
    val reachable = HijriHoliday.entries.filter { it != HijriHoliday.Juma }.map { it.name }.toSet()
    assertEquals(reachable, seen, "every reachable HijriHoliday occurs in 2025..2028")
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
