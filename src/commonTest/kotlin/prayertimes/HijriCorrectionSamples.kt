package prayertimes

import kotlinx.datetime.LocalDate
import prayertimes.hijri.HijriCorrection
import prayertimes.hijri.HijriMonthStart

/** One row of the "corrections" part of hijri-month-start-samples.json; the file explains each field. */
internal class HijriCorrectionRow(
  val case: String,
  val madeOn: LocalDate,
  val shift: Int,
  val authority: String?,
  val monthStarts: List<HijriMonthStart>,
  val correction: CorrectedMonth?,
  val today: LocalDate,
  val followed: String?,
  val startsThen: List<HijriMonthStart>,
  val announcedMonths: List<Int>,
  val holds: Boolean,
  val day: LocalDate,
  val answer: Answer,
  val why: String,
) {
  data class CorrectedMonth(val year: Int, val month: Int, val firstDay: LocalDate, val published: Boolean)

  data class Answer(
    val year: Int,
    val month: Int,
    val day: Int,
    val holiday: String?,
    val confirmed: Boolean,
    val expected: Boolean,
  )
}

internal fun hijriCorrectionRows(): List<HijriCorrectionRow> =
  HIJRI_SAMPLE_LINES.filter { it.startsWith("{\"correctionCase\":") }.map { raw ->
    val line = raw.removeSuffix(",")
    val v = checkNotNull(ROW.matchEntire(line)) { "unreadable row: $line" }.groupValues
    HijriCorrectionRow(
      case = v[1],
      madeOn = LocalDate.parse(v[2]),
      shift = v[3].toInt(),
      authority = v[4].textOrNull(),
      monthStarts = v[5].monthStarts(),
      correction = CORRECTION.matchEntire(v[6])?.groupValues?.let {
        HijriCorrectionRow.CorrectedMonth(it[1].toInt(), it[2].toInt(), LocalDate.parse(it[3]), it[4].toBooleanStrict())
      },
      today = LocalDate.parse(v[7]),
      followed = v[8].textOrNull(),
      startsThen = v[9].monthStarts(),
      announcedMonths = v[10].split(',').filter { it.isNotEmpty() }.map(String::toInt),
      holds = v[11].toBooleanStrict(),
      day = LocalDate.parse(v[12]),
      answer = HijriCorrectionRow.Answer(
        year = v[13].toInt(),
        month = v[14].toInt(),
        day = v[15].toInt(),
        holiday = v[16].textOrNull(),
        confirmed = v[17].toBooleanStrict(),
        expected = v[18].toBooleanStrict(),
      ),
      why = v[19],
    )
  }

/** One row of the "correctionsToKeep" part. */
internal class HijriCorrectionKeepRow(
  val case: String,
  val kept: HijriCorrection?,
  val olderShift: Int,
  val today: LocalDate,
  /** Null while the table of authorities is not loaded. */
  val monthStarts: List<HijriMonthStart>?,
  val followed: String?,
  val keeps: HijriCorrection?,
  val why: String,
)

internal fun hijriCorrectionKeepRows(): List<HijriCorrectionKeepRow> =
  HIJRI_SAMPLE_LINES.filter { it.startsWith("{\"keepCase\":") }.map { raw ->
    val line = raw.removeSuffix(",")
    val v = checkNotNull(KEEP_ROW.matchEntire(line)) { "unreadable row: $line" }.groupValues
    HijriCorrectionKeepRow(
      case = v[1],
      kept = v[2].keptCorrection(),
      olderShift = v[3].toInt(),
      today = LocalDate.parse(v[4]),
      monthStarts = v[5].takeIf { it != "null" }?.monthStarts(),
      followed = v[6].textOrNull(),
      keeps = v[7].keptCorrection(),
      why = v[8],
    )
  }

/** The kinds of case the "corrections" part lists. */
internal fun hijriCorrectionCases(): List<String> =
  HIJRI_SAMPLE_LINES.drop(HIJRI_SAMPLE_LINES.lastIndexOf("\"cases\": {") + 1)
    .takeWhile { !it.startsWith("}") }
    .map { it.substringAfter('"').substringBefore('"') }

private fun String.textOrNull(): String? = takeIf { it != "null" }?.trim('"')

private fun String.monthStarts(): List<HijriMonthStart> = START.findAll(this).map {
  HijriMonthStart(it.groupValues[1].toInt(), it.groupValues[2].toInt(), LocalDate.parse(it.groupValues[3]))
}.toList()

private fun String.keptCorrection(): HijriCorrection? {
  if (this == "null") return null
  val v = checkNotNull(KEPT.matchEntire(this)) { "unreadable correction: $this" }.groupValues
  return HijriCorrection(
    authorityId = v[1].textOrNull(),
    year = v[2].toInt(),
    month = v[3].toInt(),
    firstDay = LocalDate.parse(v[4]),
    published = v[5].toBooleanStrict(),
    shift = v[6].toInt(),
    madeOn = LocalDate.parse(v[7]),
  )
}

private val START = Regex("""\{"year":(\d+),"month":(\d+),"gregorian":"([\d-]+)"\}""")
private val CORRECTION = Regex("""\{"year":(\d+),"month":(\d+),"firstDay":"([\d-]+)","published":(true|false)\}""")
private val KEPT = Regex(
  """\{"authority":(null|"[^"]+"),"year":(\d+),"month":(\d+),"firstDay":"([\d-]+)","published":(true|false),""" +
    """"shift":(-?\d+),"madeOn":"([\d-]+)"\}""",
)
private val KEEP_ROW = Regex(
  """\{"keepCase":"(\w+)","kept":(null|\{[^}]*\}),"olderShift":(-?\d+),"today":"([\d-]+)",""" +
    """"monthStarts":(null|\[.*?\]),"followed":(null|"[^"]+"),"keeps":(null|\{[^}]*\}),"why":"(.+)"\}""",
)
private val ROW = Regex(
  """\{"correctionCase":"(\w+)","madeOn":"([\d-]+)","shift":(-?\d+),"authority":(null|"[^"]+"),"monthStarts":\[(.*?)\],""" +
    """"correction":(null|\{[^}]*\}),"today":"([\d-]+)","followed":(null|"[^"]+"),"startsThen":\[(.*?)\],""" +
    """"announcedMonths":\[([\d,]*)\],"holds":(true|false),"day":"([\d-]+)",""" +
    """"hijri":\{"year":(\d+),"month":(\d+),"day":(\d+)\},"holiday":(null|"\w+"),""" +
    """"confirmed":(true|false),"expected":(true|false),"why":"(.+)"\}""",
)
