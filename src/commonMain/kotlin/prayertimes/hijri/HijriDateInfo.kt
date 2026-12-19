package prayertimes.hijri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

data class HijriDateInfo(
  val date: LocalDate,
  val year: Int,
  val month: Int,
  val day: Int,
  /** Whether the next day begins another month; see [HijriDate.lastOfMonth]. */
  val lastOfMonth: Boolean,
) {
  /** A date not known to be its month's last day. */
  constructor(date: LocalDate, year: Int, month: Int, day: Int) : this(date, year, month, day, lastOfMonth = false)

  val holiday: HijriHoliday? = getHoliday(month, day, date.dayOfWeek.isoDayNumber, lastOfMonth)
}

internal fun getHoliday(month: Int, day: Int, dayOfWeek: Int, lastOfMonth: Boolean): HijriHoliday? =
  when {
    month == 1 && day == 1 ->
      HijriHoliday.HijriNewYear

    month == 1 && day == 10 ->
      HijriHoliday.Ashura

    month == 3 && day == 12 ->
      HijriHoliday.Mawlid

    // The Thursday before Rajab's first Friday: when Rajab begins on a Friday, the last day of Jumada al-Akhirah.
    dayOfWeek == 4 && (month == 7 && day < 7 || month == 6 && lastOfMonth) ->
      HijriHoliday.Raghaib

    month == 8 && day == 14 ->
      HijriHoliday.Baraat

    month == 9 && day == 1 ->
      HijriHoliday.Ramadan

    month == 9 && day == 26 ->
      HijriHoliday.LaylatUlQadr

    month == 10 && day == 1 ->
      HijriHoliday.IydAlFitr

    month == 12 && day == 9 ->
      HijriHoliday.Arafa
    month == 12 && day == 10 ->
      HijriHoliday.IydAlAdha
    else -> null
  }