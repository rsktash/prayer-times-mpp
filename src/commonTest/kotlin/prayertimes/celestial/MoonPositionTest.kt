package prayertimes.celestial
import kotlinx.datetime.*
import kotlin.time.Instant
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class MoonPositionTest {
  @Test fun illuminationMatchesMeeus48a() {
    // JD 2448724.5 = 1992-04-12T00:00:00Z
    val t = Instant.fromEpochMilliseconds(((2448724.5 - 2440587.5) * 86_400_000.0).toLong())
    assertEquals(0.6786, moonPosition(0.0, 0.0, t).illumination, 0.02, "Meeus 48.a illuminated fraction")
  }
  @Test fun parallaxIsAppliedAndBounded() {
    val t = Instant.parse("2024-06-01T18:00:00Z")
    val geo = moonGeocentricAzAltForTest(40.0, 0.0, t)
    val topo = moonPosition(40.0, 0.0, t)
    val d = abs(geo.azimuth - topo.azimuth) + abs(geo.altitude - topo.altitude)
    assertTrue(d in 0.05..1.1, "parallax shift magnitude, got $d")
  }
  @Test fun illuminationInRange() {
    assertTrue(moonPosition(0.0,0.0, Instant.parse("2000-01-01T00:00:00Z")).illumination in 0.0..1.0)
  }
}
