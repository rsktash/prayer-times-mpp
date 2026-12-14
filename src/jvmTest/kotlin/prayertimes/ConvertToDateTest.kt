package prayertimes

import kotlinx.datetime.TimeZone
import prayertimes.prayertimes.UtPrayerHours
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ConvertToDateTest {
  @Test
  fun aNaNTimeIsTheReferenceInstantToTheNanosecond() {
    // 2026-06-01T12:00:00.123456789+05:00; UtPrayerHours' default date, the clock, carries nanoseconds too.
    val reference = Instant.fromEpochSeconds(1_780_297_200L, 123_456_789)

    val times = UtPrayerHours(date = reference, dhuhr = 7.5, asr = Double.NaN).convertToDate(TimeZone.of("UTC+05:00"))

    assertEquals(reference, times.asr)
    assertEquals(Instant.fromEpochMilliseconds(1_780_299_000_000L), times.dhuhr)
  }
}
