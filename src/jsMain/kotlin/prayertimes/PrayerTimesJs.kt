@file:OptIn(ExperimentalJsExport::class)

package prayertimes

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDate
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import prayertimes.model.HighLatitudeMethod
import prayertimes.hijri.HijriCorrection
import prayertimes.hijri.HijriDate
import prayertimes.hijri.HijriMonthStart
import prayertimes.hijri.correctedHijriDate as convertWithCorrection
import prayertimes.hijri.hijriCorrection as makeHijriCorrection
import prayertimes.hijri.hijriCorrectionHolds as correctionHolds
import prayertimes.hijri.hijriCorrectionToKeep as correctionToKeep
import prayertimes.hijri.hijriDate as convertHijriDate
import prayertimes.hijri.isHijriDateExpected as hijriDateIsExpected
import prayertimes.hijri.UmmAlQura
import prayertimes.prayertimes.CalcMethod
import prayertimes.prayertimes.MethodParams
import prayertimes.prayertimes.PrayerTimeCalculator
import prayertimes.prayertimes.toEpochMillis
import prayertimes.celestial.moonPosition as moonPositionCore
import prayertimes.celestial.qiblaBearing as qiblaBearingCore
import prayertimes.celestial.sunPosition as sunPositionCore
import prayertimes.celestial.usableBodies as usableBodiesCore
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport
import kotlin.js.console

/**
 * TypeScript-facing facade for the prayer-times math. Kotlin/JS only exports `@JsExport`
 * declarations, and the native API takes `kotlinx-datetime` types that don't cross the JS
 * boundary cleanly — so this facade speaks pure primitives. Maven consumers keep using the
 * native API directly.
 */

/**
 * Prayer times as hours-of-day (0.0..24.0) in the requested fixed UTC offset, which cannot
 * express daylight-saving changes.
 */
@JsExport
class PrayerTimesJs(
  val fajr: Double,
  val sunrise: Double,
  val dhuhr: Double,
  val asr: Double,
  val maghrib: Double,
  val isha: Double,
  val tahajjud: Double,
)

/**
 * Calculation parameters — a primitive mirror of the native `MethodParams`, so methods can
 * be built dynamically from TS (e.g. loaded per-region from a DB). For each prayer,
 * `isAngle = true` means the value is a twilight angle in degrees; `false` means a fixed
 * offset in minutes from the reference time.
 */
@JsExport
class MethodParamsJs(
  val fajrIsAngle: Boolean,
  val fajrValue: Double,
  val asrIsAngle: Boolean,
  val asrValue: Int,
  val maghribIsAngle: Boolean,
  val maghribValue: Double,
  val ishaIsAngle: Boolean,
  val ishaValue: Double,
) {
  /** The methods file's "extension" name, passed through unchanged; null = none, an unknown name is ignored. */
  var extension: String? = null
}

/**
 * Full calculation config — a primitive mirror of the native `PrayerTimeConfig`. Construct
 * with the required geo/time fields, then set only the optional properties you need.
 *
 * @param timeZoneOffsetSeconds offset east of UTC, in seconds (e.g. GMT+5 = 18000).
 * @deprecated Removed in 1.0. A fixed UTC offset cannot express daylight saving; use
 * [PrayerTimeConfigJsZoned] with an IANA zone id.
 */
@JsExport
class PrayerTimeConfigJs(
  var latitude: Double,
  var longitude: Double,
  var timeZoneOffsetSeconds: Int,
) {
  /** Calculation method — from [methodParamsPreset] or built directly. Defaults to "default". */
  var methodParams: MethodParamsJs = MethodParams.Default.toJs()

  /** Asr juristic method: 1 = Shafi'i (standard), 2 = Hanafi. */
  var asrJuristic: Int = 2

  /**
   * High-latitude twilight adjustment, one of (case-insensitive): "none", "nearestLatitude",
   * "meccaTime", "midnight", "oneThird", "oneSeventh", "angleBased". Unknown -> "none".
   */
  var highLatitudeMethod: String = "none"

  /** ISO country code; used only for the high-latitude fallback. */
  var countryCode: String? = null

  // Per-prayer fine adjustments, in minutes.
  var fajrMinutes: Double = 0.0
  var sunriseMinutes: Double = 0.0
  var dhuhrMinutes: Double = 0.0
  var asrMinutes: Double = 0.0
  var maghribMinutes: Double = 0.0
  var ishaMinutes: Double = 0.0
}

/** Prayer times as epoch milliseconds (UTC). Format with Intl/Temporal in the requested zone. */
@JsExport
class PrayerTimesJsInstants(
  val fajr: Double,
  val sunrise: Double,
  val duha: Double,
  val dhuhr: Double,
  val asr: Double,
  val sunset: Double,
  val maghrib: Double,
  val isha: Double,
  val tahajjud: Double,
)

/**
 * Calculation config keyed by an IANA zone id ("Africa/Cairo"), which — unlike a fixed offset —
 * can express a zone whose offset changes during the year.
 */
@JsExport
class PrayerTimeConfigJsZoned(
  var latitude: Double,
  var longitude: Double,
  var zoneId: String,
) {
  /** Calculation method — from [methodParamsPreset] or built directly. Defaults to "default". */
  var methodParams: MethodParamsJs = MethodParams.Default.toJs()

  /** Asr juristic method: 1 = Shafi'i (standard), 2 = Hanafi. */
  var asrJuristic: Int = 2

  /**
   * High-latitude twilight adjustment, one of (case-insensitive): "none", "nearestLatitude",
   * "meccaTime", "midnight", "oneThird", "oneSeventh", "angleBased". Unknown -> "none".
   */
  var highLatitudeMethod: String = "none"

  /** ISO country code; used only for the high-latitude fallback. */
  var countryCode: String? = null

  // Per-prayer fine adjustments, in minutes.
  var fajrMinutes: Double = 0.0
  var sunriseMinutes: Double = 0.0
  var dhuhrMinutes: Double = 0.0
  var asrMinutes: Double = 0.0
  var maghribMinutes: Double = 0.0
  var ishaMinutes: Double = 0.0
}

private fun calcMethod(isAngle: Boolean): CalcMethod =
  if (isAngle) CalcMethod.Angle else CalcMethod.Minutes

private fun MethodParamsJs.toCommon(): MethodParams = MethodParams(
  fajrMethod = calcMethod(fajrIsAngle), fajrValue = fajrValue,
  asrMethod = calcMethod(asrIsAngle), asrValue = asrValue,
  maghribMethod = calcMethod(maghribIsAngle), maghribValue = maghribValue,
  ishaMethod = calcMethod(ishaIsAngle), ishaValue = ishaValue,
  extension = extension,
)

private fun MethodParams.toJs(): MethodParamsJs = MethodParamsJs(
  fajrIsAngle = fajrMethod == CalcMethod.Angle, fajrValue = fajrValue,
  asrIsAngle = asrMethod == CalcMethod.Angle, asrValue = asrValue,
  maghribIsAngle = maghribMethod == CalcMethod.Angle, maghribValue = maghribValue,
  ishaIsAngle = ishaMethod == CalcMethod.Angle, ishaValue = ishaValue,
).also { it.extension = extension }

private fun highLatitude(name: String): HighLatitudeMethod = when (name.lowercase()) {
  "nearestlatitude" -> HighLatitudeMethod.NearestLatitude
  "meccatime" -> HighLatitudeMethod.MeccaTime
  "midnight" -> HighLatitudeMethod.Midnight
  "onethird" -> HighLatitudeMethod.OneThird
  "oneseventh" -> HighLatitudeMethod.OneSeventh
  "anglebased" -> HighLatitudeMethod.AngleBased
  else -> HighLatitudeMethod.None
}

/**
 * Built-in calculation-method presets as a starting point. `name` is one of
 * "default", "isna", "umd" (case-insensitive); unknown -> "default". Use the returned
 * object as-is or tweak it for a custom method.
 */
@JsExport
fun methodParamsPreset(name: String): MethodParamsJs = when (name.lowercase()) {
  "isna" -> MethodParams.ISNA
  "umd" -> MethodParams.UMD
  else -> MethodParams.Default
}.toJs()

private var deprecationWarned = false

private fun warnOffsetApiDeprecated() {
  if (deprecationWarned) return
  deprecationWarned = true
  console.warn(
    "@rsktash/prayer-times: PrayerTimeConfigJs takes a fixed UTC offset, which cannot express " +
      "daylight saving. Use PrayerTimeConfigJsZoned with an IANA zone id. Removed in 1.0.",
  )
}

/**
 * Compute prayer times for a given date from a full config object.
 *
 * @deprecated Removed in 1.0. This renders hours in a fixed UTC offset, which cannot express
 * daylight saving; use [computePrayerTimesZoned] with [PrayerTimeConfigJsZoned]. The legacy
 * fixed-offset path deliberately transforms raw UT hours arithmetically instead of using the
 * instant pipeline, which rounds to whole minutes.
 */
@JsExport
fun computePrayerTimes(config: PrayerTimeConfigJs, year: Int, month: Int, day: Int): PrayerTimesJs {
  warnOffsetApiDeprecated()
  ensureTimeZoneDatabase()
  val tz = FixedOffsetTimeZone(UtcOffset(seconds = config.timeZoneOffsetSeconds))
  val date = LocalDateTime(year, month, day, 0, 0).toInstant(tz)
  val calc = PrayerTimeCalculator {
    latitude = config.latitude
    longitude = config.longitude
    asrJuristic = config.asrJuristic
    methodParams = config.methodParams.toCommon()
    adjustHighLats = highLatitude(config.highLatitudeMethod)
    countryCode = config.countryCode
    fajrMinutes = config.fajrMinutes
    sunriseMinutes = config.sunriseMinutes
    dhuhrMinutes = config.dhuhrMinutes
    asrMinutes = config.asrMinutes
    maghribMinutes = config.maghribMinutes
    ishaMinutes = config.ishaMinutes
  }
  val t = calc.calcPrayerTimes(date, tz)
  val offsetHours = config.timeZoneOffsetSeconds / 3600.0
  // This legacy path deliberately avoids the instant pipeline because it rounds to whole minutes.
  // Wrapping is correct for hours-of-day (including tahajjud ~2.08 after midnight); cj5.14 instead
  // incorrectly wrapped an instant's date.
  fun legacyHours(rawUtHours: Double): Double =
    PrayerTimeCalculator.fixHour(rawUtHours + offsetHours)
  return PrayerTimesJs(
    legacyHours(t.fajr),
    legacyHours(t.sunrise),
    legacyHours(t.dhuhr),
    legacyHours(t.asr),
    legacyHours(t.maghrib),
    legacyHours(t.isha),
    legacyHours(t.tahajjud),
  )
}

/** Compute prayer instants for a local date in an IANA time zone. */
@JsExport
fun computePrayerTimesZoned(
  config: PrayerTimeConfigJsZoned,
  year: Int,
  month: Int,
  day: Int,
): PrayerTimesJsInstants {
  ensureTimeZoneDatabase()
  val tz = runCatching { TimeZone.of(config.zoneId) }.getOrElse {
    throw IllegalArgumentException("Unknown IANA time zone id: '${config.zoneId}'")
  }
  val date = LocalDateTime(year, month, day, 0, 0).toInstant(tz)
  val calc = PrayerTimeCalculator {
    latitude = config.latitude
    longitude = config.longitude
    asrJuristic = config.asrJuristic
    methodParams = config.methodParams.toCommon()
    adjustHighLats = highLatitude(config.highLatitudeMethod)
    countryCode = config.countryCode
    fajrMinutes = config.fajrMinutes
    sunriseMinutes = config.sunriseMinutes
    dhuhrMinutes = config.dhuhrMinutes
    asrMinutes = config.asrMinutes
    maghribMinutes = config.maghribMinutes
    ishaMinutes = config.ishaMinutes
  }
  val t = calc.calcPrayerTimes(date, tz).toEpochMillis(tz)
  return PrayerTimesJsInstants(t[0], t[1], t[2], t[3], t[4], t[5], t[6], t[7], t[8])
}

/**
 * A Hijri date; [dayOfWeek] is ISO (1 = Monday .. 7 = Sunday). [holiday] is the
 * `HijriHoliday` entry name the app's calendar (`HijriDateInfo`) gives this date, or null.
 * [confirmed] is true when the authority announced the first day of the date's month;
 * [gregorianToHijri] never gives true.
 */
@JsExport
class HijriDateJs(
  val year: Int,
  val month: Int,
  val day: Int,
  val dayOfWeek: Int,
  val holiday: String?,
  val confirmed: Boolean = false,
)

/** An authority's published day 1 of one Hijri month; [gregorian] is the civil day it began, `YYYY-MM-DD`. */
@JsExport
class HijriMonthStartJs(val year: Int, val month: Int, val gregorian: String)

/**
 * Convert a proleptic-Gregorian date to the Umm al-Qura (official Saudi) Hijri date.
 * Identical to the native/Android result. Valid for Gregorian dates within 1300..1600 AH
 * (~1882..2174 CE); throws outside that range. Returns the CIVIL date — declared Ramadan/Eid
 * may differ by a day after a crescent sighting.
 */
@JsExport
fun gregorianToHijri(year: Int, month: Int, day: Int): HijriDateJs =
  UmmAlQura.fromGregorian(year, month, day).toJs()

/**
 * The Hijri date of the civil day [year]-[month]-[day] under an authority's announced [monthStarts]
 * (at most one per Hijri month; empty = none) and the person's own [shift] in days: the same
 * conversion the apps run. The weekday is that of the civil day.
 */
@JsExport
fun hijriDate(year: Int, month: Int, day: Int, monthStarts: Array<HijriMonthStartJs>, shift: Int): HijriDateJs =
  convertHijriDate(LocalDate(year, month, day), monthStarts.toMonthStarts(), shift).toJs()

/**
 * A person's one-day correction of one Hijri month of one authority: the month begins a day earlier
 * ([shift] +1) or a day later (-1) than [firstDay] (`YYYY-MM-DD`), the day it began without the
 * correction; [published] tells whether the authority had announced that day. [authorityId] is null
 * for the calculated calendar; [madeOn] is the civil day it was made on, `YYYY-MM-DD`. To keep one,
 * store its fields and build it again from them.
 */
@JsExport
class HijriCorrectionJs(
  val authorityId: String?,
  val year: Int,
  val month: Int,
  val shift: Int,
  val firstDay: String,
  val published: Boolean,
  val madeOn: String,
)

/**
 * The correction a person makes on the civil day [year]-[month]-[day] by choosing [shift] (-1, 0 or
 * +1) under the authority [authorityId] (null = calculated) with its announced [monthStarts]; null
 * for 0. Its month is that day's own, but the next month for +1 on a month's last day or on the 29th
 * of 30, and for -1 on the 29th of 29.
 */
@JsExport
fun hijriCorrection(
  year: Int,
  month: Int,
  day: Int,
  monthStarts: Array<HijriMonthStartJs>,
  authorityId: String?,
  shift: Int,
): HijriCorrectionJs? =
  makeHijriCorrection(LocalDate(year, month, day), monthStarts.toMonthStarts(), authorityId, shift)?.toJs()

/**
 * The correction to keep in place of [kept] on the civil day [year]-[month]-[day], for a person who
 * now follows [authorityId] (null = calculated). Pass its announced [monthStarts] only once the table
 * of authorities is loaded and the followed authority is known from it, and null until then: [kept]
 * stays. With them, a correction of another authority is dropped, and with nothing kept [olderShift],
 * the -1 or +1 kept without a month (else 0), becomes a correction made on that day; then store the
 * result and delete the older shift. A correction that no longer holds is not dropped for that.
 */
@JsExport
fun hijriCorrectionToKeep(
  kept: HijriCorrectionJs?,
  olderShift: Int,
  year: Int,
  month: Int,
  day: Int,
  monthStarts: Array<HijriMonthStartJs>?,
  authorityId: String?,
): HijriCorrectionJs? =
  correctionToKeep(kept?.toHijriCorrection(), olderShift, LocalDate(year, month, day), monthStarts?.toMonthStarts(), authorityId)
    ?.toJs()

/**
 * Whether [correction] still counts on the civil day [year]-[month]-[day] for a person who now
 * follows [authorityId] with its announced [monthStarts]. It has ended, and counts as 0, when
 * another authority is followed, when its month is over, and when the month's first day is announced
 * since or is no longer the day it corrected.
 */
@JsExport
fun hijriCorrectionHolds(
  correction: HijriCorrectionJs,
  year: Int,
  month: Int,
  day: Int,
  monthStarts: Array<HijriMonthStartJs>,
  authorityId: String?,
): Boolean =
  correctionHolds(correction.toHijriCorrection(), LocalDate(year, month, day), monthStarts.toMonthStarts(), authorityId)

/**
 * The Hijri date of the civil day [year]-[month]-[day] under an authority's announced [monthStarts]
 * and a person's [correction]; pass the correction only while [hijriCorrectionHolds], else null.
 * With null the result is [hijriDate]'s with shift 0. A 31st day is shown as a second 30th, and the
 * last day of a month left with 28 days as the 29th; the 29th on which a +1 was made, as the 30th.
 */
@JsExport
fun correctedHijriDate(
  year: Int,
  month: Int,
  day: Int,
  monthStarts: Array<HijriMonthStartJs>,
  correction: HijriCorrectionJs?,
): HijriDateJs =
  convertWithCorrection(LocalDate(year, month, day), monthStarts.toMonthStarts(), correction?.toHijriCorrection()).toJs()

private fun HijriDate.toJs() = HijriDateJs(year, month, day, dayOfWeek, getHoliday()?.name, confirmed)

private fun Array<HijriMonthStartJs>.toMonthStarts() =
  map { HijriMonthStart(it.year, it.month, LocalDate.parse(it.gregorian)) }

private fun HijriCorrection.toJs() =
  HijriCorrectionJs(authorityId, year, month, shift, firstDay.toString(), published, madeOn.toString())

private fun HijriCorrectionJs.toHijriCorrection() =
  HijriCorrection(authorityId, year, month, shift, LocalDate.parse(firstDay), published, LocalDate.parse(madeOn))

/**
 * Whether [date], a result of [hijriDate] or [correctedHijriDate], is only expected: the followed authority announces its
 * Hijri month ([announcedMonths], 1..12), the month's start is not yet published and the month has
 * not ended before [today], the asker's own date. The apps' rule.
 */
@JsExport
fun isHijriDateExpected(date: HijriDateJs, today: HijriDateJs, announcedMonths: Array<Int>): Boolean =
  hijriDateIsExpected(date.toHijriDate(), today.toHijriDate(), announcedMonths.toList())

/** For [hijriDateIsExpected] only, which reads neither the holy day nor the month's end. */
private fun HijriDateJs.toHijriDate() = HijriDate(year, month, day, dayOfWeek, confirmed, lastOfMonth = false)

/** Umm al-Qura's calculated civil day 1 of Hijri [year] / [month] (1..12), `YYYY-MM-DD`. */
@JsExport
fun calculatedHijriMonthStart(year: Int, month: Int): String =
  LocalDate.fromEpochDays(UmmAlQura.toEpochDay(year, month, 1)).toString()

/** Sun/moon horizontal position: azimuth (0=N, clockwise) + altitude, degrees. */
@JsExport
class AzAltJs(val azimuth: Double, val altitude: Double)

/** Moon state: az/alt (deg), distance (km), illuminated fraction (0..1). */
@JsExport
class MoonStateJs(val azimuth: Double, val altitude: Double, val distanceKm: Double, val illumination: Double)

/** Which celestial bodies are usable as a heading reference right now. */
@JsExport
class UsableBodiesJs(val sun: Boolean, val moon: Boolean)

/** Great-circle initial bearing to the Kaaba (0=N, clockwise), degrees. */
@JsExport
fun qiblaBearing(latitude: Double, longitude: Double): Double =
  qiblaBearingCore(latitude, longitude)

/** Sun azimuth/altitude at the given epoch-millis (UTC). */
@JsExport
fun sunPosition(latitude: Double, longitude: Double, epochMillis: Double): AzAltJs {
  val p = sunPositionCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return AzAltJs(p.azimuth, p.altitude)
}

/** Moon position/state at the given epoch-millis (UTC). */
@JsExport
fun moonPosition(latitude: Double, longitude: Double, epochMillis: Double): MoonStateJs {
  val m = moonPositionCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return MoonStateJs(m.azimuth, m.altitude, m.distanceKm, m.illumination)
}

/** Sun/moon usability for compass-less qibla at the given epoch-millis (UTC). */
@JsExport
fun usableBodies(latitude: Double, longitude: Double, epochMillis: Double): UsableBodiesJs {
  val u = usableBodiesCore(latitude, longitude, Instant.fromEpochMilliseconds(epochMillis.toLong()))
  return UsableBodiesJs(u.sun, u.moon)
}
