package prayertimes

import kotlinx.datetime.LocalDate
import prayertimes.hijri.HijriCorrection
import prayertimes.hijri.HijriMonthStart
import prayertimes.hijri.correctedHijriDate
import prayertimes.hijri.hijriCorrection
import prayertimes.hijri.hijriCorrectionHolds
import prayertimes.hijri.hijriCorrectionToKeep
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
        HijriCorrection(row.authority, it.year, it.month, row.shift, it.firstDay, it.published, row.madeOn)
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
  fun everyKeepRowGivesTheCorrectionToKeep() {
    val rows = hijriCorrectionKeepRows()
    println("hijri correction keep rows: ${rows.size}")
    assertTrue(rows.isNotEmpty(), "the sample has keep rows")
    rows.forEach { row ->
      val keeps = hijriCorrectionToKeep(row.kept, row.olderShift, row.today, row.monthStarts, row.followed)
      assertEquals(row.keeps, keeps, "${row.case}: ${row.why}")
    }
  }

  @Test
  fun onEveryDayOfTwoYearsTheChoiceShowsTheDayThePersonMeans() {
    for (starts in listOf(emptyList(), sparseStarts)) {
      for (offset in 0 until TWO_YEARS) {
        val today = firstWalkedDay.plusDays(offset)
        val plain = hijriDate(today, starts)
        val length = (0..30).map { hijriDate(today.plusDays(it), starts) }.last { it.month == plain.month }.day
        val is29thOf30 = plain.day == 29 && length == 30
        val is29thOf29 = plain.day == 29 && length == 29
        fun shown(shift: Int) = hijriCorrection(today, starts, "authority-a", shift).let { correction ->
          (0..2).map { correctedHijriDate(today.plusDays(it), starts, correction).day }
        }

        val plus = shown(+1)
        when {
          is29thOf30 -> assertEquals(listOf(30, 1, 2), plus, "+1 on $today, the 29th of 30")
          plain.day == length -> assertEquals(1, plus.first(), "+1 on $today, a last day")
          else -> assertEquals(plain.day + 1, plus.first(), "+1 on $today")
        }
        val minus = shown(-1)
        when {
          is29thOf29 -> assertEquals(listOf(29, 30, 1), minus, "-1 on $today, the 29th of 29")
          plain.day == 1 -> assertEquals(listOf(30, 1, 2), minus, "-1 on $today, a first day")
          else -> assertEquals(plain.day - 1, minus.first(), "-1 on $today")
        }
      }
    }
  }

  @Test
  fun onlyTheCorrectedMonthAndTheEndOfTheMonthBeforeItChange() {
    forEveryCorrectionOfTwoYears { starts, correction, monthBefore ->
      for (offset in -35..35) {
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
      val shown = (-35..35).map { correctedHijriDate(correction.firstDay.plusDays(it), starts, correction) }
      for (month in listOf(monthBefore, correction.year to correction.month)) {
        val days = shown.filter { (it.year to it.month) == month }.map { it.day }
        assertEquals((1..27).toList(), days.filter { it <= 27 }, "$correction: days 1 to 27 of $month, once each")
        assertTrue(days.last() in 29..30, "$correction: $month ends on ${days.last()}")
      }
      val counted = shown.map { (it.year * 12 + it.month) * 100 + it.day }
      assertEquals(counted.sorted(), counted, "$correction: the dates never go back")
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
    var made = 0
    for (starts in listOf(emptyList(), sparseStarts)) {
      for (offset in 0 until TWO_YEARS step DAYS_APART) {
        for (shift in listOf(-1, 1)) {
          val today = firstWalkedDay.plusDays(offset)
          val correction = assertNotNull(hijriCorrection(today, starts, "authority-a", shift))
          val before = hijriDate(correction.firstDay.plusDays(-1), starts)
          check(starts, correction, before.year to before.month)
          made++
        }
      }
    }
    assertEquals(2 * 2 * TWO_YEARS / DAYS_APART, made)
  }

  private fun LocalDate.plusDays(days: Int) = LocalDate.fromEpochDays(toEpochDays() + days)

  private companion object {
    /** Every day of the Hijri years 1447 and 1448. */
    const val TWO_YEARS = 710

    /** Every fifth day still meets each day of the month within two years; every day takes a slow CI machine past the test limit. */
    const val DAYS_APART = 5
    val firstWalkedDay = LocalDate(2025, 6, 26)
    val sparseStarts = listOf(
      HijriMonthStart(1447, 9, LocalDate(2026, 2, 19)),
      HijriMonthStart(1447, 10, LocalDate(2026, 3, 20)),
      HijriMonthStart(1447, 12, LocalDate(2026, 5, 18)),
    )
  }
}
