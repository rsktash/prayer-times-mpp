package prayertimes

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import prayertimes.hijri.HijriDateInfo
import prayertimes.hijri.HijriHoliday
import prayertimes.hijri.UmmAlQura
import kotlin.test.Test
import kotlin.test.assertEquals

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
      val viaInfo = HijriDateInfo(date, h.year, h.month, h.day).holiday
      if (h.getHoliday() != viaInfo) unequal += "$date: HijriDate=${h.getHoliday()} HijriDateInfo=$viaInfo"
      total++
      date = date.plus(DatePeriod(days = 1))
    }
    println("holiday rule dates checked: $total, equal: ${total - unequal.size}, unequal: ${unequal.size}")
    assertEquals(1461, total)
    assertEquals(0, unequal.size, "dates where the two callers disagree (${unequal.size} of $total), first: ${unequal.take(3)}")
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
}
