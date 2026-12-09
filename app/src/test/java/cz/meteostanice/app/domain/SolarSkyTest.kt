package cz.meteostanice.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class SolarSkyTest {
    private val lat = 49.218
    private val lon = 16.631

    @Test fun decemberMorningElevation() {
        // 9. 12. 2026 v 10:08 SEČ: slunce asi 15° nad obzorem, za jasna ~225 W/m²
        val t = Instant.parse("2026-12-09T09:08:00Z")
        assertEquals(14.8, SolarSky.elevationDeg(lat, lon, t), 0.5)
        assertEquals(225.0, SolarSky.clearSkyWm2(lat, lon, t), 10.0)
    }

    @Test fun summerNoon() {
        val t = Instant.parse("2026-06-21T11:00:00Z")
        assertEquals(64.2, SolarSky.elevationDeg(lat, lon, t), 0.5)
    }

    @Test fun overcastExampleFromToday() {
        val e = SolarSky.estimate(36.3, lat, lon, Instant.parse("2026-12-09T09:08:00Z"))
        assertEquals(SkyCondition.OVERCAST, e.condition)
        assertEquals(16, e.percentOfClear)
    }

    @Test fun thresholds() {
        val t = Instant.parse("2026-12-09T09:08:00Z")
        val clear = SolarSky.clearSkyWm2(lat, lon, t)
        assertEquals(SkyCondition.SUNNY, SolarSky.estimate(clear * 0.8, lat, lon, t).condition)
        assertEquals(SkyCondition.PARTLY, SolarSky.estimate(clear * 0.5, lat, lon, t).condition)
        assertEquals(SkyCondition.OVERCAST, SolarSky.estimate(clear * 0.2, lat, lon, t).condition)
    }

    @Test fun night() {
        val e = SolarSky.estimate(0.0, lat, lon, Instant.parse("2026-12-09T20:00:00Z"))
        assertEquals(SkyCondition.NIGHT, e.condition)
        assertNull(e.percentOfClear)
    }
}
