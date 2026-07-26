package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.convertToDate
import prayertimes.prayertimes.convertToLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReferenceParityTest {
  @Test
  fun ishaNeverPrecedesMaghrib() {
    val fixture = loadReferenceVectors()
    val violations = buildList {
      for (row in fixture) {
        val zone = TimeZone.of(row.zoneId)
        val got = calculate(row, zone).convertToDate(zone)
        val ordered =
          got.isha > got.maghrib &&
            got.maghrib > got.asr &&
            got.asr > got.dhuhr &&
            got.dhuhr > got.sunrise
        if (!ordered) {
          add(
            "${row.placeId} ${row.date}: " +
              "sunrise=${got.sunrise.toLocalDateTime(zone)}, " +
              "dhuhr=${got.dhuhr.toLocalDateTime(zone)}, " +
              "asr=${got.asr.toLocalDateTime(zone)}, " +
              "maghrib=${got.maghrib.toLocalDateTime(zone)}, " +
              "isha=${got.isha.toLocalDateTime(zone)}",
          )
        }
      }
    }

    assertEquals(emptyList(), violations, "prayers must remain in chronological order")
    assertEquals(4_800, fixture.size, "invariant must cover every fixture row")
  }

  @Test
  fun instantAndLocalConversionsAgree() {
    val sample = loadReferenceVectors().filterIndexed { index, _ -> index % 20 == 0 }

    for (row in sample) {
      val zone = TimeZone.of(row.zoneId)
      val raw = calculate(row, zone)
      val instantIsha = raw.convertToDate(zone).isha.toLocalDateTime(zone)
      val localIsha = raw.convertToLocalDateTime(zone).isha

      assertEquals(instantIsha, localIsha, "${row.placeId} ${row.date} isha")
    }

    assertTrue(sample.size >= 200, "conversion agreement sample must include at least 200 rows")
  }

  @Test
  fun perDayCalculatorMatchesReferenceExactly() {
    val fixture = loadReferenceVectors()
    var rows = 0
    var skipped = 0
    var midnightWrapSkips = 0

    for (row in fixture) {
      val zone = TimeZone.of(row.zoneId)
      val localDate = LocalDate.parse(row.date)
      val date = localDate.atStartOfDayIn(zone)
      val afterNextDate = localDate.plus(2, DateTimeUnit.DAY).atStartOfDayIn(zone)
      if (zone.offsetAt(date) != zone.offsetAt(afterNextDate)) {
        skipped++
        continue
      }
      val fixtureIsha = Instant.fromEpochMilliseconds(row.isha).toLocalDateTime(zone).time
      val fixtureIshaSecondOfDay =
        fixtureIsha.hour * 60 * 60 + fixtureIsha.minute * 60 + fixtureIsha.second
      if (fixtureIshaSecondOfDay < 60 || fixtureIshaSecondOfDay >= 24 * 60 * 60 - 60) {
        midnightWrapSkips++
        continue
      }
      val calculator = PrayerTimeCalculator {
        latitude = row.latitude
        longitude = row.longitude
        countryCode = row.countryCode
        timeZoneOffset = zone.offsetAt(date).totalSeconds
        asrJuristic = 2
        adjustHighLats = HighLatitudeMethod.None
      }
      val got = calculator.calcPrayerTimes(date, zone).convertToDate(zone)

      assertEquals(row.fajr, got.fajr.toEpochMilliseconds(), "${row.placeId} ${row.date} fajr")
      assertEquals(row.sunrise, got.sunrise.toEpochMilliseconds(), "${row.placeId} ${row.date} sunrise")
      assertEquals(row.duha, got.duha.toEpochMilliseconds(), "${row.placeId} ${row.date} duha")
      assertEquals(row.dhuhr, got.dhuhr.toEpochMilliseconds(), "${row.placeId} ${row.date} dhuhr")
      assertEquals(row.asr, got.asr.toEpochMilliseconds(), "${row.placeId} ${row.date} asr")
      assertEquals(row.sunset, got.sunset.toEpochMilliseconds(), "${row.placeId} ${row.date} sunset")
      assertEquals(row.maghrib, got.maghrib.toEpochMilliseconds(), "${row.placeId} ${row.date} maghrib")
      assertEquals(row.isha, got.isha.toEpochMilliseconds(), "${row.placeId} ${row.date} isha")
      assertEquals(row.tahajjud, got.tahajjud.toEpochMilliseconds(), "${row.placeId} ${row.date} tahajjud")
      rows++
    }

    assertTrue(skipped in 20..60, "expected a bounded transition exclusion; skipped $skipped")
    assertTrue(midnightWrapSkips in 1..25, "expected bounded midnight-wrap exclusions; skipped $midnightWrapSkips")
    assertEquals(
      fixture.size,
      rows + skipped + midnightWrapSkips,
      "every fixture row must be asserted or explicitly skipped",
    )
    assertEquals(4_800, rows + skipped + midnightWrapSkips, "fixture row count")
    assertTrue(
      rows + skipped + midnightWrapSkips >= 12 * 400,
      "fixture should carry >=12 places x 400 days; got ${rows + skipped + midnightWrapSkips}",
    )
  }

  @Test
  fun calculatorsBuiltInDifferentSeasonsNowAgree() {
    val zone = TimeZone.of("Europe/Berlin")
    val january = LocalDate(2026, 1, 15).atStartOfDayIn(zone)
    val july = LocalDate(2026, 7, 15).atStartOfDayIn(zone)
    val stale = PrayerTimeCalculator {
      latitude = 52.52
      longitude = 13.40
      countryCode = "DE"
      timeZoneOffset = zone.offsetAt(january).totalSeconds
      asrJuristic = 2
      adjustHighLats = HighLatitudeMethod.None
    }
    val fresh = PrayerTimeCalculator {
      latitude = 52.52
      longitude = 13.40
      countryCode = "DE"
      timeZoneOffset = zone.offsetAt(july).totalSeconds
      asrJuristic = 2
      adjustHighLats = HighLatitudeMethod.None
    }
    val staleTimes = stale.calcPrayerTimes(july, zone).convertToDate(zone)
    val freshTimes = fresh.calcPrayerTimes(july, zone).convertToDate(zone)

    fun assertNoDifference(name: String, freshMillis: Long, staleMillis: Long) {
      assertEquals(
        0L,
        freshMillis - staleMillis,
        "$name: construction date is irrelevant after removing the offset from the calculator",
      )
    }

    // Was singleCalculatorDivergesAcrossTransitions — a characterization test pinning the bug.
    // prayertimes-cj5 removed the offset from the calculator, so construction date is irrelevant.
    assertNoDifference("fajr", freshTimes.fajr.toEpochMilliseconds(), staleTimes.fajr.toEpochMilliseconds())
    assertNoDifference(
      "sunrise",
      freshTimes.sunrise.toEpochMilliseconds(),
      staleTimes.sunrise.toEpochMilliseconds(),
    )
    assertNoDifference("duha", freshTimes.duha.toEpochMilliseconds(), staleTimes.duha.toEpochMilliseconds())
    assertNoDifference("dhuhr", freshTimes.dhuhr.toEpochMilliseconds(), staleTimes.dhuhr.toEpochMilliseconds())
    assertNoDifference("asr", freshTimes.asr.toEpochMilliseconds(), staleTimes.asr.toEpochMilliseconds())
    assertNoDifference(
      "sunset",
      freshTimes.sunset.toEpochMilliseconds(),
      staleTimes.sunset.toEpochMilliseconds(),
    )
    assertNoDifference(
      "maghrib",
      freshTimes.maghrib.toEpochMilliseconds(),
      staleTimes.maghrib.toEpochMilliseconds(),
    )
    assertNoDifference("isha", freshTimes.isha.toEpochMilliseconds(), staleTimes.isha.toEpochMilliseconds())
    assertNoDifference(
      "tahajjud",
      freshTimes.tahajjud.toEpochMilliseconds(),
      staleTimes.tahajjud.toEpochMilliseconds(),
    )
  }

  private fun calculate(row: ReferenceRow, zone: TimeZone) =
    PrayerTimeCalculator {
      latitude = row.latitude
      longitude = row.longitude
      countryCode = row.countryCode
      timeZoneOffset = zone.offsetAt(LocalDate.parse(row.date).atStartOfDayIn(zone)).totalSeconds
      asrJuristic = 2
      adjustHighLats = HighLatitudeMethod.None
    }.calcPrayerTimes(LocalDate.parse(row.date).atStartOfDayIn(zone), zone)

  private fun loadReferenceVectors(): List<ReferenceRow> {
    val json = checkNotNull(javaClass.getResourceAsStream("/reference-vectors.json")) {
      "reference-vectors.json must be available on the test classpath"
    }.bufferedReader().use { it.readText() }

    return json.lineSequence()
      .map(String::trim)
      .filter { it.startsWith("""{"placeId":""") }
      .map(::parseReferenceRow)
      .toList()
  }

  private fun parseReferenceRow(json: String): ReferenceRow {
    val fields = json
      .removePrefix("{")
      .removeSuffix(",")
      .removeSuffix("}")
      .split(',')
      .associate { field ->
        val (key, value) = field.split(':', limit = 2)
        key.removeSurrounding("\"") to value.removeSurrounding("\"")
      }

    fun string(name: String) = requireNotNull(fields[name]) { "missing $name in reference row" }
    fun long(name: String) = string(name).toLong()

    return ReferenceRow(
      placeId = string("placeId"),
      latitude = string("latitude").toDouble(),
      longitude = string("longitude").toDouble(),
      zoneId = string("zoneId"),
      countryCode = string("countryCode"),
      date = string("date"),
      fajr = long("fajr"),
      sunrise = long("sunrise"),
      duha = long("duha"),
      dhuhr = long("dhuhr"),
      asr = long("asr"),
      sunset = long("sunset"),
      maghrib = long("maghrib"),
      isha = long("isha"),
      tahajjud = long("tahajjud"),
    )
  }

  private data class ReferenceRow(
    val placeId: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val countryCode: String,
    val date: String,
    val fajr: Long,
    val sunrise: Long,
    val duha: Long,
    val dhuhr: Long,
    val asr: Long,
    val sunset: Long,
    val maghrib: Long,
    val isha: Long,
    val tahajjud: Long,
  )
}
