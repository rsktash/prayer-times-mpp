package prayertimes

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import prayertimes.hijri.HijriCorrection
import prayertimes.hijri.HijriMonthStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The JS-exported Hijri conversion, the "expected" rule and the calculated month start, against the
 * shared sample `hijri-month-start-samples.json`. It is read line by line: each row sits on its own
 * line.
 */
class HijriConversionJsTest {
  private class Row(
    val line: String,
    val gregorian: String,
    val shift: Int,
    val today: String?,
    val monthStarts: List<HijriMonthStartJs>,
    val announcedMonths: Array<Int>,
    val year: Int,
    val month: Int,
    val day: Int,
    val confirmed: Boolean,
    val expected: Boolean,
  )

  @Test
  fun everySampleRowGivesItsHijriDateConfirmedAndExpectedThroughTheExports() {
    val rows = rows()
    println("hijri sample rows through the exports: ${rows.size}")
    assertTrue(rows.isNotEmpty(), "the sample has rows")
    val failures = rows.mapNotNull { row ->
      val starts = row.monthStarts.toTypedArray()
      val h = convert(row.gregorian, starts, row.shift)
      val today = row.today?.let { convert(it, starts, row.shift) } ?: h
      val got = listOf(h.year, h.month, h.day, h.confirmed, isHijriDateExpected(h, today, row.announcedMonths))
      val want = listOf(row.year, row.month, row.day, row.confirmed, row.expected)
      if (got != want) "${row.line}: got $got, want $want" else null
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun everyCorrectionRowMakesItsCorrectionAndGivesItsAnswerThroughTheExports() {
    val rows = hijriCorrectionRows()
    println("hijri correction rows through the exports: ${rows.size}")
    assertTrue(rows.isNotEmpty(), "the sample has correction rows")
    val failures = rows.mapNotNull { row ->
      val starts = row.startsThen.toJs()
      val made = hijriCorrection(
        row.madeOn.year, row.madeOn.month.ordinal + 1, row.madeOn.day, row.monthStarts.toJs(), row.authority, row.shift,
      )
      // Built again from its fields, as a page does with a kept one.
      val kept = made?.let {
        HijriCorrectionJs(it.authorityId, it.year, it.month, it.shift, it.firstDay, it.published, it.madeOn)
      }
      val holds = kept != null && row.today.let {
        hijriCorrectionHolds(kept, it.year, it.month.ordinal + 1, it.day, starts, row.followed)
      }
      val counted = kept.takeIf { holds }
      val date = corrected(row.day, starts, counted)
      val expected = isHijriDateExpected(date, corrected(row.today, starts, counted), row.announcedMonths.toTypedArray())
      val got = listOf(
        kept?.let { HijriCorrectionRow.CorrectedMonth(it.year, it.month, LocalDate.parse(it.firstDay), it.published) },
        holds,
        HijriCorrectionRow.Answer(date.year, date.month, date.day, date.holiday, date.confirmed, expected),
      )
      val want = listOf(row.correction, row.holds, row.answer)
      if (got != want) "${row.case} ${row.day}: got $got, want $want. ${row.why}" else null
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun everyKeepRowGivesTheCorrectionToKeepThroughTheExports() {
    val rows = hijriCorrectionKeepRows()
    assertTrue(rows.isNotEmpty(), "the sample has keep rows")
    rows.forEach { row ->
      val keeps = hijriCorrectionToKeep(
        row.kept?.toJs(), row.olderShift, row.today.year, row.today.month.ordinal + 1, row.today.day,
        row.monthStarts?.toJs(), row.followed,
      )
      assertEquals(row.keeps?.toJs()?.fields(), keeps?.fields(), "${row.case}: ${row.why}")
    }
  }

  @Test
  fun theCalculatedMonthStartIsDayOneOfThatMonthAndTheDayBeforeEndsTheMonthBefore() {
    var months = 0
    for (year in 1437..1450) {
      for (month in 1..12) {
        val start = calculatedHijriMonthStart(year, month)
        val first = calculated(start)
        assertEquals(listOf(year, month, 1), listOf(first.year, first.month, first.day), "$year/$month starts on $start")
        val before = calculated(shiftIso(start, -1))
        val (beforeYear, beforeMonth) = if (month == 1) (year - 1) to 12 else year to (month - 1)
        assertEquals(listOf(beforeYear, beforeMonth), listOf(before.year, before.month), "the day before $start")
        val beforeStart = calculatedHijriMonthStart(beforeYear, beforeMonth)
        assertEquals(shiftIso(beforeStart, before.day - 1), shiftIso(start, -1), "day ${before.day} of $beforeYear/$beforeMonth is the day before $start")
        assertTrue(before.day in 29..30, "the day before $start is the last day of $beforeYear/$beforeMonth, got ${before.day}")
        months++
      }
    }
    println("calculated month starts checked: $months")
    assertEquals(168, months)
  }

  @Test
  fun theConversionCarriesTheWeekdayAndTheHolidayOfGregorianToHijri() {
    val plain = gregorianToHijri(2026, 3, 20)
    val converted = hijriDate(2026, 3, 20, emptyArray(), 0)
    assertEquals(plain.dayOfWeek, converted.dayOfWeek)
    assertEquals(plain.holiday, converted.holiday)
    assertEquals(plain.year, converted.year)
  }

  private fun corrected(day: LocalDate, starts: Array<HijriMonthStartJs>, correction: HijriCorrectionJs?): HijriDateJs =
    correctedHijriDate(day.year, day.month.ordinal + 1, day.day, starts, correction)

  private fun HijriCorrection.toJs() =
    HijriCorrectionJs(authorityId, year, month, shift, firstDay.toString(), published, madeOn.toString())

  private fun HijriCorrectionJs.fields() = listOf(authorityId, year, month, shift, firstDay, published, madeOn)

  private fun List<HijriMonthStart>.toJs(): Array<HijriMonthStartJs> =
    map { HijriMonthStartJs(it.year, it.month, it.gregorian.toString()) }.toTypedArray()

  private fun convert(iso: String, starts: Array<HijriMonthStartJs>, shift: Int): HijriDateJs {
    val (y, m, d) = iso.split('-').map(String::toInt)
    return hijriDate(y, m, d, starts, shift)
  }

  private fun calculated(iso: String): HijriDateJs {
    val (y, m, d) = iso.split('-').map(String::toInt)
    return gregorianToHijri(y, m, d)
  }

  private fun shiftIso(iso: String, days: Int): String {
    val (y, m, d) = iso.split('-').map(String::toInt)
    return LocalDate(y, m, d).plus(days, DateTimeUnit.DAY).toString()
  }

  private fun rows(): List<Row> = HIJRI_SAMPLE_LINES.filter { it.startsWith("{\"case\":") }.map { raw ->
    val line = raw.removeSuffix(",")
    val m = checkNotNull(ROW.matchEntire(line)) { "unreadable row: $line" }.groupValues
    Row(
      line = line,
      gregorian = m[1],
      shift = m[2].toInt(),
      today = m[3].takeIf { it.isNotEmpty() },
      monthStarts = START.findAll(m[4]).map { s ->
        HijriMonthStartJs(s.groupValues[1].toInt(), s.groupValues[2].toInt(), s.groupValues[3])
      }.toList(),
      announcedMonths = m[5].split(',').filter { it.isNotEmpty() }.map(String::toInt).toTypedArray(),
      year = m[6].toInt(),
      month = m[7].toInt(),
      day = m[8].toInt(),
      confirmed = m[9].toBooleanStrict(),
      expected = m[10].toBooleanStrict(),
    )
  }

  private companion object {
    val START = Regex("""\{"year":(\d+),"month":(\d+),"gregorian":"([\d-]+)"\}""")
    val ROW = Regex(
      """\{"case":"\w+","gregorian":"([\d-]+)","shift":(-?\d+),(?:"today":"([\d-]+)",)?"monthStarts":\[(.*?)\],(?:"announcedMonths":\[([\d,]*)\],)?""" +
        """"superseded":\[.*?\],"hijri":\{"year":(\d+),"month":(\d+),"day":(\d+)\},"confirmed":(true|false),"expected":(true|false)\}""",
    )
  }
}
