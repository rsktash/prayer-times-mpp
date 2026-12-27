package prayertimes.prayertimes

import kotlinx.datetime.LocalDate
import prayertimes.model.HighLatitudeMethod

/**
 * A rule too specific for a generic shape: a second pass over the regular times, named by the method's
 * [MethodParams.extension]. What it changes, and when, it decides itself from [ExtensionInput].
 */
internal fun interface MethodExtension {
  /** The day's times after this pass; [ExtensionInput.times] as given when the extension changes nothing. */
  fun apply(input: ExtensionInput): UtPrayerHours
}

/**
 * Everything a second pass receives. Times are UT hours of the place's day, as the regular pass computes them.
 *
 * @property date the place's calendar day
 * @property methodParams the method's calculation settings
 * @property highLatitudeMethod the config's high-latitude method
 * @property sun the raw sun data, before any minute adjustment or high-latitude step
 * @property times the regular pass's times, minute adjustments and high-latitude step included
 */
internal class ExtensionInput(
  val date: LocalDate,
  val latitude: Double,
  val longitude: Double,
  val methodParams: MethodParams,
  val highLatitudeMethod: HighLatitudeMethod,
  val sun: SunData,
  val times: UtPrayerHours,
)

/**
 * @property trueSunrise sunrise as computed, before its minute adjustment
 * @property trueSunset sunset as computed
 * @property nightLength hours from [trueSunset] to [trueSunrise]
 * @property timeBelowHorizonAfterSunset the evening time the sun's centre is the given degrees below the horizon; NaN when it never gets there
 */
internal class SunData(
  val trueSunrise: Double,
  val trueSunset: Double,
  val nightLength: Double,
  val timeBelowHorizonAfterSunset: (degrees: Double) -> Double,
)

private val extensions: Map<String, MethodExtension> = mapOf(
  DumrfSummerIsha.NAME to DumrfSummerIsha,
  MeccahRamadanIsha.NAME to MeccahRamadanIsha,
)

/** The extension a name selects: exact, case-sensitive match; null for no name or an unknown one. */
internal fun methodExtension(name: String?): MethodExtension? = name?.let(extensions::get)
