package prayertimes.prayertimes

import kotlinx.datetime.*
import prayertimes.celestial.SolarPosition
import prayertimes.model.*
import kotlin.math.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class PrayerTimeCalculator(private val config: PrayerTimeConfig) {

  constructor(block: PrayerTimeConfig.() -> Unit) : this(PrayerTimeConfig().apply(block))

  // region variables
  private var params: MethodParams = config.methodParams
  private var asrJuristic: Int = config.asrJuristic        // Juristic method for Asr
  private var adjustHighLats: HighLatitudeMethod =
    config.adjustHighLats   // adjusting method for higher latitudes

  private var fajrMinutes: Double = config.adjustments?.fajr ?: config.fajrMinutes
  private var sunriseMinutes: Double = config.adjustments?.sunrise ?: config.sunriseMinutes
  private var dhuhrMinutes: Double = config.adjustments?.dhuhr ?: config.dhuhrMinutes      // minutes after mid-day for Dhuhr
  private var asrMinutes: Double = config.adjustments?.asr ?: config.asrMinutes
  private var maghribMinutes: Double = config.adjustments?.maghrib ?: config.maghribMinutes
  private var ishaMinutes: Double = config.adjustments?.isha ?: config.ishaMinutes

  private var latitude: Double = config.latitude       // latitude
  private var longitude: Double = config.longitude       // longitude
  // endregion


  private var countryCode: String? = config.countryCode
  private lateinit var cityName: String

  private var nearestLatitudeCalculator: PrayerTimeCalculator? = null

  /** False on a calculator that must return the day as computed at its own latitude, working or not. */
  internal var replacesDaysThatDoNotWork = true

  fun calcPrayerTimes(
    date: Instant,
    timeZone: TimeZone,
  ): UtPrayerHours {
    val middleOfDay = date.middleOfDay(timeZone)
    // The day's hours count from midnight at the place's longitude, as in PrayTimes: the zone only picks the date.
    val dataAndJulian = DateAndJulian(
      date = middleOfDay,
      timeZone = timeZone,
      jDate = julianDayAtMidnightUt(middleOfDay.toLocalDateTime(timeZone).date) - longitude / 360.0
    )
    initHighLatCalc()

    val times = computeDayTimes(dataAndJulian)
    if (!replacesDaysThatDoNotWork || times.boardWorks()) return times
    return nearestWorkingLatitudeTimes(date, timeZone) ?: times
  }

  /**
   * The same day computed at the nearest latitude toward the equator, along this longitude and on a
   * [WORKING_LATITUDE_STEP] grid, where the day works; every other setting stays this place's.
   * Null when no latitude short of the equator works.
   */
  private fun nearestWorkingLatitudeTimes(date: Instant, timeZone: TimeZone): UtPrayerHours? {
    val towardEquator = if (latitude >= 0) -1 else 1
    var steps = 1
    while (true) {
      val probeLatitude = latitude + towardEquator * steps * WORKING_LATITUDE_STEP
      if (probeLatitude * towardEquator > 0) return null
      val probe = PrayerTimeCalculator(config).also {
        it.latitude = probeLatitude
        it.replacesDaysThatDoNotWork = false
      }
      val times = probe.calcPrayerTimes(date, timeZone)
      if (times.boardWorks()) return times
      steps++
    }
  }

  /** A day works when Fajr, Sunrise, Dhuhr, Asr, Maghrib and Isha all exist and run in strict order to the minute. */
  private fun UtPrayerHours.boardWorks(): Boolean {
    val board = listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)
    if (board.any { it.isNaN() }) return false
    return board.map(::roundedMinute).zipWithNext().all { (a, b) -> a < b }
  }

  private fun getTahajjudTime(fajr: Double, isha: Double): Double {

    return isha + timeDiff(isha, fajr) / 3 * 2
  }

  /** The reference place gives regular times only: the extension runs once, on this place's times. */
  private fun initHighLatCalc() {
    if (adjustHighLats == HighLatitudeMethod.NearestLatitude) {
      nearestLatitudeCalculator = PrayerTimeCalculator(config).also {
        it.latitude = 45.0
        it.longitude = longitude
        it.adjustHighLats = HighLatitudeMethod.None
        it.params = params.copy(extension = null)
      }
    } else if (adjustHighLats == HighLatitudeMethod.MeccaTime) {
      nearestLatitudeCalculator = PrayerTimeCalculator(config).also {
        it.latitude = 21.3891
        it.longitude = 39.8579
        it.adjustHighLats = HighLatitudeMethod.None
        it.params = params.copy(extension = null)
      }
    }
  }


  //region Calculation Functions
  // References:
  // http://www.ummah.net/astronomy/saltime
  // http://aa.usno.navy.mil/faq/docs/SunApprox.html


  // compute declination angle of sun and equation of time
  private fun sunPosition(jd: Double): DoubleArray {
    return SolarPosition.declinationAndEqT(jd)
  }

  // compute equation of time
  private fun equationOfTime(jd: Double): Double {
    return sunPosition(jd)[1]
  }

  // compute declination angle of sun
  private fun sunDeclination(jd: Double): Double {
    return sunPosition(jd)[0]
  }

  // compute mid-day (Peshin, Zawal) time
  private fun computeMidDay(jDate: Double, t: Double): Double {
    val T = equationOfTime(jDate + t)
    return fixHour(12 - T)
  }

  // compute time for a given angle G
  private fun computeTime(jDate: Double, G: Double, t: Double): Double {
    val D = sunDeclination(jDate + t)
    val Z = computeMidDay(jDate, t)
    val V =
      1 / 15.0 * darccos((-dsin(G) - dsin(D) * dsin(latitude)) / (dcos(D) * dcos(latitude)))
    return Z + if (G > 90) -V else V
  }

  // compute the time of Asr
  // Shafii: step=1, Hanafi: step=2
  private fun computeAsr(jDate: Double, step: Int, t: Double): Double {
    val D = sunDeclination(jDate + t)
    val G = -darccot(step + dtan(abs(latitude - D)))
    return computeTime(jDate, G, t)
  }

  //endregion

  //region Compute Prayer Times

  // compute prayer times at given julian timestamp
  private fun computeTimes(dataAndJulian: DateAndJulian, times: DoubleArray): UtPrayerHours {
    val t = dayPortion(times)

    val tSunrise = computeTime(dataAndJulian.jDate, 180 - 0.833, t[1])
    val tSunset = computeTime(dataAndJulian.jDate, 0.833, t[4])
    val tDhuhr = computeMidDay(dataAndJulian.jDate, t[2]) + 0.0833 //5 minutes after zawal
    val tDuha = tSunrise + timeDiff(tSunrise, tDhuhr) / 4 //3

    val tMaghrib = computeTime(dataAndJulian.jDate, params.maghribValue, t[5])
    val tFajr = computeTime(dataAndJulian.jDate, 180 - params.fajrValue, t[0])
    val tAsr = computeAsr(dataAndJulian.jDate, asrJuristic, t[3])
    val tIsha = computeTime(dataAndJulian.jDate, params.ishaValue, t[6])

    return UtPrayerHours(
      dataAndJulian.date,
      tFajr,
      tSunrise,
      tDuha,
      tDhuhr,
      tAsr,
      tSunset,
      tMaghrib,
      tIsha,
      0.0
    )

  }

  // compute prayer times at given julian timestamp
  private fun computeDayTimes(dataAndJulian: DateAndJulian): UtPrayerHours {
    val times = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0, 18.0) //default times

    val prayerTimes = computeTimes(dataAndJulian, times)

    return adjustTimes(dataAndJulian, prayerTimes)
  }


  // adjust times in a prayer time array
  private fun adjustTimes(dataInfo: DateAndJulian, times: UtPrayerHours): UtPrayerHours {

    // The zone is not an input to the astronomy. What the sun does depends on the date and the
    // meridian; what a clock reads depends on the zone, and that belongs at rendering (prayertimes-cj5).
    val tzShift = -longitude / 15
    times.fajr += tzShift
    times.sunrise += tzShift
    times.duha += tzShift
    times.dhuhr += tzShift
    times.asr += tzShift
    times.sunset += tzShift
    times.maghrib += tzShift
    times.isha += tzShift
    times.tahajjud += tzShift

    if (params.maghribMethod == CalcMethod.Minutes) {
      times.maghrib = times.sunset + params.maghribValue / 60
    }

    // fajr alkhorazmiy
    if (params.fajrMethod == CalcMethod.Minutes) {
      times.fajr = times.sunrise + params.fajrValue / 60
    }

    // Asr  alkhorazmiy
    if (params.asrMethod == CalcMethod.Minutes) {
      times.asr = times.maghrib + params.asrValue / 60
    }

    // Isha  alkhorazmiy
    if (params.ishaMethod == CalcMethod.Minutes) {
      times.isha = times.maghrib + params.ishaValue / 60
    }

    // The high-latitude step measures from the sunrise as computed, not as published.
    val trueSunrise = times.sunrise

    //add minutes
    times.fajr += fajrMinutes / 60
    times.sunrise += sunriseMinutes / 60
    times.dhuhr += dhuhrMinutes / 60
    times.asr += asrMinutes / 60
    times.maghrib += maghribMinutes / 60
    times.isha += ishaMinutes / 60

    if (adjustHighLats != HighLatitudeMethod.None)
      adjustHighLatTimes(adjustHighLats, dataInfo, times, trueSunrise)
    else if (times.fajr.isNaN() || times.isha.isNaN()) {
      adjustHighLats = defaultHighLatitudeMethod(countryCode, latitude, longitude)
      initHighLatCalc()
      adjustHighLatTimes(adjustHighLats, dataInfo, times, trueSunrise)
    }

    val extension = methodExtension(params.extension) ?: return addTahajjudTime(times)
    val sun = SunData(
      trueSunrise = trueSunrise,
      trueSunset = times.sunset,
      nightLength = timeDiff(times.sunset, trueSunrise),
      timeBelowHorizonAfterSunset = { degrees -> computeTime(dataInfo.jDate, degrees, EVENING_DAY_PORTION) + tzShift },
    )
    val input = ExtensionInput(
      date = dataInfo.date.toLocalDateTime(dataInfo.timeZone).date,
      latitude = latitude,
      longitude = longitude,
      methodParams = params,
      highLatitudeMethod = config.adjustHighLats,
      sun = sun,
      times = times,
    )
    return addTahajjudTime(extension.apply(input))
  }

  private fun addTahajjudTime(times: UtPrayerHours): UtPrayerHours {

    times.tahajjud = getTahajjudTime(times.fajr, times.isha)

    return times
  }


  // adjust fajr, isha and maghrib for locations in higher latitudes; the night runs from sunset to trueSunrise
  private fun adjustHighLatTimes(
    method: HighLatitudeMethod,
    dateInfo: DateAndJulian,
    times: UtPrayerHours,
    trueSunrise: Double,
  ): UtPrayerHours {
    when (method) {
      HighLatitudeMethod.None -> throw Exception("is not supported")
      HighLatitudeMethod.OneThird,
      HighLatitudeMethod.OneSeventh,
      HighLatitudeMethod.Midnight,
      HighLatitudeMethod.AngleBased,
      -> {

        val nightTime = timeDiff(times.sunset, trueSunrise) // sunset to sunrise

        // adjust fajr
        val fajrDiff = nightPortion(dateInfo, params.fajrValue, TimeName.Fajr) * nightTime
        if (params.fajrMethod == CalcMethod.Angle
          && (times.fajr.isNaN() || timeDiff(times.fajr, trueSunrise) > fajrDiff)
        ) {
          times.fajr = trueSunrise - fajrDiff
        }

        // adjust isha
        val ishaAngle =
          if (params.ishaMethod == CalcMethod.Angle) params.ishaValue else 18.0
        val ishaDiff = nightPortion(dateInfo, ishaAngle, TimeName.Isha) * nightTime
        if (params.ishaMethod == CalcMethod.Angle
          && (times.isha.isNaN() || timeDiff(times.sunset, times.isha) > ishaDiff)
        ) {
          times.isha = times.sunset + ishaDiff
        }
        // adjust maghrib
        val maghribAngle =
          if (params.maghribMethod == CalcMethod.Angle) params.maghribValue else 4.0
        val maghribDiff = nightPortion(dateInfo, maghribAngle, TimeName.Maghrib) * nightTime
        if (times.maghrib.isNaN() || timeDiff(times.sunset, times.maghrib) > maghribDiff) {
          times.maghrib = times.sunset + maghribDiff
        }

      }
      HighLatitudeMethod.MeccaTime,
      HighLatitudeMethod.NearestLatitude,
      -> {
        val modTimes = nearestLatitudeCalculator!!.calcPrayerTimes(dateInfo.date, dateInfo.timeZone)

        val fajrProp = (modTimes.sunrise - modTimes.fajr) / (modTimes.sunset - modTimes.sunrise)
        val fajrDiff = (times.sunset - trueSunrise) * fajrProp
        times.fajr = trueSunrise - fajrDiff

        val ishaProp = (modTimes.isha - modTimes.sunset) / (modTimes.sunset - modTimes.sunrise)
        val ishaDiff = (times.sunset - trueSunrise) * ishaProp
        times.isha = times.sunset + ishaDiff
      }
    }

    return times
  }


  // the night portion used for adjusting times in higher latitudes
  private fun nightPortion(dateInfo: DateAndJulian, angle: Double, time: TimeName): Double {
    return when (adjustHighLats) {
      HighLatitudeMethod.AngleBased -> 1.0 / 60 * angle
      HighLatitudeMethod.Midnight -> 1.0 / 2.0
      HighLatitudeMethod.OneThird -> 1.0 / 3.0
      HighLatitudeMethod.OneSeventh -> 1.0 / 7.0
      HighLatitudeMethod.NearestLatitude,
      HighLatitudeMethod.MeccaTime,
      -> {
        val times = nearestLatitudeCalculator!!.calcPrayerTimes(dateInfo.date, dateInfo.timeZone)
        val nightLength = timeDiff(times.sunset, times.sunrise)
        val fajrLength = timeDiff(times.fajr, times.sunrise)
        val ishaLength = timeDiff(times.maghrib, times.isha)
        when (time) {
          TimeName.Fajr -> fajrLength / nightLength
          TimeName.Isha -> ishaLength / nightLength
          else -> throw Throwable("not supported")
        }
      }
      else -> 0.0
    }
  }


  // convert hours to day portions
  private fun dayPortion(times: DoubleArray): DoubleArray {
    for (i in 0..6)
      times[i] /= 24.0
    return times
  }
  //endregion

  // region Misc Functions
  // compute the difference between two times
  private fun timeDiff(time1: Int, time2: Int): Double {
    return fixHour((time2 - time1).toDouble())
  }

  private fun timeDiff(time1: Double, time2: Double): Double {
    return fixHour(time2 - time1)
  }

  //endregion

  companion object {

    /** Degrees of latitude between the places tried, toward the equator, for a day that does not work. */
    internal const val WORKING_LATITUDE_STEP = 0.1

    /** The day portion the evening times (sunset, Maghrib, Isha) are computed at. */
    private const val EVENING_DAY_PORTION = 18.0 / 24

    fun getStartYear(sex: Int): Int {
      val years = intArrayOf(12, 9)
      return years[sex]
    }


    fun calcStartOfDay(dateTime: LocalDateTime): LocalDateTime {
      return LocalDateTime(dateTime.year, dateTime.month, dateTime.day, 0, 0)
    }


    fun julianDate(year: Int, month: Int, day: Int): Double {
      val A = floor((year / 100).toDouble())
      val B = floor(A / 4)
      val C = 2 - A + B
      val Dd = day.toDouble()
      val Ee = floor(365.25 * (year + 4716))
      val F = floor(30.6001 * (month + 1))

      return C + Dd + Ee + F - 1524.5

    }

    private const val UNIX_EPOCH_JULIAN_DAY = 2440587.5

    /** The Julian day at 0h UT of [date]. */
    private fun julianDayAtMidnightUt(date: LocalDate): Double = UNIX_EPOCH_JULIAN_DAY + date.toEpochDays().toDouble()

    // Gregorian Calendar adopted Oct. 15, 1582 (2299161)
    private const val JGREG = 15 + 31 * (10 + 12 * 1582)

    private const val HALF_SECOND = 0.5

    fun fromJulian(jDate: Double): LocalDateTime {
      val julian = jDate + HALF_SECOND / 86400.0
      var ja = julian.toInt()
      if (ja >= JGREG) {
        val jalpha = (((ja - 1867216) - 0.25) / 36524.25).toInt()
        ja = ja + 1 + jalpha - jalpha / 4
      }

      val jb = ja + 1524
      val jc = (6680.0 + ((jb - 2439870) - 122.1) / 365.25).toInt()
      val jd = 365 * jc + jc / 4
      val je = ((jb - jd) / 30.6001).toInt()
      val day = jb - jd - (30.6001 * je).toInt()
      var month = je - 1
      if (month > 12)
        month -= 12
      var year = jc - 4715
      if (month > 2)
        year--
      if (year <= 0)
        year--

      return LocalDateTime(year, month, day, 0, 0)
    }


    // region Trigonometric Functions
    // degree sin
    private fun dsin(d: Double): Double {
      return sin(dtr(d))
    }

    // degree cos
    private fun dcos(d: Double): Double {
      return cos(dtr(d))
    }

    // degree tan
    private fun dtan(d: Double): Double {
      return tan(dtr(d))
    }

    // degree arcsin
    private fun darcsin(x: Double): Double {
      return rtd(asin(x))
    }

    // degree arccos
    private fun darccos(x: Double): Double {
      return rtd(acos(x))
    }

    // degree arctan
    private fun darctan(x: Double): Double {
      return rtd(atan(x))
    }

    // degree arctan2
    private fun darctan2(y: Double, x: Double): Double {
      return rtd(atan2(y, x))
    }

    // degree arccot
    private fun darccot(x: Double): Double {
      return rtd(atan(1 / x))
    }

    // degree to radian
    private fun dtr(d: Double): Double {
      return d * PI / 180.0
    }

    // radian to degree
    private fun rtd(r: Double): Double {
      return r * 180.0 / PI
    }

    // range reduce angle in degrees.
    private fun fixAngle(a: Double): Double {
      var a = a
      a -= 360.0 * floor(a / 360.0)
      a = if (a < 0) a + 360.0 else a
      return a
    }

    // range reduce hours to 0..23
    internal fun fixHour(a: Double): Double {
      var a = a
      a -= 24.0 * floor(a / 24.0)
      a = if (a < 0) a + 24.0 else a
      return a
    }
    // endregion
  }
}


@OptIn(ExperimentalTime::class)
fun UtPrayerHours.convertToDate(timeZone: TimeZone): PrayerTimes {
  val prayerTimes = PrayerTimes(timeZone = timeZone)
  val hours = toList()
  val millis = toEpochMillis(timeZone)
  val iTimesArray = prayerTimes.toList()

  for (i in iTimesArray.indices) {
    iTimesArray[i].time = if (hours[i].time.isNaN()) date else Instant.fromEpochMilliseconds(millis[i].toLong())
  }

  return prayerTimes.apply { fromList(iTimesArray) }
}

/**
 * Epoch milliseconds of each time, in [IPrayerTimes.toList] order: the minute the board shows, counted from 0h UT
 * of the place's calendar day in [timeZone] and not wrapped into [0,24); a NaN time is the epoch millisecond of [UtPrayerHours.date].
 * Doubles hold these values exactly, and on JS they avoid the Long arithmetic Kotlin emulates there.
 */
internal fun UtPrayerHours.toEpochMillis(timeZone: TimeZone): DoubleArray {
  val utcDayStart = date.toLocalDateTime(timeZone).date.toEpochDays().toDouble() * TimeUtils.DAY
  fun epochMillis(hours: Double): Double =
    if (hours.isNaN()) date.toEpochMilliseconds().toDouble()
    else utcDayStart + roundedMinute(hours) * TimeUtils.MINUTE
  return doubleArrayOf(
    epochMillis(fajr),
    epochMillis(sunrise),
    epochMillis(duha),
    epochMillis(dhuhr),
    epochMillis(asr),
    epochMillis(sunset),
    epochMillis(maghrib),
    epochMillis(isha),
    epochMillis(tahajjud),
  )
}


@OptIn(ExperimentalTime::class)
fun UtPrayerHours.convertToLocalDateTime(timeZone: TimeZone): LocalPrayerTimes {
  val date = this.date
  val localDate = date.toLocalDateTime(timeZone)
  val utcDayStart = localDate.date.atStartOfDayIn(TimeZone.UTC)
  val prayerTimes = LocalPrayerTimes(
    date = date,
    fajr = localDate,
    sunrise = localDate,
    duha = localDate,
    dhuhr = localDate,
    asr = localDate,
    sunset = localDate,
    maghrib = localDate,
    isha = localDate,
    tahajjud = localDate,
  )

  val dTimesArray = this.toList()
  val iTimesArray = prayerTimes.toList()

  for (i in dTimesArray.indices) {
    val doubleTime = dTimesArray[i]
    val instantTime = iTimesArray[i]
    instantTime.time = if (doubleTime.time.isNaN()) {
      date.toLocalDateTime(timeZone)
    } else {
      val minutes = roundedMinute(doubleTime.time).toLong()
      utcDayStart.plus(minutes.minutes).toLocalDateTime(timeZone)
    }
  }

  return prayerTimes.apply { fromList(iTimesArray) }
}

/** Minutes since the UT day start, rounded the way the board shows a time. */
private fun roundedMinute(hours: Double): Double = floor((hours + 0.5 / 60) * 60)
