package prayertimes

import prayertimes.hijri.UmmAlQura
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Cross-target check of the pure Umm al-Qura converter against reference pairs captured from
 * java.time HijrahChronology. Runs on JVM, JS and iOS — proving identical Hijri output across
 * platforms (the whole point of replacing the divergent OS calendars).
 */
class UmmAlQuraTest {
  private fun check(gy: Int, gm: Int, gd: Int, hy: Int, hm: Int, hd: Int, dow: Int) {
    val h = UmmAlQura.fromGregorian(gy, gm, gd)
    assertEquals(hy, h.year, "$gy-$gm-$gd year")
    assertEquals(hm, h.month, "$gy-$gm-$gd month")
    assertEquals(hd, h.day, "$gy-$gm-$gd day")
    assertEquals(dow, h.dayOfWeek, "$gy-$gm-$gd dayOfWeek")
    // round-trip: Hijri -> epochDay -> Hijri
    val epoch = UmmAlQura.toEpochDay(hy, hm, hd)
    val back = UmmAlQura.fromEpochDay(epoch, dow)
    assertEquals(h, back, "$gy-$gm-$gd round-trip")
  }

  @Test
  fun knownUmmAlQuraDates() {
    check(2024, 7, 7, 1446, 1, 1, 7)
    check(2000, 1, 1, 1420, 9, 24, 6)
    check(1990, 5, 15, 1410, 10, 20, 2)
    check(2030, 12, 31, 1452, 9, 6, 2)
    check(2025, 3, 1, 1446, 9, 1, 6)
    check(1947, 8, 15, 1366, 9, 28, 5)
  }
}
