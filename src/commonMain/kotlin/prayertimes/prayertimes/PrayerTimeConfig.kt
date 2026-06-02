package prayertimes.prayertimes

import prayertimes.model.HighLatitudeMethod
import prayertimes.model.PrayerAdjustments

class PrayerTimeConfig {
    var countryCode: String? = "UZ"
    var methodParams: MethodParams = MethodParams.Default
    var asrJuristic = 2
    var adjustments: PrayerAdjustments? = null
    var dhuhrMinutes = 0.0
    var fajrMinutes = 0.0
    var sunriseMinutes = 0.0
    var asrMinutes = 0.0
    var maghribMinutes = 0.0
    var ishaMinutes = 0.0
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var timeZoneOffset: Int = 0
    var adjustHighLats: HighLatitudeMethod = HighLatitudeMethod.None
}