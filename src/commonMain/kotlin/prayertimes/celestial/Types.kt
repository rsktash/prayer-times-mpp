package prayertimes.celestial

data class AzAlt(val azimuth: Double, val altitude: Double)

data class MoonState(
    val azimuth: Double,
    val altitude: Double,
    val distanceKm: Double,
    val illumination: Double, // lit fraction 0..1
)

data class UsableBodies(val sun: Boolean, val moon: Boolean)
