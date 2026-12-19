package prayertimes.hijri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * Months laid out beyond the day's calculated month and the announced ones. Every clamp starts at
 * an announcement inside the window, and a start moves only by days, so the day's month and the
 * one after it are always laid out.
 */
private const val WINDOW_MARGIN = 2

/**
 * The Hijri date of the civil day [gregorian] under an authority's announced [monthStarts] and the
 * person's own [shift] (days, normally -1, 0 or +1).
 *
 * Month starts are Umm al-Qura's, each announced month's day 1 replaced by the announced one. An
 * unannounced month keeps its calculated day 1 unless the month before it would get fewer than 29
 * or more than 30 days; then it moves just enough to keep that month 29 or 30 days, and the next
 * month is checked the same way. Before an announced month the clamp runs backward: when the month
 * before it would be 28 or 31 days, that earlier month's day 1 moves, and the check repeats on the
 * month before that. Announced starts never move, so two announcements too close or too far apart
 * leave a month between them outside 29..30.
 *
 * The date is counted from these month starts for `gregorian + shift`, exactly as [HijriCalendar]
 * applies its adjustment; the weekday stays that of [gregorian]. With no month starts the result
 * equals `HijriCalendar(gregorian, adjustment = shift)`. [HijriDate.confirmed] is true when the
 * result's month began on an announced start.
 *
 * [monthStarts] holds at most one start per Hijri month.
 */
fun hijriDate(gregorian: LocalDate, monthStarts: List<HijriMonthStart>, shift: Int = 0): HijriDate {
  val dayOfWeek = gregorian.dayOfWeek.isoDayNumber
  val epochDay = gregorian.toEpochDays().toInt() + shift
  if (monthStarts.isEmpty()) return UmmAlQura.fromEpochDay(epochDay, dayOfWeek)

  val calculated = calculatedMonthOf(epochDay)
  val months = layOutHijriMonths(monthStarts, calculated..calculated)
  val month = months.monthOf(epochDay)
  return months.dateOf(month, epochDay, day = epochDay - months.startOf(month) + 1, dayOfWeek = dayOfWeek)
}

/** Umm al-Qura's month of [epochDay], as a [UmmAlQura.monthIndex]. */
internal fun calculatedMonthOf(epochDay: Int): Int =
  UmmAlQura.fromEpochDay(epochDay, isoDayOfWeek = 1).let { UmmAlQura.monthIndex(it.year, it.month) }

/**
 * Consecutive Hijri months, from the one of index [first] (see [UmmAlQura.monthIndex]), with the
 * epoch day each begins on; the last of [starts] only ends the month before it.
 */
internal class HijriMonthLayout(
  private val first: Int,
  private val starts: IntArray,
  private val announced: Set<Int>,
) {
  fun startOf(month: Int): Int = starts[month - first]

  fun isAnnounced(month: Int): Boolean = month in announced

  fun monthOf(epochDay: Int): Int {
    val i = (0 until starts.size - 1).lastOrNull { starts[it] <= epochDay }
    check(i != null && epochDay < starts[i + 1]) { "Day $epochDay falls outside the laid-out months" }
    return first + i
  }

  /** [epochDay]'s date in its [month], under the number [day]. */
  fun dateOf(month: Int, epochDay: Int, day: Int, dayOfWeek: Int) = HijriDate(
    year = UmmAlQura.MIN_YEAR + month / 12,
    month = month % 12 + 1,
    day = day,
    dayOfWeek = dayOfWeek,
    confirmed = isAnnounced(month),
    lastOfMonth = epochDay + 1 == startOf(month + 1),
  )

  /** The same months with [month] beginning on [epochDay]; no other month moves. */
  fun withStart(month: Int, epochDay: Int) =
    HijriMonthLayout(first, starts.copyOf().also { it[month - first] = epochDay }, announced)
}

/**
 * The months of [hijriDate]'s calendar from before [months] (calculated month indexes) to after
 * them, the announced ones included.
 */
internal fun layOutHijriMonths(monthStarts: List<HijriMonthStart>, months: IntRange): HijriMonthLayout {
  val announced = monthStarts.associate { UmmAlQura.monthIndex(it.year, it.month) to it.gregorian.toEpochDays().toInt() }
  require(announced.size == monthStarts.size) { "At most one announced start per Hijri month: $monthStarts" }

  val first = maxOf(0, minOf(months.first, announced.keys.minOrNull() ?: months.first) - WINDOW_MARGIN)
  val last = minOf(UmmAlQura.MONTH_COUNT, maxOf(months.last, announced.keys.maxOrNull() ?: months.last) + WINDOW_MARGIN)
  val starts = IntArray(last - first + 1) { i -> announced[first + i] ?: UmmAlQura.monthStartEpochDay(first + i) }

  for (i in 1 until starts.size) {
    if (first + i !in announced) starts[i] = starts[i].coerceIn(starts[i - 1] + 29, starts[i - 1] + 30)
  }
  for (i in starts.size - 2 downTo 0) {
    if (first + i !in announced) starts[i] = starts[i].coerceIn(starts[i + 1] - 30, starts[i + 1] - 29)
  }
  return HijriMonthLayout(first, starts, announced.keys)
}

/**
 * Whether [date], a result of [hijriDate] or [correctedHijriDate], is only expected: the followed authority announces its
 * Hijri month ([announcedMonths], 1..12), the month's start is not yet published (the date is not
 * [HijriDate.confirmed]) and the month has not ended before [today], the asker's own date.
 * A month that has ended without a published start is a gap in the history, shown as calculated.
 * With no announced months it is always false.
 */
fun isHijriDateExpected(date: HijriDate, today: HijriDate, announcedMonths: Collection<Int>): Boolean =
  date.month in announcedMonths && !date.confirmed &&
    date.year * 12 + date.month >= today.year * 12 + today.month
