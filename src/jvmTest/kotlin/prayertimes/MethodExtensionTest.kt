package prayertimes

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import prayertimes.model.HighLatitudeMethod
import prayertimes.model.PrayerAdjustments
import prayertimes.prayertimes.CalcMethod
import prayertimes.prayertimes.MethodParams
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.PrayerTimes
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * A method's named extension runs as a second pass after the regular times. DUMRF_SUMMER sets Moscow's Isha on
 * the days its portion angle is above the Isha angle (29 April to 2 August), under every high-latitude method,
 * and changes nothing else; a place where its rule never bites, and an unknown name, keep the regular times.
 *
 * MECCAH_RAMADAN moves Isha 30 minutes later on the days of Umm al-Qura's Ramadan and changes nothing else.
 *
 * SUMMER_ISHA is ru_isha_rule.py's rule_isha_local for Moscow on every 2026 day whose isha_angle is above 15.
 */
class MethodExtensionTest {
  @Test
  fun dumrfSummerSetsMoscowIshaOnItsDaysUnderEveryHighLatitudeMethod() {
    val expected = SUMMER_ISHA.trim().lines().map { it.trim().split(' ') }.associate { (d, hm) -> LocalDate.parse(d) to hm }
    println("METHOD_EXTENSION derived days=${expected.size}")
    assertEquals(96, expected.size, "derived day count")
    val methods = HighLatitudeMethod.entries
    println("METHOD_EXTENSION high-latitude methods=${methods.size}")
    assertEquals(7, methods.size)
    for (method in methods) {
      val calculator = moscow(method, DUMRF_SUMMER)
      val misses = expected.filter { (date, hm) -> hm(calculator.board(date, MOSCOW_TZ).isha, MOSCOW_TZ) != hm }
      println("METHOD_EXTENSION isha $method equal=${expected.size - misses.size} of ${expected.size}")
      assertEquals(emptyList(), misses.keys.map { "$it want=${expected[it]} got=${hm(calculator.board(it, MOSCOW_TZ).isha, MOSCOW_TZ)}" }.take(5), "$method")
    }
  }

  @Test
  fun dumrfSummerChangesNothingElseUnderEveryHighLatitudeMethod() {
    val summerDays = SUMMER_ISHA.trim().lines().map { LocalDate.parse(it.trim().substringBefore(' ')) }.toSet()
    for (method in HighLatitudeMethod.entries) {
      val named = moscow(method, DUMRF_SUMMER)
      val plain = moscow(method, null)
      var others = 0
      var ishaOutside = 0
      var outsideDays = 0
      for (date in daysOf2026()) {
        val a = named.board(date, MOSCOW_TZ)
        val b = plain.board(date, MOSCOW_TZ)
        if (listOf(a.fajr, a.sunrise, a.dhuhr, a.asr, a.maghrib) == listOf(b.fajr, b.sunrise, b.dhuhr, b.asr, b.maghrib)) others++
        if (date !in summerDays) {
          outsideDays++
          if (a.isha == b.isha) ishaOutside++
        }
      }
      println("METHOD_EXTENSION unchanged $method fajr-to-maghrib=$others isha-outside=$ishaOutside of $outsideDays")
      assertEquals(365, others, "$method: Fajr..Maghrib with the name equal those without it")
      assertEquals(269, outsideDays, "$method: days outside the derived set")
      assertEquals(269, ishaOutside, "$method: Isha outside the derived set")
    }
  }

  @Test
  fun placesWhereTheRuleNeverBitesKeepTheirTimes() {
    val places = listOf(
      Triple("tashkent", 41.31 to 69.24, TimeZone.of("UTC+05:00")),
      Triple("cape-town", -33.92 to 18.42, TimeZone.of("UTC+02:00")),
    )
    for ((name, coordinates, tz) in places) {
      val named = calculator(coordinates.first, coordinates.second, HighLatitudeMethod.AngleBased, DUMRF_SUMMER)
      val plain = calculator(coordinates.first, coordinates.second, HighLatitudeMethod.AngleBased, null)
      val same = daysOf2026().count { named.board(it, tz).six() == plain.board(it, tz).six() }
      println("METHOD_EXTENSION no-change $name days=$same")
      assertEquals(365, same, name)
    }
  }

  @Test
  fun anUnknownNameIsIgnored() {
    val plain = moscow(HighLatitudeMethod.AngleBased, null)
    val days = daysOf2026().filter { it.month.ordinal + 1 in 6..7 }
    for (unknown in listOf("NO_SUCH_EXTENSION", "dumrf_summer")) {
      val named = moscow(HighLatitudeMethod.AngleBased, unknown)
      val same = days.count { named.board(it, MOSCOW_TZ).six() == plain.board(it, MOSCOW_TZ).six() }
      println("METHOD_EXTENSION unknown $unknown days=$same of ${days.size}")
      assertEquals(61, days.size)
      assertEquals(61, same, unknown)
    }
  }

  @Test
  fun meccahRamadanGivesIsha120MinutesAfterMaghribFromTheFirstDayOfRamadanToTheLast() {
    val minutesAfterMaghrib = mapOf(
      // Ramadan 1448 has 29 days.
      "2027-02-07" to 90L, "2027-02-08" to 120L, "2027-03-08" to 120L, "2027-03-09" to 90L,
      // Ramadan 1447 has 30 days.
      "2026-02-17" to 90L, "2026-02-18" to 120L, "2026-03-19" to 120L, "2026-03-20" to 90L,
      "2027-07-15" to 90L,
    )
    for ((date, minutes) in minutesAfterMaghrib) {
      val board = meccah(MECCAH_RAMADAN).board(LocalDate.parse(date), MAKKAH_TZ)
      assertEquals(minutes, (board.isha - board.maghrib).inWholeMinutes, date)
    }
  }

  @Test
  fun aPersonsOwnIshaMinutesAreAddedAfterMeccahRamadan() {
    val board = meccah(MECCAH_RAMADAN, ishaMinutes = 2.0 + 7.0).board(LocalDate(2027, 2, 8), MAKKAH_TZ)
    assertEquals(127, (board.isha - board.maghrib).inWholeMinutes)
  }

  @Test
  fun meccahRamadanMovesOnlyIshaBy30MinutesFarFromMakkahUnderEveryHighLatitudeMethod() {
    // Ramadan 1438 runs from 27 May to 24 June 2017, when Tromso's sun does not set.
    val days = mapOf("2017-05-26" to 0L, "2017-05-27" to 30L, "2017-06-24" to 30L, "2017-06-25" to 0L)
    val places = mapOf(
      "moscow" to Triple(55.7558, 37.6173, TimeZone.of("UTC+03:00")),
      "tromso" to Triple(69.6489, 18.95508, TimeZone.of("UTC+02:00")),
      "honolulu" to Triple(21.3069, -157.8583, TimeZone.of("UTC-10:00")),
    )
    for ((name, place) in places) for (method in HighLatitudeMethod.entries) for ((day, later) in days) {
      val (lat, lon, tz) = place
      val date = LocalDate.parse(day)
      val named = meccah(MECCAH_RAMADAN, lat, lon, method).board(date, tz)
      val plain = meccah(null, lat, lon, method).board(date, tz)
      assertEquals(plain.six().dropLast(1), named.six().dropLast(1), "$name $method $day: Fajr to Maghrib")
      assertEquals(later, (named.isha - plain.isha).inWholeMinutes, "$name $method $day: Isha")
    }
  }

  private fun meccah(
    extension: String?,
    lat: Double = 21.3891,
    lon: Double = 39.8579,
    method: HighLatitudeMethod = HighLatitudeMethod.None,
    ishaMinutes: Double = 2.0,
  ) = PrayerTimeCalculator {
    latitude = lat
    longitude = lon
    methodParams = MethodParams(
      fajrMethod = CalcMethod.Angle, fajrValue = 18.5,
      asrMethod = CalcMethod.Angle, asrValue = 1,
      maghribMethod = CalcMethod.Minutes, maghribValue = 0.0,
      ishaMethod = CalcMethod.Minutes, ishaValue = 90.0,
      extension = extension,
    )
    asrJuristic = 1
    adjustHighLats = method
    adjustments = PrayerAdjustments(fajr = 0.0, sunrise = 0.0, dhuhr = 0.0, asr = 0.0, maghrib = 2.0, isha = ishaMinutes)
  }

  private fun moscow(method: HighLatitudeMethod, extension: String?) = calculator(55.7558, 37.6173, method, extension)

  private fun calculator(lat: Double, lon: Double, method: HighLatitudeMethod, extension: String?) = PrayerTimeCalculator {
    latitude = lat
    longitude = lon
    methodParams = MethodParams(
      fajrMethod = CalcMethod.Angle, fajrValue = 18.0,
      asrMethod = CalcMethod.Angle, asrValue = 1,
      maghribMethod = CalcMethod.Minutes, maghribValue = 0.0,
      ishaMethod = CalcMethod.Angle, ishaValue = 15.0,
      extension = extension,
    )
    asrJuristic = 1
    adjustHighLats = method
    adjustments = PrayerAdjustments(fajr = 0.0, sunrise = -5.0, dhuhr = 0.0, asr = 0.0, maghrib = 5.0, isha = 0.0)
  }

  private fun PrayerTimeCalculator.board(date: LocalDate, tz: TimeZone): PrayerTimes =
    calcPrayerTimes(date.atStartOfDayIn(tz), tz).convertToDate(tz)

  private fun PrayerTimes.six(): List<Instant> = listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)

  private fun hm(instant: Instant, tz: TimeZone): String {
    val local = instant.toLocalDateTime(tz)
    return "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
  }

  private fun daysOf2026(): List<LocalDate> =
    generateSequence(LocalDate(2026, 1, 1)) { it.plus(DatePeriod(days = 1)) }.takeWhile { it.year == 2026 }.toList()

  private companion object {
    const val DUMRF_SUMMER = "DUMRF_SUMMER"
    const val MECCAH_RAMADAN = "MECCAH_RAMADAN"
    val MAKKAH_TZ = TimeZone.of("UTC+03:00")
    val MOSCOW_TZ = TimeZone.of("UTC+03:00")

    // ru_isha_rule.py rule_isha_local, Moscow (55.7558, 37.6173, UTC+3), 2026 days with isha_angle above 15 (96 rows).
    val SUMMER_ISHA = """
      2026-04-29 22:18
      2026-04-30 22:19
      2026-05-01 22:20
      2026-05-02 22:23
      2026-05-03 22:23
      2026-05-04 22:24
      2026-05-05 22:27
      2026-05-06 22:28
      2026-05-07 22:29
      2026-05-08 22:32
      2026-05-09 22:33
      2026-05-10 22:34
      2026-05-11 22:37
      2026-05-12 22:38
      2026-05-13 22:38
      2026-05-14 22:41
      2026-05-15 22:42
      2026-05-16 22:43
      2026-05-17 22:46
      2026-05-18 22:46
      2026-05-19 22:47
      2026-05-20 22:50
      2026-05-21 22:51
      2026-05-22 22:51
      2026-05-23 22:54
      2026-05-24 22:55
      2026-05-25 22:55
      2026-05-26 22:58
      2026-05-27 22:59
      2026-05-28 22:59
      2026-05-29 23:02
      2026-05-30 23:02
      2026-05-31 23:03
      2026-06-01 23:05
      2026-06-02 23:06
      2026-06-03 23:07
      2026-06-04 23:07
      2026-06-05 23:08
      2026-06-06 23:08
      2026-06-07 23:09
      2026-06-08 23:09
      2026-06-09 23:10
      2026-06-10 23:10
      2026-06-11 23:11
      2026-06-12 23:11
      2026-06-13 23:12
      2026-06-14 23:12
      2026-06-15 23:12
      2026-06-16 23:13
      2026-06-17 23:13
      2026-06-18 23:13
      2026-06-19 23:14
      2026-06-20 23:14
      2026-06-21 23:14
      2026-06-22 23:14
      2026-06-23 23:14
      2026-06-24 23:15
      2026-06-25 23:15
      2026-06-26 23:15
      2026-06-27 23:15
      2026-06-28 23:15
      2026-06-29 23:15
      2026-06-30 23:15
      2026-07-01 23:13
      2026-07-02 23:13
      2026-07-03 23:13
      2026-07-04 23:11
      2026-07-05 23:11
      2026-07-06 23:11
      2026-07-07 23:09
      2026-07-08 23:08
      2026-07-09 23:08
      2026-07-10 23:06
      2026-07-11 23:06
      2026-07-12 23:05
      2026-07-13 23:03
      2026-07-14 23:03
      2026-07-15 23:02
      2026-07-16 23:00
      2026-07-17 22:59
      2026-07-18 22:59
      2026-07-19 22:56
      2026-07-20 22:56
      2026-07-21 22:55
      2026-07-22 22:52
      2026-07-23 22:52
      2026-07-24 22:51
      2026-07-25 22:48
      2026-07-26 22:47
      2026-07-27 22:46
      2026-07-28 22:44
      2026-07-29 22:43
      2026-07-30 22:42
      2026-07-31 22:39
      2026-08-01 22:38
      2026-08-02 22:37
    """
  }
}
