package prayertimes

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.CalcMethod
import prayertimes.prayertimes.MethodParams
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.UtPrayerHours
import prayertimes.prayertimes.convertToDate
import java.io.File
import java.time.zone.ZoneRulesProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the calculation's day results for every place the site calculates above 58 degrees north and every
 * Uzbek city, on every day of 2026, so a change to the calculation cannot move them unseen.
 *
 * Rewrite the baseline (only at a calculator whose results are meant to be the new truth):
 *   HIGH_LATITUDE_BASELINE=write ./gradlew jvmTest --rerun --tests 'prayertimes.HighLatitudeBaselineTest.generateBaseline'
 * Without that variable the generator does nothing.
 *
 * high-latitude-cities.json holds one row per city with the settings the site's times module gives it;
 * high-latitude-baseline.json holds, per city and day, the nine UtPrayerHours fields (fajr, sunrise, duha,
 * dhuhr, asr, sunset, maghrib, isha, tahajjud) as exact hours (each double's shortest round-trip decimal;
 * NaN as NaN) and whether the six board times (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) were present and
 * in strict order. A field matches only when it is the recorded double, bit for bit.
 */
class HighLatitudeBaselineTest {
  /**
   * A day works when its six board times are all present and in strict order. A city on which every
   * recorded day worked keeps every day exactly; any other city keeps exactly the days that worked
   * there, and every one of its days now works.
   */
  @Test
  fun everyFixtureCityMatchesTheBaselineOnEveryDayThatWorkedAndWorksOnEveryDayOf2026() {
    val fixture = loadFixture()
    val baseline = loadBaseline().associateBy { it.id }

    val northern = fixture.count { it.latitude > HIGH_LATITUDE_LIMIT }
    val uzbek = fixture.count { it.countryCode == "UZ" }
    val (everyDayWorked, someDayDidNot) = fixture.partition { '0' !in requireNotNull(baseline[it.id]).order }
    println("HIGH_LATITUDE_BASELINE jvm=${jvmVersion()} tzdb=${tzdbVersion()}")
    println(
      "HIGH_LATITUDE_BASELINE fixture cities=${fixture.size} cities above 58 degrees=$northern uzbek cities=$uzbek " +
        "strict-order every day=${everyDayWorked.size} replaced on some day=${someDayDidNot.size}",
    )

    assertEquals(fixture.size, baseline.size, "the baseline must cover every fixture city")
    var comparedDays = 0
    var daysThatDoNotWork = 0
    val mismatches = buildList {
      for (city in fixture) {
        val recorded = requireNotNull(baseline[city.id]) { "no baseline for ${city.id}" }
        val got = computeYear(city)
        for (day in 0 until DAYS) {
          when {
            got.order[day] != '1' -> {
              daysThatDoNotWork++
              add("${city.id} ${city.name} ${dayOfYear(day)} does not work")
            }
            recorded.order[day] == '1' -> {
              comparedDays++
              for (field in 0 until FIELD_COUNT) {
                val index = day * FIELD_COUNT + field
                val hours = got.hours[index]
                val expected = recorded.hours[index]
                if (!matches(hours, expected)) add(mismatch(city, day, field, hours, expected))
              }
            }
          }
        }
      }
    }
    println(
      "HIGH_LATITUDE_BASELINE compared city-days=$comparedDays city-days that do not work=$daysThatDoNotWork " +
        "fields or city-days that fail=${mismatches.size}",
    )

    assertTrue(comparedDays > 0, "no city-day was compared")
    assertEquals(emptyList(), mismatches.take(20), "${mismatches.size} fields or city-days fail")
  }

  /**
   * The match rule is exact: every field of every working city-day matches itself, and moved by one ulp,
   * one field at a time, every field that is a number on the day stops matching; a NaN field stays NaN
   * and matches.
   */
  @Test
  fun theMatchRuleCatchesAOneUlpMove() {
    val fixture = loadFixture()

    var comparedDays = 0
    var unmovedMismatches = 0
    val ulpMismatches = IntArray(FIELD_COUNT)
    val expectedUlpMismatches = IntArray(FIELD_COUNT)
    for (city in fixture) {
      val year = computeYear(city)
      for (day in 0 until DAYS) {
        if (year.order[day] != '1') continue
        comparedDays++
        for (field in 0 until FIELD_COUNT) {
          val hours = year.hours[day * FIELD_COUNT + field]
          if (!matches(hours, hours)) unmovedMismatches++
          if (!matches(Math.nextUp(hours), hours)) ulpMismatches[field]++
          if (!hours.isNaN()) expectedUlpMismatches[field]++
        }
      }
    }
    println(
      "HIGH_LATITUDE_BASELINE match rule compared city-days=$comparedDays unmoved mismatches=$unmovedMismatches " +
        "one-ulp mismatches per field " + FIELD_NAMES.indices.joinToString { "${FIELD_NAMES[it]}=${ulpMismatches[it]}" } +
        " expected " + FIELD_NAMES.indices.joinToString { "${FIELD_NAMES[it]}=${expectedUlpMismatches[it]}" },
    )

    assertTrue(comparedDays > 0, "no city-day was compared")
    assertEquals(0, unmovedMismatches, "an unmoved value must match")
    assertEquals(expectedUlpMismatches.toList(), ulpMismatches.toList(), "a one-ulp move is reported on every day where the field is a number, fields ${FIELD_NAMES.toList()}")
  }

  /** The same civil date computed with the fixture's zone and with UTC gives the same nine fields, bit for bit. */
  @Test
  fun theTimesDoNotDependOnTheZone() {
    val fixture = loadFixture()

    var comparedDays = 0
    val mismatches = buildList {
      for (city in fixture) {
        val zoned = computeYear(city)
        val utc = computeYear(city, zone = TimeZone.UTC)
        for (day in 0 until DAYS) {
          comparedDays++
          for (field in 0 until FIELD_COUNT) {
            val index = day * FIELD_COUNT + field
            if (!matches(zoned.hours[index], utc.hours[index])) add(mismatch(city, day, field, zoned.hours[index], utc.hours[index]))
          }
        }
      }
    }
    println("HIGH_LATITUDE_BASELINE zone independence compared city-days=$comparedDays fields that differ=${mismatches.size}")

    assertEquals(fixture.size * DAYS, comparedDays, "every fixture city-day must be compared")
    assertEquals(emptyList(), mismatches.take(20), "${mismatches.size} fields differ between the fixture's zone and UTC")
  }

  @Test
  fun generateBaseline() {
    if (System.getenv("HIGH_LATITUDE_BASELINE") != "write") return

    val fixture = loadFixture()
    val out = StringBuilder(5_000_000)
    out.appendLine("{")
    out.appendLine("""  "generatedFrom": "prayer-times-mpp 0.2.4 calculation (Julian date from midnight at the city's longitude) computed with replacesDaysThatDoNotWork = false, high-latitude-cities.json rows",""")
    out.appendLine("""  "year": 2026,""")
    out.appendLine("""  "days": $DAYS,""")
    out.appendLine("""  "hours": "per day, the nine UtPrayerHours fields fajr, sunrise, duha, dhuhr, asr, sunset, maghrib, isha, tahajjud as exact hours (the double's shortest round-trip decimal), NaN as NaN; comma-separated, days in order, 9 values per day",""")
    out.appendLine("""  "order": "per day, 1 when the six board times were all present and strictly increasing, else 0",""")
    out.appendLine("""  "rows": [""")
    out.append(
      fixture.joinToString(",\n") { city ->
        val year = computeYear(city, replacesDaysThatDoNotWork = false)
        val hours = year.hours.joinToString(",") { if (it.isNaN()) "NaN" else it.toString() }
        """    {"id":"${city.id}","order":"${year.order}","hours":"$hours"}"""
      },
    )
    out.appendLine()
    out.appendLine("  ]")
    out.appendLine("}")

    val target = File("src/jvmTest/resources/high-latitude-baseline.json")
    target.writeText(out.toString())
    println("HIGH_LATITUDE_BASELINE written ${fixture.size} cities to ${target.absolutePath}")
  }

  /** [hours] holds FIELD_COUNT values per day, in FIELD_NAMES order. */
  private class Year(val order: String, val hours: DoubleArray)

  /**
   * Mirrors computePrayerTimesZoned: the calculator is built from the row, the day starts at midnight in [zone].
   * [replacesDaysThatDoNotWork] false returns every day as computed at the city's own latitude.
   */
  private fun computeYear(
    city: City,
    replacesDaysThatDoNotWork: Boolean = true,
    zone: TimeZone = TimeZone.of(city.zoneId),
  ): Year {
    val calculator = PrayerTimeCalculator {
      latitude = city.latitude
      longitude = city.longitude
      asrJuristic = city.asrJuristic
      methodParams = MethodParams(
        fajrMethod = calcMethod(city.fajrIsAngle), fajrValue = city.fajrValue,
        asrMethod = calcMethod(city.asrIsAngle), asrValue = city.asrValue.toInt(),
        maghribMethod = calcMethod(city.maghribIsAngle), maghribValue = city.maghribValue,
        ishaMethod = calcMethod(city.ishaIsAngle), ishaValue = city.ishaValue,
      )
      adjustHighLats = highLatitude(city.highLatitude)
      countryCode = city.countryCode
      fajrMinutes = city.fajrMinutes
      sunriseMinutes = city.sunriseMinutes
      dhuhrMinutes = city.dhuhrMinutes
      asrMinutes = city.asrMinutes
      maghribMinutes = city.maghribMinutes
      ishaMinutes = city.ishaMinutes
    }
    calculator.replacesDaysThatDoNotWork = replacesDaysThatDoNotWork
    val order = StringBuilder(DAYS)
    val values = DoubleArray(DAYS * FIELD_COUNT)
    var date = LocalDate(2026, 1, 1)
    repeat(DAYS) { day ->
      val start = LocalDateTime(date.year, date.month.ordinal + 1, date.day, 0, 0).toInstant(zone)
      val hours = calculator.calcPrayerTimes(start, zone)
      fieldHours(hours).copyInto(values, day * FIELD_COUNT)
      order.append(if (boardInStrictOrder(hours, zone)) '1' else '0')
      date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
    }
    return Year(order.toString(), values)
  }

  private fun boardInStrictOrder(hours: UtPrayerHours, zone: TimeZone): Boolean {
    val board = listOf(hours.fajr, hours.sunrise, hours.dhuhr, hours.asr, hours.maghrib, hours.isha)
    if (board.any { it.isNaN() }) return false
    val t = hours.convertToDate(zone)
    val instants = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
    return instants.zipWithNext().all { (a, b) -> a < b }
  }

  private fun fieldHours(h: UtPrayerHours): DoubleArray =
    doubleArrayOf(h.fajr, h.sunrise, h.duha, h.dhuhr, h.asr, h.sunset, h.maghrib, h.isha, h.tahajjud)

  /** The match rule: a recorded NaN needs a NaN, any other recorded value needs the same double, bit for bit. */
  private fun matches(hours: Double, recorded: Double): Boolean =
    if (recorded.isNaN()) hours.isNaN() else hours.toRawBits() == recorded.toRawBits()

  private fun mismatch(city: City, day: Int, field: Int, hours: Double, recorded: Double): String =
    "${city.id} ${city.name} ${dayOfYear(day)} ${FIELD_NAMES[field]} $hours h, recorded $recorded h, " +
      "difference ${(hours - recorded) * SECONDS_PER_HOUR} s"

  private fun jvmVersion(): String = "${System.getProperty("java.vm.vendor")} ${System.getProperty("java.runtime.version")}"

  /** The time-zone database version the JDK's java.time (and so kotlinx-datetime) reads. */
  private fun tzdbVersion(): String = ZoneRulesProvider.getVersions("UTC").lastKey()

  private fun dayOfYear(day: Int): String = LocalDate.fromEpochDays(LocalDate(2026, 1, 1).toEpochDays() + day).toString()

  private fun calcMethod(isAngle: Boolean) = if (isAngle) CalcMethod.Angle else CalcMethod.Minutes

  private fun highLatitude(name: String): HighLatitudeMethod = when (name) {
    "none" -> HighLatitudeMethod.None
    "oneThird" -> HighLatitudeMethod.OneThird
    "angleBased" -> HighLatitudeMethod.AngleBased
    else -> error("unexpected high-latitude rule $name")
  }

  private fun resource(name: String): List<String> =
    checkNotNull(javaClass.getResourceAsStream("/$name")) { "$name must be available on the test classpath" }
      .bufferedReader().use { it.readLines() }

  private fun loadFixture(): List<City> {
    val rows = resource("high-latitude-cities.json").filter { it.trimStart().startsWith("""{"id":""") }.map(::parseCity)
    check(rows.map { it.id }.toSet().size == rows.size) { "duplicate fixture ids" }
    return rows
  }

  private fun loadBaseline(): List<Recorded> =
    resource("high-latitude-baseline.json").filter { it.trimStart().startsWith("""{"id":""") }.map { line ->
      val f = fields(line)
      Recorded(f.getValue("id"), f.getValue("order"), f.getValue("hours").split(',').map { it.toDouble() }.toDoubleArray())
    }.also { rows ->
      rows.forEach {
        assertEquals(DAYS, it.order.length, "${it.id} order flags")
        assertEquals(DAYS * FIELD_COUNT, it.hours.size, "${it.id} hours")
      }
    }

  private fun fields(line: String): Map<String, String> =
    FIELD.findAll(line).associate { m -> m.groupValues[1] to m.groupValues[2].removeSurrounding("\"").replace("\\\"", "\"").replace("\\\\", "\\") }

  private fun parseCity(line: String): City {
    val f = fields(line)
    fun s(k: String) = f.getValue(k)
    fun d(k: String) = s(k).toDouble()
    fun b(k: String) = s(k).toBooleanStrict()
    return City(
      id = s("id"), name = s("name"), countryCode = s("countryCode"),
      latitude = d("latitude"), longitude = d("longitude"), zoneId = s("zoneId"),
      fajrIsAngle = b("fajrIsAngle"), fajrValue = d("fajrValue"),
      asrIsAngle = b("asrIsAngle"), asrValue = d("asrValue"),
      maghribIsAngle = b("maghribIsAngle"), maghribValue = d("maghribValue"),
      ishaIsAngle = b("ishaIsAngle"), ishaValue = d("ishaValue"),
      asrJuristic = s("asrJuristic").toInt(), highLatitude = s("highLatitude"),
      fajrMinutes = d("fajrMinutes"), sunriseMinutes = d("sunriseMinutes"), dhuhrMinutes = d("dhuhrMinutes"),
      asrMinutes = d("asrMinutes"), maghribMinutes = d("maghribMinutes"), ishaMinutes = d("ishaMinutes"),
    )
  }

  private class Recorded(val id: String, val order: String, val hours: DoubleArray)

  private data class City(
    val id: String, val name: String, val countryCode: String,
    val latitude: Double, val longitude: Double, val zoneId: String,
    val fajrIsAngle: Boolean, val fajrValue: Double,
    val asrIsAngle: Boolean, val asrValue: Double,
    val maghribIsAngle: Boolean, val maghribValue: Double,
    val ishaIsAngle: Boolean, val ishaValue: Double,
    val asrJuristic: Int, val highLatitude: String,
    val fajrMinutes: Double, val sunriseMinutes: Double, val dhuhrMinutes: Double,
    val asrMinutes: Double, val maghribMinutes: Double, val ishaMinutes: Double,
  )

  private companion object {
    const val HIGH_LATITUDE_LIMIT = 58.0
    const val DAYS = 365
    const val FIELD_COUNT = 9
    const val SECONDS_PER_HOUR = 3600.0
    val FIELD_NAMES = listOf("fajr", "sunrise", "duha", "dhuhr", "asr", "sunset", "maghrib", "isha", "tahajjud")
    val FIELD = Regex(""""(\w+)":("(?:[^"\\]++|\\.)*+"|[^,}]+)""")
  }
}
