package cz.meteostanice.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitsTest {
    private val eps = 0.05

    @Test fun fahrenheitToCelsius() {
        assertEquals(0.0, Units.fahrenheitToCelsius(32.0), eps)
        assertEquals(-2.3, Units.fahrenheitToCelsius(27.8), eps)
        assertEquals(100.0, Units.fahrenheitToCelsius(212.0), eps)
    }

    @Test fun mphToKmh() = assertEquals(16.09, Units.mphToKmh(10.0), eps)

    @Test fun inHgToHpa() = assertEquals(1017.3, Units.inHgToHpa(30.04), eps)

    @Test fun inchesToMm() = assertEquals(25.4, Units.inchesToMm(1.0), eps)

    @Test fun windUnits() {
        assertEquals(10.0, WindUnit.METERS_PER_SECOND.fromKmh(36.0), eps)
        assertEquals(36.0, WindUnit.KILOMETERS_PER_HOUR.fromKmh(36.0), eps)
        assertEquals(10.0, WindUnit.BOTH.fromKmh(36.0), eps)
    }

    @Test fun compass() {
        assertEquals("S", compassDirection(0.0))
        assertEquals("S", compassDirection(360.0))
        assertEquals("S", compassDirection(350.0))
        assertEquals("SV", compassDirection(45.0))
        assertEquals("V", compassDirection(90.0))
        assertEquals("J", compassDirection(180.0))
        assertEquals("Z", compassDirection(270.0))
        assertEquals("SZ", compassDirection(-45.0))
    }

    @Test fun uv() {
        assertEquals("nízký", uvLevel(0.0))
        assertEquals("střední", uvLevel(3.0))
        assertEquals("vysoký", uvLevel(6.0))
        assertEquals("velmi vysoký", uvLevel(8.0))
        assertEquals("extrémní", uvLevel(11.0))
    }
}
