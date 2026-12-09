package cz.meteostanice.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BikeTest {
    @Test fun colors() {
        assertEquals(BikeColor.BLUE, bikeIndicator(-0.1, 0.0).color)
        assertEquals(BikeColor.YELLOW, bikeIndicator(0.0, 0.0).color)
        assertEquals(BikeColor.YELLOW, bikeIndicator(4.9, 0.0).color)
        assertEquals(BikeColor.GREEN, bikeIndicator(5.0, 0.0).color)
        assertEquals(BikeColor.GREEN, bikeIndicator(20.0, 0.0).color)
        assertEquals(BikeColor.ORANGE, bikeIndicator(22.0, 0.0).color)
        assertEquals(BikeColor.RED, bikeIndicator(25.1, 0.0).color)
        assertEquals(BikeColor.UNKNOWN, bikeIndicator(null, 0.0).color)
    }

    @Test fun rings() {
        assertEquals(BikeIndicator(BikeColor.GREEN, BikeRing.GREY, false), bikeIndicator(10.0, 0.0))
        assertEquals(BikeIndicator(BikeColor.GREEN, BikeRing.BLUE, false), bikeIndicator(10.0, 0.5))
        assertEquals(BikeIndicator(BikeColor.BLUE, BikeRing.RED, true), bikeIndicator(-2.0, 0.3))
        assertEquals(BikeIndicator(BikeColor.YELLOW, BikeRing.RED, true), bikeIndicator(1.0, 0.3))
        assertEquals(BikeIndicator(BikeColor.BLUE, BikeRing.GREY, false), bikeIndicator(-5.0, 0.0))
        assertEquals(BikeRing.GREY, bikeIndicator(10.0, null).ring)
    }
}
