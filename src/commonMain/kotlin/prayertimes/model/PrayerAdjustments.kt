package prayertimes.model

@kotlinx.serialization.Serializable
data class PrayerAdjustments(
  val fajr: Double,
  val sunrise: Double,
  val dhuhr: Double,
  val asr: Double,
  val maghrib: Double,
  val isha: Double,
)
