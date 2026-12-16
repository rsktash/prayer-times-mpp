package prayertimes.hijri

data class HijriDate(
  val year: Int,
  val month: Int,
  val day: Int,
  val dayOfWeek: Int,
){
  fun getHoliday(): HijriHoliday? = getHoliday(month, day, dayOfWeek)
}
