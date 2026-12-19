package prayertimes.hijri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * A person's one-day correction of one Hijri month of one authority: the month begins a day
 * earlier ([shift] +1) or a day later (-1) than [firstDay]. Every other month keeps its own first
 * day. [hijriCorrection] makes one, [hijriCorrectionHolds] says whether it still counts.
 */
data class HijriCorrection(
  /** The authority followed when it was made; null for the calculated calendar. */
  val authorityId: String?,
  val year: Int,
  val month: Int,
  /** -1 or +1. */
  val shift: Int,
  /** The month's first day as it stood without the correction. */
  val firstDay: LocalDate,
  /** Whether the authority had announced [firstDay]; false when it was calculated. */
  val published: Boolean,
  /** The civil day it was made on. */
  val madeOn: LocalDate,
) {
  init {
    require(shift == -1 || shift == 1) { "A correction is -1 or +1, not $shift" }
    require(year in UmmAlQura.MIN_YEAR..UmmAlQura.MAX_YEAR) {
      "Hijri year $year outside ${UmmAlQura.MIN_YEAR}..${UmmAlQura.MAX_YEAR}"
    }
    require(month in 1..12) { "Hijri month $month outside 1..12" }
  }

  internal val monthIndex: Int get() = UmmAlQura.monthIndex(year, month)

  /** Whether [months], without the correction, still begin this month as they did when it was made. */
  internal fun fits(months: HijriMonthLayout): Boolean =
    months.startOf(monthIndex) == firstDay.toEpochDays().toInt() && months.isAnnounced(monthIndex) == published
}

/**
 * The correction a person makes on the civil day [today] by choosing [shift] (-1, 0 or +1) under
 * the authority [authorityId] (null = calculated) with its announced [monthStarts]; null for 0.
 *
 * Its month is today's own, except at the end of a month, where the new moon is in question and the
 * next month is corrected:
 * - +1 on the last day: the next month has already begun today;
 * - +1 on the 29th of a 30-day month: the next month begins tomorrow, and today is shown as the 30th;
 * - -1 on the 29th of a 29-day month: the moon was not seen, so today stays the 29th, tomorrow is
 *   the 30th and the next month begins the day after.
 *
 * -1 on a month's first day corrects the month that begins today: it then begins tomorrow.
 *
 * A shift kept without a month by a version before 0.6.0 becomes a correction through this
 * function, with the day it is first read as [today].
 */
fun hijriCorrection(
  today: LocalDate,
  monthStarts: List<HijriMonthStart>,
  authorityId: String?,
  shift: Int,
): HijriCorrection? {
  if (shift == 0) return null
  val epochDay = today.toEpochDays().toInt()
  val calculated = calculatedMonthOf(epochDay)
  val months = layOutHijriMonths(monthStarts, calculated..calculated)
  val current = months.monthOf(epochDay)
  val is29th = epochDay - months.startOf(current) + 1 == 29
  val daysLeft = months.startOf(current + 1) - epochDay - 1
  val nextIsMeant = if (shift > 0) daysLeft == 0 || is29th && daysLeft == 1 else is29th && daysLeft == 0
  val month = if (nextIsMeant) current + 1 else current
  return HijriCorrection(
    authorityId = authorityId,
    year = UmmAlQura.MIN_YEAR + month / 12,
    month = month % 12 + 1,
    shift = shift,
    firstDay = LocalDate.fromEpochDays(months.startOf(month)),
    published = months.isAnnounced(month),
    madeOn = today,
  )
}

/**
 * The correction to keep in place of [kept], for a person who now follows [authorityId] (null =
 * calculated). Pass its announced [monthStarts] only once the table of authorities is loaded and
 * the followed authority is known from it, and null until then.
 *
 * - While [monthStarts] is null, [kept] stays: nothing is known yet.
 * - Another authority is followed, chosen or through another country: the correction is dropped, so
 *   it does not come back when the first authority is followed again.
 * - Nothing is kept: [olderShift], the -1 or +1 a version before 0.6.0 kept without a month (else 0),
 *   becomes a correction made on [today].
 *
 * A correction that no longer holds is not dropped for that; [hijriCorrectionHolds] answers it. Once
 * [monthStarts] is passed, store the result and delete the older shift, so that it is read once.
 */
fun hijriCorrectionToKeep(
  kept: HijriCorrection?,
  olderShift: Int,
  today: LocalDate,
  monthStarts: List<HijriMonthStart>?,
  authorityId: String?,
): HijriCorrection? = when {
  monthStarts == null -> kept
  kept == null -> hijriCorrection(today, monthStarts, authorityId, olderShift)
  else -> kept.takeIf { it.authorityId == authorityId }
}

/**
 * Whether [correction] still counts on the civil day [today] for a person who now follows
 * [authorityId] with its announced [monthStarts]. It has ended, and counts as 0, when:
 * - another authority is followed;
 * - its month is over;
 * - the month's first day is announced since, or is no longer the day it corrected.
 *
 * The answer depends on nothing but its arguments, so a correction of one authority counts again if
 * that authority is followed again within the month, unless [hijriCorrectionToKeep] dropped it.
 */
fun hijriCorrectionHolds(
  correction: HijriCorrection,
  today: LocalDate,
  monthStarts: List<HijriMonthStart>,
  authorityId: String?,
): Boolean {
  if (correction.authorityId != authorityId) return false
  val month = correction.monthIndex
  val months = layOutHijriMonths(monthStarts, month..month)
  return correction.fits(months) && today.toEpochDays().toInt() < months.startOf(month + 1)
}

/**
 * The Hijri date of the civil day [gregorian] under an authority's announced [monthStarts] and a
 * person's [correction]; pass the correction only while [hijriCorrectionHolds], else null. With
 * null the result is [hijriDate]'s, and so it is when the corrected month no longer begins on the
 * day that was corrected.
 *
 * Only the corrected month's first day moves, so the corrected month and the one before it can be
 * a day too long or too short, and no Hijri month has 28 or 31 days: a 31st day is shown as a
 * second 30th, and the last day of a 28-day month is shown as the 29th. The 29th on which a +1 was
 * made is shown as the 30th, the last day before the corrected month.
 */
fun correctedHijriDate(
  gregorian: LocalDate,
  monthStarts: List<HijriMonthStart>,
  correction: HijriCorrection?,
): HijriDate {
  if (correction == null) return hijriDate(gregorian, monthStarts)
  val epochDay = gregorian.toEpochDays().toInt()
  val calculated = calculatedMonthOf(epochDay)
  val corrected = correction.monthIndex
  val uncorrected = layOutHijriMonths(monthStarts, minOf(calculated, corrected)..maxOf(calculated, corrected))
  if (!correction.fits(uncorrected)) return hijriDate(gregorian, monthStarts)

  val months = uncorrected.withStart(corrected, uncorrected.startOf(corrected) - correction.shift)
  val month = months.monthOf(epochDay)
  val count = epochDay - months.startOf(month) + 1
  val length = months.startOf(month + 1) - months.startOf(month)
  val day = when {
    month != corrected && month != corrected - 1 -> count
    correction.shift > 0 && month == corrected - 1 && gregorian == correction.madeOn -> count + 1
    count > 30 -> 30
    count == length && length < 29 -> 29
    else -> count
  }
  return months.dateOf(month, epochDay, day, gregorian.dayOfWeek.isoDayNumber)
}
