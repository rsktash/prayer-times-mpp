package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.convertToDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReferenceParityTest {
  @Test
  fun perDayCalculatorMatchesReferenceExactly() {
    val fixture = loadReferenceVectors()
    var rows = 0
    var skipped = 0

    for (row in fixture) {
      val zone = TimeZone.of(row.zoneId)
      val localDate = LocalDate.parse(row.date)
      val date = localDate.atStartOfDayIn(zone)
      val afterNextDate = localDate.plus(2, DateTimeUnit.DAY).atStartOfDayIn(zone)
      if (zone.offsetAt(date) != zone.offsetAt(afterNextDate)) {
        skipped++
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
    assertEquals(fixture.size, rows + skipped, "every fixture row must be asserted or explicitly skipped")
    assertEquals(4_800, rows + skipped, "fixture row count")
    assertTrue(rows + skipped >= 12 * 400, "fixture should carry >=12 places x 400 days; got ${rows + skipped}")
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
