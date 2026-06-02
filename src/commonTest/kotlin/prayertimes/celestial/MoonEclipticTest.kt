package prayertimes.celestial
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class MoonEclipticTest {
  @Test fun matchesMeeusExample47a() {
    val r = moonEcliptic(2448724.5) // 1992-04-12.0 TD
    assertEquals(133.1627, r[0], 0.30, "lon (Meeus 47.a)")
    assertEquals(-3.2291, r[1], 0.30, "lat (Meeus 47.a)")
    assertEquals(368409.7, r[2], 600.0, "distance km (Meeus 47.a)")
  }
  @Test fun distanceWithinPhysicalBounds() {
    val r = moonEcliptic(2451545.0)
    assertTrue(r[2] in 356500.0..406700.0, "lunar distance bounds, got ${r[2]}")
    assertTrue(r[0] in 0.0..360.0)
  }
}
