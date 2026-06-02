package prayertimes.model

enum class TimeName(val type: PrayerType) {
  Fajr(PrayerType.Obligatory),
  Sunrise(PrayerType.Other),
  Duha(PrayerType.Optional),
  Dhuhr(PrayerType.Obligatory),
  Asr(PrayerType.Obligatory),
  Sunset(PrayerType.Other),
  Maghrib(PrayerType.Obligatory),
  Isha(PrayerType.Obligatory),
  Tahajjud(PrayerType.Optional),
  Fasting(PrayerType.Other),
  FastingNafl(PrayerType.Other);
}

sealed interface PrayerType {
  data object Obligatory : PrayerType
  data object Optional : PrayerType
  data object Other : PrayerType
}
