package cz.meteostanice.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class WeatherIconTest {
    @Test fun nightHasNoSun() {
        assertEquals("🌙", weatherIcon(2, night = true))
        assertEquals("🌧️", weatherIcon(53, night = true))
        assertEquals("⛅", weatherIcon(2))
    }

    @Test fun tenPmInDecemberIsNight() {
        // 22:00 SEČ = 21:00 UTC
        assertEquals(true, SolarSky.elevationDeg(49.218, 16.631, Instant.parse("2026-12-09T21:00:00Z")) < 0)
        assertEquals(true, SolarSky.elevationDeg(49.218, 16.631, Instant.parse("2026-12-09T11:00:00Z")) > 0)
    }
}
