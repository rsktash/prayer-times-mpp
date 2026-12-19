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
  val confirmed: Boolean,
  /** Whether the next day begins another month; the night of Raghaib can fall on such a day. */
  val lastOfMonth: Boolean,
){
  /** A date not known to be its month's last day. */
  constructor(year: Int, month: Int, day: Int, dayOfWeek: Int, confirmed: Boolean = false) :
    this(year, month, day, dayOfWeek, confirmed, lastOfMonth = false)

  fun getHoliday(): HijriHoliday? = getHoliday(month, day, dayOfWeek, lastOfMonth)
}
