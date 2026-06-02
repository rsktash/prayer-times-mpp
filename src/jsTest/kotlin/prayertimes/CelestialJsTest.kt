package prayertimes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class CelestialJsTest {
  @Test fun qiblaAndMoonViaFacade() {
    assertEquals(118.99, qiblaBearing(51.5074, -0.1278), 0.05)
    assertTrue(moonPosition(0.0, 0.0, 9.466848e11).illumination in 0.0..1.0)
  }
}
