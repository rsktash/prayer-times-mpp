package prayertimes

import kotlinx.datetime.TimeZone
import prayertimes.prayertimes.UtPrayerHours
import prayertimes.prayertimes.toEpochMillis
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.time.Instant

class EpochMillisTest {
  @Test
  fun eachTimeIsTheBoardMinuteFromTheUtStartOfThePlacesDayAndNaNIsTheReferenceInstant() {
    // 2026-06-01T12:00+05:00; the place's day 2026-06-01 starts at 1_780_272_000_000 (00:00Z).
    val reference = Instant.fromEpochMilliseconds(1_780_297_200_000L)
    val hours = UtPrayerHours(
      date = reference,
      fajr = -1.5, sunrise = 4.876, duha = 4.874, dhuhr = 7.5, asr = Double.NaN,
      sunset = 14.75, maghrib = 14.8, isha = 16.5, tahajjud = 25.25,
    )

    assertContentEquals(
      doubleArrayOf(
        1_780_266_600_000.0, // -90 min: before the UT midnight
        1_780_289_580_000.0, // 292.56 min shows as 293
        1_780_289_520_000.0, // 292.44 min shows as 292
        1_780_299_000_000.0,
        1_780_297_200_000.0, // NaN: the reference instant
        1_780_325_100_000.0,
        1_780_325_280_000.0,
        1_780_331_400_000.0,
        1_780_362_900_000.0, // past 24 h: the next UT day
      ),
      hours.toEpochMillis(TimeZone.of("UTC+05:00")),
    )
  }

  @Test
  fun theDayIsThePlacesCalendarDayNotTheUtOne() {
    // 2026-06-01T12:00+14:00 is still 2026-05-31 in UT; the day start is 2026-06-01T00:00Z.
    val hours = UtPrayerHours(date = Instant.fromEpochMilliseconds(1_780_264_800_000L), dhuhr = 22.5)

    val dhuhr = hours.toEpochMillis(TimeZone.of("UTC+14:00"))[3]

    assertEquals(1_780_353_000_000.0, dhuhr)
  }
}
