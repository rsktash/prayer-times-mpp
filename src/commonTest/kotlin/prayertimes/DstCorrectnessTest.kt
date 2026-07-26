package prayertimes

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.UtPrayerHours
import prayertimes.prayertimes.convertToDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DstCorrectnessTest {
  @Test
  fun tahajjudIsCorrectAcrossASpringForward() {
    val zone = TimeZone.of("Europe/Berlin")
    val transition = assertNotNull(springForward(zone, TEST_YEAR))
    val localDate = transition.toLocalDateTime(zone).date
    val expectedTahajjud = transition - 30.minutes
    val raw = hoursFor(localDate, zone, tahajjud = utcHour(localDate, expectedTahajjud))

    /*
     * tzdata supplies the transition instant: Berlin changes from +01:00 to +02:00,
     * skipping 02:00. Tahajjud is 30 minutes before it (01:30, +01:00); noon is
     * after it (+02:00). Therefore its alarm instant is transition - 30 minutes.
     */
    assertTrue(
      zone.offsetAt(expectedTahajjud).totalSeconds < zone.offsetAt(transition).totalSeconds,
    )
    val noon = LocalDateTime(localDate.year, localDate.month, localDate.day, 12, 0).toInstant(zone)
    assertEquals(zone.offsetAt(transition), zone.offsetAt(noon))

    val tahajjud = raw.convertToDate(zone).tahajjud
    assertEquals(expectedTahajjud, tahajjud, "Tahajjud alarm instant")
    assertEquals(
      LocalDateTime(localDate.year, localDate.month, localDate.day, 1, 30),
      tahajjud.toLocalDateTime(zone),
      "Tahajjud wall-clock rendering",
    )
  }

  @Test
  fun ishaIsCorrectAcrossAnEveningTransition() {
    for (zoneId in listOf("Africa/Cairo", "Asia/Beirut")) {
      val zone = TimeZone.of(zoneId)
      val transition = assertNotNull(fallBack(zone, TEST_YEAR), zoneId)
      val localDate = transition.toLocalDateTime(zone).date
      val expectedIsha = transition + 30.minutes
      val raw = hoursFor(localDate, zone, isha = utcHour(localDate, expectedIsha))

      /*
       * tzdata places each autumn transition in the UTC evening: noon is before
       * the change on the old offset, while this synthetic Isha is 30 minutes
       * after it on the new offset. Its instant is therefore transition + 30 minutes.
       */
      val noon = LocalDateTime(localDate.year, localDate.month, localDate.day, 12, 0).toInstant(zone)
      assertEquals(zone.offsetAt(transition - 1.seconds), zone.offsetAt(noon), "$zoneId noon")
      assertTrue(
        zone.offsetAt(expectedIsha).totalSeconds < zone.offsetAt(noon).totalSeconds,
        "$zoneId Isha uses the new offset",
      )

      val isha = raw.convertToDate(zone).isha
      assertEquals(expectedIsha, isha, "$zoneId Isha alarm instant")
      assertEquals(
        expectedIsha.toLocalDateTime(zone),
        isha.toLocalDateTime(zone),
        "$zoneId Isha wall-clock rendering",
      )
    }
  }

  @Test
  fun noPrayerLandsInTheSpringGap() {
    val zone = TimeZone.of("Europe/Berlin")
    val transition = assertNotNull(springForward(zone, TEST_YEAR))
    val localDate = transition.toLocalDateTime(zone).date
    val times = calculator(52.52, 13.40, "DE")
      .calcPrayerTimes(localDate.atStartOfDayIn(zone), zone)
      .convertToDate(zone)
    val beforeOffset = zone.offsetAt(transition - 1.seconds)
    val afterOffset = zone.offsetAt(transition)

    /*
     * tzdata derives the skipped interval and its two offsets. Each prayer is
     * classified by its instant as before (old offset) or after (new offset);
     * rendering and resolving that rendering must return the same instant, so
     * no prayer can have been assigned a nonexistent wall time in the gap.
     */
    for (prayer in times.toList()) {
      val expectedOffset = if (prayer.time < transition) beforeOffset else afterOffset
      assertEquals(expectedOffset, zone.offsetAt(prayer.time), "${prayer.name} transition side")
      assertEquals(
        prayer.time,
        prayer.time.toLocalDateTime(zone).toInstant(zone),
        "${prayer.name} does not round-trip — it landed in a DST gap or overlap",
      )
    }
  }

  @Test
  fun autumnOverlapPicksTheCorrectOccurrence() {
    val zone = TimeZone.of("Europe/Berlin")
    val transition = assertNotNull(fallBack(zone, TEST_YEAR))
    val localDate = transition.toLocalDateTime(zone).date
    val expectedTahajjud = transition + 30.minutes
    val raw = hoursFor(localDate, zone, tahajjud = utcHour(localDate, expectedTahajjud))

    /*
     * tzdata says Berlin falls from +02:00 to +01:00 at the transition.
     * Tahajjud 30 minutes later renders as the repeated 02:30, but its +01:00
     * offset proves it is the second occurrence; the correct instant is transition + 30 minutes.
     */
    assertTrue(
      zone.offsetAt(transition).totalSeconds <
        zone.offsetAt(transition - 1.seconds).totalSeconds,
    )
    val tahajjud = raw.convertToDate(zone).tahajjud
    assertEquals(expectedTahajjud, tahajjud, "the second 02:30 occurrence")
    assertEquals(zone.offsetAt(transition), zone.offsetAt(tahajjud))
    assertEquals(
      LocalDateTime(localDate.year, localDate.month, localDate.day, 2, 30),
      tahajjud.toLocalDateTime(zone),
    )
  }

  @Test
  fun fixedOffsetZonesAreFlatAllYear() {
    val places = listOf(
      Place("Asia/Tashkent", 41.31, 69.24, "UZ"),
      Place("Europe/Istanbul", 41.01, 28.98, "TR"),
    )

    for (place in places) {
      val zone = TimeZone.of(place.zoneId)
      val calculator = calculator(place.latitude, place.longitude, place.countryCode)
      var previousOffset = zone.offsetAt(WINDOW_START.atStartOfDayIn(zone))

      /*
       * offsetAt derives that all 400 local day starts retain one offset in each
       * zone. Dhuhr is therefore always on that same side (there is no transition);
       * mean solar noon is 12:05 + offset - longitude/15. The equation of time is
       * the only remaining drift, so every rendering stays within 20 minutes of it.
       */
      repeat(WINDOW_DAYS) { dayIndex ->
        val date = WINDOW_START.plus(dayIndex, DateTimeUnit.DAY)
        val dayStart = date.atStartOfDayIn(zone)
        val offset = zone.offsetAt(dayStart)
        assertEquals(previousOffset, offset, "${place.zoneId} offset on $date")
        previousOffset = offset

        val dhuhr = calculator.calcPrayerTimes(dayStart, zone).convertToDate(zone).dhuhr
        assertEquals(offset, zone.offsetAt(dhuhr), "${place.zoneId} Dhuhr offset on $date")
        val local = dhuhr.toLocalDateTime(zone)
        val minuteOfDay = local.hour * 60 + local.minute
        val meanSolarDhuhrMinute =
          12 * 60 + 5 + offset.totalSeconds / 60.0 - place.longitude * 4
        assertTrue(
          abs(minuteOfDay - meanSolarDhuhrMinute) < 20,
          "${place.zoneId} Dhuhr drift on $date: $minuteOfDay vs $meanSolarDhuhrMinute",
        )
      }
    }
  }

  private fun hoursFor(
    localDate: LocalDate,
    zone: TimeZone,
    isha: Double = 0.0,
    tahajjud: Double = 0.0,
  ) = UtPrayerHours(
    date = localDate.atStartOfDayIn(zone),
    isha = isha,
    tahajjud = tahajjud,
  )

  private fun utcHour(localDate: LocalDate, instant: Instant): Double {
    val utcDayStart = localDate.atStartOfDayIn(TimeZone.UTC)
    return (instant - utcDayStart).inWholeMinutes / 60.0
  }

  private fun springForward(zone: TimeZone, year: Int): Instant? =
    transition(zone, year) { before, after -> after > before }

  private fun fallBack(zone: TimeZone, year: Int): Instant? =
    transition(zone, year) { before, after -> after < before }

  /** Finds the exact tzdata transition instant in [year], without embedding its calendar date. */
  private fun transition(
    zone: TimeZone,
    year: Int,
    matches: (beforeSeconds: Int, afterSeconds: Int) -> Boolean,
  ): Instant? {
    var dayStart = LocalDate(year, 1, 1).atStartOfDayIn(TimeZone.UTC)
    val yearEnd = LocalDate(year + 1, 1, 1).atStartOfDayIn(TimeZone.UTC)

    while (dayStart < yearEnd) {
      val nextDay = dayStart + 1440.minutes
      val before = zone.offsetAt(dayStart).totalSeconds
      val after = zone.offsetAt(nextDay).totalSeconds
      if (before != after && matches(before, after)) {
        var low = dayStart.epochSeconds
        var high = nextDay.epochSeconds
        while (high - low > 1) {
          val middle = low + (high - low) / 2
          if (zone.offsetAt(Instant.fromEpochSeconds(middle)).totalSeconds == before) {
            low = middle
          } else {
            high = middle
          }
        }
        return Instant.fromEpochSeconds(high)
      }
      dayStart = nextDay
    }
    return null
  }

  private fun calculator(latitude: Double, longitude: Double, countryCode: String) =
    PrayerTimeCalculator {
      this.latitude = latitude
      this.longitude = longitude
      this.countryCode = countryCode
      asrJuristic = 2
      adjustHighLats = HighLatitudeMethod.None
    }

  private data class Place(
    val zoneId: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String,
  )

  companion object {
    private const val TEST_YEAR = 2026
    private const val WINDOW_DAYS = 400
    private val WINDOW_START = LocalDate(2026, 1, 1)
  }
}
