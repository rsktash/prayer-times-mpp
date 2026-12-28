package prayertimes

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import prayertimes.hijri.HijriDateInfo
import prayertimes.hijri.HijriHoliday
import prayertimes.hijri.UmmAlQura
import prayertimes.hijri.hijriDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `HijriDate.getHoliday()` and `HijriDateInfo.holiday` answer from one rule. */
class HijriHolidayRuleTest {
  private fun holidayOf(year: Int, month: Int, day: Int): HijriHoliday? =
    UmmAlQura.fromGregorian(year, month, day).getHoliday()

  @Test
  fun bothCallersAgreeOnEveryDateFrom2025To2028() {
    var date = LocalDate(2025, 1, 1)
    val last = LocalDate(2028, 12, 31)
    var total = 0
    val unequal = mutableListOf<String>()
    while (date <= last) {
      val h = UmmAlQura.fromGregorian(date.year, date.month.ordinal + 1, date.day)
      val viaInfo = HijriDateInfo(date, h.year, h.month, h.day, h.lastOfMonth).holiday
      if (h.getHoliday() != viaInfo) unequal += "$date: HijriDate=${h.getHoliday()} HijriDateInfo=$viaInfo"
      total++
      date = date.plus(DatePeriod(days = 1))
    }
    println("holiday rule dates checked: $total, equal: ${total - unequal.size}, unequal: ${unequal.size}")
    assertEquals(1461, total)
    assertEquals(0, unequal.size, "dates where the two callers disagree (${unequal.size} of $total), first: ${unequal.take(3)}")
  }

  @Test
  fun raghaibIsTheDayBeforeRajabsFirstFridayAndNoOtherDayOfTheYear() {
    var rajabsBeginningOnAFriday = 0
    for (shift in -1..1) {
      var day = LocalDate(2015, 10, 20)
      val last = LocalDate(2040, 1, 1)
      val nights = mutableListOf<LocalDate>()
      val firstFridays = mutableListOf<LocalDate>()
      while (day <= last) {
        val h = hijriDate(day, emptyList(), shift)
        if (h.getHoliday() == HijriHoliday.Raghaib) nights += day
        if (h.month == 7 && h.day <= 7 && day.dayOfWeek == DayOfWeek.FRIDAY) {
          firstFridays += day
          if (h.day == 1) rajabsBeginningOnAFriday++
        }
        day = day.plus(DatePeriod(days = 1))
      }
      assertEquals(firstFridays.map { it.plus(DatePeriod(days = -1)) }, nights, "shift $shift")
    }
    assertTrue(rajabsBeginningOnAFriday > 0, "a Rajab that begins on a Friday was walked")
  }

  // Dates below were read from java.time HijrahChronology (umalqura), not from this library.

  @Test
  fun aFridayThatIsNoHolyDayIsNotAHoliday() {
    // 2025-06-13 is a Friday, 17 Dhu al-Hijja 1446.
    assertEquals(null, holidayOf(2025, 6, 13))
  }

  @Test
  fun firstOfRamadanIsRamadan() {
    // 1 Ramadan 1446
    assertEquals(HijriHoliday.Ramadan, holidayOf(2025, 3, 1))
  }

  @Test
  fun ninthOfRabiAlAwwalIsNotAHoliday() {
    // 9 Rabi' al-Awwal 1447
    assertEquals(null, holidayOf(2025, 9, 1))
  }

  @Test
  fun twelfthOfRabiAlAwwalIsMawlid() {
    // 12 Rabi' al-Awwal 1447
    assertEquals(HijriHoliday.Mawlid, holidayOf(2025, 9, 4))
  }

  @Test
  fun twentySixthOfRajabIsMirajAndNoOtherDayOfRajabIs() {
    // Rajab 1448 is 10 December 2026 to 8 January 2027; its 26th is Monday 4 January.
    val rajab = generateSequence(LocalDate(2026, 12, 10)) { it.plus(DatePeriod(days = 1)) }.take(30)
    assertEquals(
      listOf(LocalDate(2027, 1, 4)),
      rajab.filter { holidayOf(it.year, it.month.ordinal + 1, it.day) == HijriHoliday.Miraj }.toList(),
    )
  }
}
