package prayertimes

import kotlinx.datetime.LocalDate
import prayertimes.hijri.HijriCorrection
import prayertimes.hijri.HijriMonthStart
import prayertimes.hijri.correctedHijriDate
import prayertimes.hijri.hijriCorrection
import prayertimes.hijri.hijriCorrectionHolds
import prayertimes.hijri.hijriDate
import prayertimes.hijri.isHijriDateExpected
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The one-day correction of one Hijri month, on every target. */
class HijriCorrectionTest {
  @Test
  fun everyRowMakesItsCorrectionAndGivesItsAnswer() {
    val rows = hijriCorrectionRows()
    println("hijri correction sample rows: ${rows.size}")
    assertTrue(rows.isNotEmpty(), "the sample has correction rows")
    val failures = rows.mapNotNull { row ->
      val made = hijriCorrection(row.madeOn, row.monthStarts, row.authority, row.shift)
      val wantMade = row.correction?.let {
        HijriCorrection(row.authority, it.year, it.month, row.shift, it.firstDay, it.published)
      }
      val holds = made != null && hijriCorrectionHolds(made, row.today, row.startsThen, row.followed)
      val counted = made.takeIf { holds }
      val date = correctedHijriDate(row.day, row.startsThen, counted)
      val today = correctedHijriDate(row.today, row.startsThen, counted)
      val answer = HijriCorrectionRow.Answer(
        date.year, date.month, date.day, date.getHoliday()?.name, date.confirmed,
        isHijriDateExpected(date, today, row.announcedMonths),
      )
      val got = listOf(made, holds, answer)
      val want = listOf(wantMade, row.holds, row.answer)
      if (got != want) "${row.case} ${row.day}: got $got, want $want. ${row.why}" else null
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun everyListedCaseHasARowAndEveryRowsCaseIsListed() {
    assertEquals(hijriCorrectionCases().toSet(), hijriCorrectionRows().map { it.case }.toSet())
  }

  @Test
  fun onlyTheCorrectedMonthAndTheEndOfTheMonthBeforeItChange() {
    forEveryCorrectionOfTwoYears { starts, correction, monthBefore ->
      for (offset in -70..70) {
        val day = correction.firstDay.plusDays(offset)
        val plain = hijriDate(day, starts)
        val corrected = correctedHijriDate(day, starts, correction)
        val ofCorrectedMonth = plain.year == correction.year && plain.month == correction.month
        val endOfMonthBefore = (plain.year to plain.month) == monthBefore && plain.day >= 28
        if (!ofCorrectedMonth && !endOfMonthBefore) assertEquals(plain, corrected, "$correction on $day")
        assertEquals(plain.dayOfWeek, corrected.dayOfWeek, "$correction on $day keeps the civil weekday")
      }
    }
  }

  @Test
  fun theCorrectedMonthAndTheMonthBeforeItAreNumberedFromOneTo29Or30() {
    forEveryCorrectionOfTwoYears { starts, correction, monthBefore ->
      val shown = (-70..70).map { correctedHijriDate(correction.firstDay.plusDays(it), starts, correction) }
      for (month in listOf(monthBefore, correction.year to correction.month)) {
        val days = shown.filter { (it.year to it.month) == month }.map { it.day }
        assertEquals((1..27).toList(), days.filter { it <= 27 }, "$correction: days 1 to 27 of $month, once each")
        assertTrue(days.last() in 29..30, "$correction: $month ends on ${days.last()}")
        assertEquals(days.sorted(), days, "$correction: $month never counts back")
      }
    }
  }

  @Test
  fun aCorrectionHandedOverAfterItsFirstDayWasReplacedChangesNothing() {
    val madeOn = LocalDate(2026, 3, 20)
    val correction = assertNotNull(hijriCorrection(madeOn, emptyList(), "authority-a", -1))
    val official = listOf(HijriMonthStart(1447, 10, LocalDate(2026, 3, 21)))
    val shown = correctedHijriDate(LocalDate(2026, 3, 22), official, correction)
    assertEquals(listOf(1447, 10, 2), listOf(shown.year, shown.month, shown.day))
  }

  private fun forEveryCorrectionOfTwoYears(
    check: (starts: List<HijriMonthStart>, correction: HijriCorrection, monthBefore: Pair<Int, Int>) -> Unit,
  ) {
    val sparse = listOf(
      HijriMonthStart(1447, 9, LocalDate(2026, 2, 19)),
      HijriMonthStart(1447, 10, LocalDate(2026, 3, 20)),
      HijriMonthStart(1447, 12, LocalDate(2026, 5, 18)),
    )
    var made = 0
    for (starts in listOf(emptyList(), sparse)) {
      for (offset in 0 until 709 step 5) {
        for (shift in listOf(-1, 1)) {
          val today = LocalDate(2025, 6, 26).plusDays(offset)
          val correction = assertNotNull(hijriCorrection(today, starts, "authority-a", shift))
          val before = hijriDate(correction.firstDay.plusDays(-1), starts)
          check(starts, correction, before.year to before.month)
          made++
        }
      }
    }
    assertEquals(568, made)
  }

  private fun LocalDate.plusDays(days: Int) = LocalDate.fromEpochDays(toEpochDays() + days)
}
