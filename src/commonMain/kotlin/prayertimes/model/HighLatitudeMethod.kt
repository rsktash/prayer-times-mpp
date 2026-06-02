package prayertimes.model

enum class HighLatitudeMethod {
  None,
  NearestLatitude,
  MeccaTime,
  Midnight,
  OneThird,
  OneSeventh,
  AngleBased
}

fun defaultHighLatitudeMethod(
  countryCode: String?,
  latitude: Double,
  longitude: Double,
): HighLatitudeMethod =
  when (countryCode) {
    "SE",
    "DE",
    -> {
      HighLatitudeMethod.OneThird
    }
    else -> HighLatitudeMethod.AngleBased
  }
