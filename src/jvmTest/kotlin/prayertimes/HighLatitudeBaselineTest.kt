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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins v0.2.2's day results for every place the site calculates above 58 degrees north and every
 * Uzbek city, on every day of 2026, so a change to the high-latitude path cannot move them unseen.
 *
 * Rewrite the baseline (only at a calculator whose results are meant to be the new truth):
 *   HIGH_LATITUDE_BASELINE=write ./gradlew jvmTest --rerun --tests 'prayertimes.HighLatitudeBaselineTest.generateBaseline'
 * Without that variable the generator does nothing.
 *
 * high-latitude-cities.json holds one row per city with the settings the site's times module gives it;
 * high-latitude-baseline.json holds, per city and day, the nine UtPrayerHours fields (fajr, sunrise, duha,
 * dhuhr, asr, sunset, maghrib, isha, tahajjud) as whole seconds (hours x 3600, rounded; NaN as NaN) and
 * whether the six board times (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) were present and in strict order.
 * A JDK's floating-point functions may differ in the last bits, so a field matches when it is within
 * one second of the recorded value (rounding costs at most half a second, leaving half a second of room).
 */
class HighLatitudeBaselineTest {
  /**
   * A day works when its six board times are all present and in strict order. A city on which every
   * day worked under v0.2.2 keeps every day exactly; any other city keeps exactly the days that worked
   * there, and every one of its days now works.
   */
  @Test
  fun everyFixtureCityMatchesTheBaselineOnEveryDayThatWorkedAndWorksOnEveryDayOf2026() {
    val fixture = loadFixture()
    val baseline = loadBaseline().associateBy { it.id }

    val northern = fixture.count { it.latitude > HIGH_LATITUDE_LIMIT }
    val uzbek = fixture.count { it.countryCode == "UZ" }
    val (everyDayWorked, someDayDidNot) = fixture.partition { '0' !in requireNotNull(baseline[it.id]).order }
    println(
      "HIGH_LATITUDE_BASELINE cities above 58 degrees=$northern uzbek cities=$uzbek " +
        "strict-order every day=${everyDayWorked.size} replaced on some day=${someDayDidNot.size}",
    )

    assertEquals(fixture.size, baseline.size, "the baseline must cover every fixture city")
    var comparedDays = 0
    val mismatches = buildList {
      for (city in fixture) {
        val recorded = requireNotNull(baseline[city.id]) { "no baseline for ${city.id}" }
        val got = computeYear(city)
        for (day in 0 until DAYS) {
          when {
            got.order[day] != '1' -> add("${city.id} ${city.name} ${dayOfYear(day)} does not work")
            recorded.order[day] == '1' -> {
              comparedDays++
              for (field in 0 until FIELD_COUNT) {
                val hours = got.hours[day * FIELD_COUNT + field]
                val seconds = recorded.seconds[day * FIELD_COUNT + field]
                if (!withinOneSecond(hours, seconds)) {
                  add("${city.id} ${city.name} ${dayOfYear(day)} ${FIELD_NAMES[field]} ${hours * SECONDS_PER_HOUR} s, v0.2.2 recorded $seconds s")
                }
              }
            }
          }
        }
      }
    }
    println("HIGH_LATITUDE_BASELINE compared city-days=$comparedDays city-days that fail=${mismatches.size}")

    assertTrue(comparedDays > 0, "no city-day was compared")
    assertEquals(emptyList(), mismatches.take(20), "${mismatches.size} fields or city-days fail")
  }

  /**
   * Every field of every working city-day shifted by 1e-9 hours (far below a JDK's drift) still matches
   * its own rounded seconds; shifted by 2 seconds, one field at a time, every field that is a number on
   * the day stops matching, and a NaN field stays NaN and matches.
   */
  @Test
  fun theMatchRuleToleratesJdkDriftAndCatchesTwoSecondShifts() {
    val fixture = loadFixture()
    val years = fixture.map { computeYear(it) }
    val recorded = years.map { y -> y.hours.map { if (it.isNaN()) Double.NaN else Math.round(it * SECONDS_PER_HOUR).toDouble() } }

    var comparedDays = 0
    var driftMismatches = 0
    val shiftMismatches = IntArray(FIELD_COUNT)
    val expectedShiftMismatches = IntArray(FIELD_COUNT)
    for ((i, year) in years.withIndex()) {
      for (day in 0 until DAYS) {
        if (year.order[day] != '1') continue
        comparedDays++
        for (field in 0 until FIELD_COUNT) {
          val index = day * FIELD_COUNT + field
          val hours = year.hours[index]
          if (!withinOneSecond(hours + DRIFT_HOURS, recorded[i][index])) driftMismatches++
          if (!withinOneSecond(hours + 2.0 / SECONDS_PER_HOUR, recorded[i][index])) shiftMismatches[field]++
          if (!hours.isNaN()) expectedShiftMismatches[field]++
        }
      }
    }
    println(
      "HIGH_LATITUDE_BASELINE tolerance compared city-days=$comparedDays drift 1e-9 h mismatches=$driftMismatches " +
        "2 s shift mismatches per field " + FIELD_NAMES.indices.joinToString { "${FIELD_NAMES[it]}=${shiftMismatches[it]}" },
    )

    assertTrue(comparedDays > 0, "no city-day was compared")
    assertEquals(0, driftMismatches, "a 1e-9 hour shift must not be reported")
    assertEquals(expectedShiftMismatches.toList(), shiftMismatches.toList(), "a 2 second shift is reported on every day where the field is a number, fields ${FIELD_NAMES.toList()}")
  }

  @Test
  fun generateBaseline() {
    if (System.getenv("HIGH_LATITUDE_BASELINE") != "write") return

    val fixture = loadFixture()
    val out = StringBuilder(5_000_000)
    out.appendLine("{")
    out.appendLine("""  "generatedFrom": "prayer-times-mpp v0.2.2 calculation (the exact-digest baseline of 081d669 reproduced at 551b135) computed with replacesDaysThatDoNotWork = false, high-latitude-cities.json rows",""")
    out.appendLine("""  "year": 2026,""")
    out.appendLine("""  "days": $DAYS,""")
    out.appendLine("""  "seconds": "per day, the nine UtPrayerHours fields fajr, sunrise, duha, dhuhr, asr, sunset, maghrib, isha, tahajjud as whole seconds (hours x 3600, rounded), NaN as NaN; comma-separated, days in order, 9 values per day",""")
    out.appendLine("""  "order": "per day, 1 when the six board times were all present and strictly increasing, else 0",""")
    out.appendLine("""  "rows": [""")
    out.append(
      fixture.joinToString(",\n") { city ->
        val year = computeYear(city, replacesDaysThatDoNotWork = false)
        val seconds = year.hours.joinToString(",") { if (it.isNaN()) "NaN" else Math.round(it * SECONDS_PER_HOUR).toString() }
        """    {"id":"${city.id}","order":"${year.order}","seconds":"$seconds"}"""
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
   * Mirrors computePrayerTimesZoned: the calculator is built from the row, the day starts at local midnight.
   * [replacesDaysThatDoNotWork] false returns every day as computed at the city's own latitude (v0.2.2's calculation).
   */
  private fun computeYear(city: City, replacesDaysThatDoNotWork: Boolean = true): Year {
    val zone = TimeZone.of(city.zoneId)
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

  /** The match rule: a recorded NaN needs a NaN, any other recorded value needs hours within one second of it. */
  private fun withinOneSecond(hours: Double, recordedSeconds: Double): Boolean =
    if (recordedSeconds.isNaN()) hours.isNaN() else Math.abs(hours * SECONDS_PER_HOUR - recordedSeconds) <= 1.0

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
      Recorded(f.getValue("id"), f.getValue("order"), f.getValue("seconds").split(',').map { it.toDouble() }.toDoubleArray())
    }.also { rows ->
      rows.forEach {
        assertEquals(DAYS, it.order.length, "${it.id} order flags")
        assertEquals(DAYS * FIELD_COUNT, it.seconds.size, "${it.id} seconds")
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

  private class Recorded(val id: String, val order: String, val seconds: DoubleArray)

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
    const val DRIFT_HOURS = 1e-9
    val FIELD_NAMES = listOf("fajr", "sunrise", "duha", "dhuhr", "asr", "sunset", "maghrib", "isha", "tahajjud")
    val FIELD = Regex(""""(\w+)":("(?:[^"\\]++|\\.)*+"|[^,}]+)""")
  }
}
