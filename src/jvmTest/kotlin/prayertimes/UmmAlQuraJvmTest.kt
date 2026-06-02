package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import prayertimes.hijri.UmmAlQura
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Exhaustive oracle: the pure Umm al-Qura converter must match the JDK's official
 * java.time HijrahChronology for EVERY day across the supported range. This both validates
 * the algorithm and catches any single transcription error in the embedded month-length
 * table (a wrong bit shifts every subsequent date in that year).
 */
class UmmAlQuraJvmTest {
  @Test
  fun matchesJavaTimeForEveryDayInRange() {
    val hc = HijrahChronology.INSTANCE
    val start = UmmAlQura.toEpochDay(1300, 1, 1)
    val end = UmmAlQura.toEpochDay(1599, 12, 1) // stay safely inside the 1300..1600 AH window
    var epoch = start
    var days = 0
    while (epoch <= end) {
      val ld = LocalDate.fromEpochDays(epoch)
      val mine = UmmAlQura.fromEpochDay(epoch, ld.dayOfWeek.isoDayNumber)
      val jt = hc.dateEpochDay(epoch.toLong())
      val tag = "epoch $epoch ($ld)"
      assertEquals(jt.get(ChronoField.YEAR_OF_ERA), mine.year, "year @ $tag")
      assertEquals(jt.get(ChronoField.MONTH_OF_YEAR), mine.month, "month @ $tag")
      assertEquals(jt.get(ChronoField.DAY_OF_MONTH), mine.day, "day @ $tag")
      epoch++
      days++
    }
    println("UmmAlQura matched java.time HijrahChronology on $days days (1300-1599 AH)")
  }
}
