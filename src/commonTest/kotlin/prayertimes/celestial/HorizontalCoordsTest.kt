package prayertimes.celestial

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HorizontalCoordsTest {
    @Test
    fun meridianObjectFacesSouthAtCorrectAltitude() {
        val lat = 41.0; val dec = 10.0
        val r = equatorialToHorizontal(declinationDeg = dec, hourAngleDeg = 0.0, latitudeDeg = lat)
        assertEquals(180.0, r.azimuth, 1e-6, "meridian object is due south")
        assertEquals(90.0 - (lat - dec), r.altitude, 1e-6, "altitude at transit")
    }

    @Test
    fun westwardObjectAzimuthPastSouth() {
        val r = equatorialToHorizontal(10.0, 90.0, 41.0)
        assertTrue(r.azimuth in 180.0..360.0, "HA>0 (west of meridian) => azimuth past south")
    }
}
