package prayertimes.celestial
import kotlin.test.Test
import kotlin.test.assertTrue
class SolarPositionTest {
  @Test fun j2000DeclinationIsNearSouthernSolstice() {
    val r = SolarPosition.declinationAndEqT(2451545.0)
    assertTrue(r[0] in -23.2..-22.8, "J2000 (2000-01-01.5) sun declination ~ -23.0, got ${r[0]}")
    assertTrue(r[1].isFinite(), "EqT finite")
  }
}
