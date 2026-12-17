package prayertimes

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The JS-exported Hijri conversion, the "expected" rule and the calculated month start, against the
 * shared sample `hijri-month-start-samples.json` read by path through node's fs. The file is read
 * line by line: each row sits on its own line. A browser has no file system, so the browser run
 * skips it; the node run covers the exports.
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
    if (js("typeof process === 'undefined' || !process.versions || !process.versions.node") as Boolean) return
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

  private fun rows(): List<Row> = sampleLines().filter { it.startsWith("{\"case\":") }.map { raw ->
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

  private fun sampleLines(): List<String> {
    val nodeRequire = js("eval('require')")
    val fs = nodeRequire("fs")
    val path = nodeRequire("path")
    var dir: String = js("process.cwd()") as String
    while (true) {
      val candidate = path.join(dir, "src", "commonTest", "resources", "hijri-month-start-samples.json") as String
      if (fs.existsSync(candidate) as Boolean) {
        return (fs.readFileSync(candidate, "utf8") as String).lines().map(String::trim)
      }
      val parent = path.dirname(dir) as String
      check(parent != dir) { "hijri-month-start-samples.json not found above the working directory" }
      dir = parent
    }
  }

  private companion object {
    val START = Regex("""\{"year":(\d+),"month":(\d+),"gregorian":"([\d-]+)"\}""")
    val ROW = Regex(
      """\{"case":"\w+","gregorian":"([\d-]+)","shift":(-?\d+),(?:"today":"([\d-]+)",)?"monthStarts":\[(.*?)\],(?:"announcedMonths":\[([\d,]*)\],)?""" +
        """"superseded":\[.*?\],"hijri":\{"year":(\d+),"month":(\d+),"day":(\d+)\},"confirmed":(true|false),"expected":(true|false)\}""",
    )
  }
}
