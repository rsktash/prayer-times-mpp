package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import prayertimes.hijri.HijriCalendar
import prayertimes.hijri.HijriMonthStart
import prayertimes.hijri.hijriDate
import prayertimes.hijri.isHijriDateExpected
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The shared conversion sample `hijri-month-start-samples.json`: its expectations were derived
 * without the library (see its header). The file is read line by line: each row and each case
 * kind of the header sits on its own line.
 */
class HijriMonthStartSamplesTest {
  private class Row(
    val line: String,
    val case: String,
    val gregorian: LocalDate,
    val shift: Int,
    val today: LocalDate?,
    val monthStarts: List<HijriMonthStart>,
    val announcedMonths: List<Int>,
    val year: Int,
    val month: Int,
    val day: Int,
    val confirmed: Boolean,
    val expected: Boolean,
  )

  @Test
  fun everyRowGivesItsHijriDateAndConfirmed() {
    val rows = rows()
    println("hijri month start sample rows: ${rows.size}")
    val failures = rows.mapNotNull { row ->
      val h = hijriDate(row.gregorian, row.monthStarts, row.shift)
      val today = row.today?.let { hijriDate(it, row.monthStarts, row.shift) } ?: h
      val got = listOf(h.year, h.month, h.day, h.confirmed, isHijriDateExpected(h, today, row.announcedMonths))
      val want = listOf(row.year, row.month, row.day, row.confirmed, row.expected)
      if (got != want) "${row.case} ${row.gregorian} shift ${row.shift}: got $got, want $want" else null
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    rows.forEach { row ->
      assertEquals(java.time.LocalDate.parse(row.gregorian.toString()).dayOfWeek.value,
        hijriDate(row.gregorian, row.monthStarts, row.shift).dayOfWeek, "${row.line} keeps the civil weekday")
    }
  }

  @Test
  fun everyCaseKindTheHeaderListsHasARow() {
    val kinds = headerCaseKinds()
    val rows = rows()
    println("case kinds in the header: ${kinds.size}")
    assertTrue(kinds.isNotEmpty(), "the header lists case kinds")
    val missing = kinds.filter { kind -> rows.none { it.case == kind } }
    assertTrue(missing.isEmpty(), "case kinds without a row: $missing")
    val unknown = rows.map { it.case }.toSet() - kinds.toSet()
    assertTrue(unknown.isEmpty(), "rows of kinds the header does not list: $unknown")
  }

  @Test
  fun everyMonthAroundEachStartListIs29Or30Days() {
    var measured = 0
    val bad = mutableListOf<String>()
    rows().map { it.monthStarts }.filter { it.isNotEmpty() }.distinct().forEach { starts ->
      val first = starts.minOf { it.gregorian.toEpochDays() } - 400
      val last = starts.maxOf { it.gregorian.toEpochDays() } + 400
      var current: Pair<Int, Int>? = null
      var length = 0
      var complete = false
      for (epochDay in first..last) {
        val h = hijriDate(LocalDate.fromEpochDays(epochDay), starts, 0)
        val month = h.year to h.month
        if (month == current) {
          length++
          continue
        }
        if (complete) {
          measured++
          if (length !in 29..30) bad += "$starts: ${current!!.first}/${current.second} is $length days"
        }
        complete = current != null
        current = month
        length = 1
      }
    }
    println("hijri months measured around the sample's start lists: $measured")
    assertTrue(measured > 0, "months were measured")
    assertTrue(bad.isEmpty(), bad.joinToString("\n"))
  }

  @Test
  fun everyWalkedDayIsExpectedExactlyInAnAnnouncedMonthWithNoPublishedStartThatHasNotEnded() {
    var walked = 0
    val bad = mutableListOf<String>()
    rows().map { Triple(it.monthStarts, it.announcedMonths, it.today) }.distinct().forEach { (starts, announced, askedOn) ->
      val published = starts.map { it.year to it.month }.toSet()
      val anchor = LocalDate(2026, 2, 17).toEpochDays()
      val first = (starts.minOfOrNull { it.gregorian.toEpochDays() } ?: anchor) - 400
      val last = (starts.maxOfOrNull { it.gregorian.toEpochDays() } ?: anchor) + 400
      val lastDayOfMonth = mutableMapOf<Pair<Int, Int>, Long>()
      for (epochDay in first..last) {
        val h = hijriDate(LocalDate.fromEpochDays(epochDay), starts, 0)
        lastDayOfMonth[h.year to h.month] = epochDay
      }
      for (epochDay in first..last) {
        val day = LocalDate.fromEpochDays(epochDay)
        val h = hijriDate(day, starts, 0)
        val todayDay = askedOn ?: day
        val today = hijriDate(todayDay, starts, 0)
        val ended = lastDayOfMonth.getValue(h.year to h.month) < todayDay.toEpochDays()
        val want = h.month in announced && (h.year to h.month) !in published && !ended
        val got = isHijriDateExpected(h, today, announced)
        if (got != want) bad += "$starts $announced today $todayDay $day: expected should be $want"
        if (announced.isEmpty() && got) bad += "$starts $day is expected with no announced months"
        walked++
      }
    }
    println("days walked for the expected rule: $walked")
    assertTrue(walked > 0, "days were walked")
    assertTrue(bad.isEmpty(), bad.take(20).joinToString("\n"))
  }

  @Test
  fun withNoStartsEveryDayIsTodaysHijriCalendarDate() {
    var date = LocalDate(2016, 1, 1)
    val last = LocalDate(2030, 12, 31)
    var checked = 0
    while (date <= last) {
      for (shift in -1..1) {
        val expected = HijriCalendar(LocalDateTime(date, LocalTime(12, 0)), adjustment = shift).getHijriDate()
        val got = hijriDate(date, emptyList(), shift)
        assertEquals(expected, got, "$date shift $shift")
        assertEquals(false, got.confirmed, "$date shift $shift is not confirmed")
        checked++
      }
      date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
    }
    println("empty start list matched HijriCalendar on $checked day-shift pairs")
  }

  private fun lines(): List<String> =
    checkNotNull(javaClass.getResourceAsStream("/hijri-month-start-samples.json")) {
      "hijri-month-start-samples.json must be available on the test classpath"
    }.bufferedReader().use { it.readLines() }.map(String::trim)

  private fun headerCaseKinds(): List<String> {
    val lines = lines()
    val open = lines.indexOf("\"cases\": {")
    check(open >= 0) { "the header has a cases object" }
    return lines.drop(open + 1).takeWhile { !it.startsWith("}") }.map { line ->
      checkNotNull(CASE_KIND.find(line)) { "unreadable case kind line: $line" }.groupValues[1]
    }
  }

  private fun rows(): List<Row> = lines().filter { it.startsWith("{\"case\":") }.map { raw ->
    val line = raw.removeSuffix(",")
    val m = checkNotNull(ROW.matchEntire(line)) { "unreadable row: $line" }.groupValues
    Row(
      line = line,
      case = m[1],
      gregorian = LocalDate.parse(m[2]),
      shift = m[3].toInt(),
      today = m[4].takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
      monthStarts = START.findAll(m[5]).map { s ->
        HijriMonthStart(s.groupValues[1].toInt(), s.groupValues[2].toInt(), LocalDate.parse(s.groupValues[3]))
      }.toList(),
      announcedMonths = m[6].split(',').filter { it.isNotEmpty() }.map(String::toInt),
      year = m[7].toInt(),
      month = m[8].toInt(),
      day = m[9].toInt(),
      confirmed = m[10].toBooleanStrict(),
      expected = m[11].toBooleanStrict(),
    )
  }

  private companion object {
    val CASE_KIND = Regex("""^"(\w+)":""")
    val START = Regex("""\{"year":(\d+),"month":(\d+),"gregorian":"([\d-]+)"\}""")
    val ROW = Regex(
      """\{"case":"(\w+)","gregorian":"([\d-]+)","shift":(-?\d+),(?:"today":"([\d-]+)",)?"monthStarts":\[(.*?)\],(?:"announcedMonths":\[([\d,]*)\],)?""" +
        """"superseded":\[.*?\],"hijri":\{"year":(\d+),"month":(\d+),"day":(\d+)\},"confirmed":(true|false),"expected":(true|false)\}""",
    )
  }
}
