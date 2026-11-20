package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.CalcMethod
import prayertimes.prayertimes.MethodParams
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.UtPrayerHours
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * On a day that does not work at Tromsø (fixture row g3133895), the times come from the nearest latitude
 * toward the equator, on the search grid, where the unchanged calculation makes that day work.
 */
class PolarDayTest {
  @Test
  fun tromsoMidsummerAndMidwinterTakeTheNearestWorkingLatitude() {
    for (date in listOf(LocalDate(2026, 6, 21), LocalDate(2026, 12, 21))) {
      val start = date.atStartOfDayIn(ZONE)
      val unchangedAtPlace = unchanged(TROMSO_LATITUDE).calcPrayerTimes(start, ZONE)
      assertFalse(works(unchangedAtPlace), "$date must not work at Tromsø itself")

      val steps = (1..MAX_STEPS).first { works(unchanged(gridLatitude(it)).calcPrayerTimes(start, ZONE)) }
      val source = gridLatitude(steps)
      println("POLAR_DAY Tromsø $date times from latitude $source")

      val got = calculator(TROMSO_LATITUDE).calcPrayerTimes(start, ZONE)
      val atSource = unchanged(source).calcPrayerTimes(start, ZONE)
      assertEquals(fields(atSource), fields(got), "$date must equal the unchanged day at $source")
      assertTrue(works(got), "$date must work")
      val poleward = gridLatitude(steps - 1)
      assertFalse(works(unchanged(poleward).calcPrayerTimes(start, ZONE)), "$date must not work at $poleward")
    }
  }

  private fun gridLatitude(steps: Int) = TROMSO_LATITUDE - steps * PrayerTimeCalculator.WORKING_LATITUDE_STEP

  private fun unchanged(latitude: Double) = calculator(latitude).also { it.replacesDaysThatDoNotWork = false }

  private fun calculator(lat: Double) = PrayerTimeCalculator {
    latitude = lat
    longitude = 18.95508
    asrJuristic = 1
    methodParams = MethodParams(
      fajrMethod = CalcMethod.Angle, fajrValue = 18.0,
      asrMethod = CalcMethod.Angle, asrValue = 1,
      maghribMethod = CalcMethod.Minutes, maghribValue = 0.0,
      ishaMethod = CalcMethod.Angle, ishaValue = 17.0,
    )
    adjustHighLats = HighLatitudeMethod.AngleBased
    countryCode = "NO"
    maghribMinutes = 2.0
  }

  private fun works(hours: UtPrayerHours): Boolean {
    val board = listOf(hours.fajr, hours.sunrise, hours.dhuhr, hours.asr, hours.maghrib, hours.isha)
    if (board.any { it.isNaN() }) return false
    val t = hours.convertToDate(ZONE)
    return listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha).zipWithNext().all { (a, b) -> a < b }
  }

  private fun fields(h: UtPrayerHours) =
    listOf(h.fajr, h.sunrise, h.duha, h.dhuhr, h.asr, h.sunset, h.maghrib, h.isha, h.tahajjud).map { it.toBits() }

  private companion object {
    const val TROMSO_LATITUDE = 69.6489
    const val MAX_STEPS = 600
    val ZONE = TimeZone.of("Europe/Oslo")
  }
}
