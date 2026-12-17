package prayertimes.hijri

import kotlinx.datetime.LocalDate

/** An authority's published day 1 of one Hijri month: [gregorian] is the civil day it began. */
data class HijriMonthStart(
  val year: Int,
  val month: Int,
  val gregorian: LocalDate,
) {
  init {
    require(year in UmmAlQura.MIN_YEAR..UmmAlQura.MAX_YEAR) {
      "Hijri year $year outside ${UmmAlQura.MIN_YEAR}..${UmmAlQura.MAX_YEAR}"
    }
    require(month in 1..12) { "Hijri month $month outside 1..12" }
  }
}
