package prayertimes.hijri

data class HijriDate(
  val year: Int,
  val month: Int,
  val day: Int,
  val dayOfWeek: Int,
  /** Whether this date's month began on an authority's announced start, not only the calculated one. */
  val confirmed: Boolean = false,
){
  fun getHoliday(): HijriHoliday? = getHoliday(month, day, dayOfWeek)
}
