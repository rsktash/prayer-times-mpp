package prayertimes

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import prayertimes.model.HighLatitudeMethod
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.PrayerTimes
import prayertimes.prayertimes.convertToDate
import kotlin.test.Ignore
import kotlin.test.Test

// Records reference-vectors.json from the current calculation, printed between the markers; re-run it only at a
// calculator whose results are meant to be the new truth (remove @Ignore for that one run).
class GenerateReferenceVectors {
  @Ignore
  @Test
  fun generateReferenceVectors() {
    val output = StringBuilder(2_500_000)
    output.appendLine("{")
    output.appendLine("""  "generatedFrom": "prayer-times-mpp@$GENERATING_VERSION",""")
    output.appendLine("""  "kotlinxDatetime": "0.8.0",""")
    output.appendLine("""  "windowStart": "$WINDOW_START",""")
    output.appendLine("""  "days": $DAYS,""")
    output.appendLine("""  "note": "$NOTE",""")
    output.appendLine("""  "rows": [""")

    var rowCount = 0
    PLACES.forEach { place ->
      val zone = TimeZone.of(place.zone)
      assertExpectedTransitionCount(place, zone)

      repeat(DAYS) { dayIndex ->
        val date = WINDOW_START.plus(dayIndex, DateTimeUnit.DAY)
        val dayStart = date.atStartOfDayIn(zone)
        val calculator = PrayerTimeCalculator {
          latitude = place.latitude
          longitude = place.longitude
          countryCode = place.countryCode
          asrJuristic = 2
          adjustHighLats = HighLatitudeMethod.None
        }
        val times = calculator.calcPrayerTimes(dayStart, zone).convertToDate(zone)

        if (rowCount > 0) output.appendLine(",")
        appendRow(output, place, date, times)
        rowCount++
      }
    }

    output.appendLine()
    output.appendLine("  ]")
    output.appendLine("}")

    println("REFERENCE_VECTOR_ROWS=$rowCount")
    println(BEGIN_MARKER)
    print(output)
    println(END_MARKER)
  }

  private fun assertExpectedTransitionCount(place: Place, zone: TimeZone) {
    var changes = 0
    var previous = zone.offsetAt(WINDOW_START.atStartOfDayIn(zone)).totalSeconds
    for (dayIndex in 1 until DAYS) {
      val dayStart = WINDOW_START.plus(dayIndex, DateTimeUnit.DAY).atStartOfDayIn(zone)
      val current = zone.offsetAt(dayStart).totalSeconds
      if (current != previous) {
        changes++
        previous = current
      }
    }

    if (place.zone in FIXED_OFFSET_ZONES) {
      require(changes == 0) {
        "${place.zone}: expected NO transitions, saw $changes"
      }
    } else {
      require(changes >= 2) {
        "${place.zone}: expected >=2 transitions in the window, saw $changes"
      }
    }
    println("TRANSITION_ASSERTION ${place.zone} changes=$changes")
  }

  private fun appendRow(
    output: StringBuilder,
    place: Place,
    date: LocalDate,
    times: PrayerTimes,
  ) {
    output.append("    {")
    output.append(""""placeId":"${place.id}",""")
    output.append(""""latitude":${place.latitude},""")
    output.append(""""longitude":${place.longitude},""")
    output.append(""""zoneId":"${place.zone}",""")
    output.append(""""countryCode":"${place.countryCode}",""")
    output.append(""""date":"$date",""")
    output.append(""""fajr":${times.fajr.toEpochMilliseconds()},""")
    output.append(""""sunrise":${times.sunrise.toEpochMilliseconds()},""")
    output.append(""""duha":${times.duha.toEpochMilliseconds()},""")
    output.append(""""dhuhr":${times.dhuhr.toEpochMilliseconds()},""")
    output.append(""""asr":${times.asr.toEpochMilliseconds()},""")
    output.append(""""sunset":${times.sunset.toEpochMilliseconds()},""")
    output.append(""""maghrib":${times.maghrib.toEpochMilliseconds()},""")
    output.append(""""isha":${times.isha.toEpochMilliseconds()},""")
    output.append(""""tahajjud":${times.tahajjud.toEpochMilliseconds()}""")
    output.append("}")
  }

  private data class Place(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val zone: String,
    val countryCode: String,
  )

  companion object {
    private const val GENERATING_VERSION = "0.2.4"
    private const val DAYS = 400
    private const val NOTE =
      "Self-baseline recorded from the calculation that starts each day at midnight at the place's longitude. Not an independent reference."
    private const val BEGIN_MARKER = "REFERENCE_VECTORS_BEGIN"
    private const val END_MARKER = "REFERENCE_VECTORS_END"

    private val WINDOW_START = LocalDate(2026, 1, 1)

    private val FIXED_OFFSET_ZONES = setOf(
      "Asia/Tashkent",
      "Europe/Istanbul",
      "Asia/Riyadh",
      "Asia/Almaty",
    )

    private val PLACES = listOf(
      Place("tashkent", 41.31, 69.24, "Asia/Tashkent", "UZ"),
      Place("istanbul", 41.01, 28.98, "Europe/Istanbul", "TR"),
      Place("berlin", 52.52, 13.40, "Europe/Berlin", "DE"),
      Place("newyork", 40.71, -74.01, "America/New_York", "US"),
      Place("london", 51.51, -0.13, "Europe/London", "GB"),
      Place("cairo", 30.04, 31.24, "Africa/Cairo", "EG"),
      Place("beirut", 33.89, 35.50, "Asia/Beirut", "LB"),
      Place("santiago", -33.45, -70.67, "America/Santiago", "CL"),
      Place("sydney", -33.87, 151.21, "Australia/Sydney", "AU"),
      Place("oslo", 59.91, 10.75, "Europe/Oslo", "NO"),
      Place("almaty", 43.24, 76.89, "Asia/Almaty", "KZ"),
      Place("mecca", 21.42, 39.83, "Asia/Riyadh", "SA"),
    )
  }
}
