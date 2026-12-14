package prayertimes.hijri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

data class HijriDateInfo(
  val date: LocalDate,
  val year: Int,
  val month: Int,
  val day: Int,
) {
  val holiday: HijriHoliday? = getHoliday(month, day, date.dayOfWeek.isoDayNumber)
}

internal fun getHoliday(month: Int, day: Int, dayOfWeek: Int): HijriHoliday? =
  when {
    month == 1 && day == 1 ->
      HijriHoliday.HijriNewYear

    month == 1 && day == 10 ->
      HijriHoliday.Ashura

    month == 3 && (day == 9 || day == 12) ->
      HijriHoliday.Mawlid

    month == 7 && (dayOfWeek == 4 && day < 7) ->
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