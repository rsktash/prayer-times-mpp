package prayertimes.hijri

data class HijriDate(
  val year: Int,
  val month: Int,
  val day: Int,
  val dayOfWeek: Int,
  /**
   * Whether the authority announced the first day of this date's month, so it is not only
   * calculated. A person's own shift or [HijriCorrection] does not change it.
   */
  val confirmed: Boolean = false,
){
  fun getHoliday(): HijriHoliday? = getHoliday(month, day, dayOfWeek)
}
