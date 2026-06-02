package prayertimes.celestial
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class QiblaTest {
  @Test fun knownQiblaBearings() {
    assertEquals(118.99, qiblaBearing(51.5074, -0.1278), 0.05, "London")
    assertEquals(295.15, qiblaBearing(-6.2088, 106.8456), 0.05, "Jakarta")
    assertEquals(240.33, qiblaBearing(41.3111, 69.2797), 0.05, "Tashkent")
    assertEquals(58.48, qiblaBearing(40.7128, -74.0060), 0.05, "New York")
    assertEquals(136.14, qiblaBearing(30.0444, 31.2357), 0.05, "Cairo")
  }
  @Test fun shadowIsOppositeSun() {
    assertEquals(270.0, shadowAzimuth(90.0), 1e-9); assertEquals(20.0, shadowAzimuth(200.0), 1e-9)
  }
  @Test fun offsetIsSignedShortestTurn() {
    assertEquals(19.0, qiblaOffset(119.0, 100.0), 1e-9)
    assertEquals(20.0, qiblaOffset(10.0, 350.0), 1e-9)
    assertEquals(-20.0, qiblaOffset(350.0, 10.0), 1e-9)
  }
  @Test fun usableBodiesGatesOnAltitude() {
    val noonTashkent = Instant.parse("2024-06-01T07:00:00Z") // ~midday local (GMT+5)
    assertTrue(usableBodies(41.31, 69.24, noonTashkent).sun, "sun up at local midday")
    val midnight = Instant.parse("2024-06-01T19:00:00Z") // ~midnight local
    assertTrue(!usableBodies(41.31, 69.24, midnight).sun, "sun down at local midnight")
  }
}
