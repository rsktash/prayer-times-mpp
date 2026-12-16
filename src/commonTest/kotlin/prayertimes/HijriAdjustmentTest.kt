package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import prayertimes.hijri.HijriCalendar
import prayertimes.hijri.UmmAlQura
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Hijri adjustment moves the civil date fed to Umm al-Qura; the weekday stays the civil
 * date's. Expected Hijri dates were read from java.time HijrahChronology for `civil + adjustment`.
 */
class HijriAdjustmentTest {
  private fun at(date: LocalDate) = LocalDateTime(date, LocalTime(12, 0))

  private fun check(gy: Int, gm: Int, gd: Int, adjustment: Int, hy: Int, hm: Int, hd: Int) {
    val civil = LocalDate(gy, gm, gd)
    val h = HijriCalendar(at(civil), adjustment = adjustment).getHijriDate()
    val tag = "$civil adjustment $adjustment"
    assertEquals(hy, h.year, "$tag year")
    assertEquals(hm, h.month, "$tag month")
    assertEquals(hd, h.day, "$tag day")
    assertEquals(civil.dayOfWeek.isoDayNumber, h.dayOfWeek, "$tag dayOfWeek is the civil weekday")
  }

  @Test
  fun midMonth() {
    check(2026, 10, 26, -1, 1448, 5, 14)
    check(2026, 10, 26, 0, 1448, 5, 15)
    check(2026, 10, 26, 1, 1448, 5, 16)
  }

  @Test
  fun lastDayOfA29DayMonth() {
    check(2026, 9, 11, -1, 1448, 3, 28)
    check(2026, 9, 11, 0, 1448, 3, 29)
    check(2026, 9, 11, 1, 1448, 4, 1)
  }

  @Test
  fun lastDayOfA30DayMonth() {
    check(2026, 10, 11, -1, 1448, 4, 29)
    check(2026, 10, 11, 0, 1448, 4, 30)
    check(2026, 10, 11, 1, 1448, 5, 1)
  }

  @Test
  fun yearRolloverFromA29DayDhulHijjah() {
    check(2026, 6, 15, -1, 1447, 12, 28)
    check(2026, 6, 15, 0, 1447, 12, 29)
    check(2026, 6, 15, 1, 1448, 1, 1)
    check(2026, 6, 16, -1, 1447, 12, 29)
    check(2026, 6, 16, 0, 1448, 1, 1)
    check(2026, 6, 16, 1, 1448, 1, 2)
  }

  @Test
  fun yearRolloverFromA30DayDhulHijjah() {
    check(2027, 6, 5, -1, 1448, 12, 29)
    check(2027, 6, 5, 0, 1448, 12, 30)
    check(2027, 6, 5, 1, 1449, 1, 1)
    check(2027, 6, 6, -1, 1448, 12, 30)
    check(2027, 6, 6, 0, 1449, 1, 1)
    check(2027, 6, 6, 1, 1449, 1, 2)
  }

  @Test
  fun adjustmentZeroChangesNothing() {
    var date = LocalDate(2025, 1, 1)
    val last = LocalDate(2028, 12, 31)
    var count = 0
    while (date <= last) {
      val expected = UmmAlQura.fromGregorian(date.year, date.month.ordinal + 1, date.day)
      assertEquals(expected, HijriCalendar(at(date), adjustment = 0).getHijriDate(), "$date")
      date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
      count++
    }
    println("adjustment 0 matched UmmAlQura.fromGregorian on $count dates")
    assertEquals(1461, count)
  }
}
