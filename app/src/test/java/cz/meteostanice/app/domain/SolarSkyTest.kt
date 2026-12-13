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

    // 13. 12. v Brně: slunce zapadá kolem 15:58 SEČ (14:58 UTC), pod 5° je už od ~15:10.
    @Test fun afternoonLowSunIsSunsetNotNight() {
        val e = SolarSky.estimate(5.0, lat, lon, Instant.parse("2026-12-13T14:20:00Z"))
        assertEquals(SkyCondition.SUNSET, e.condition)
        val sunset = e.eventTime!!
        assert(sunset.isAfter(Instant.parse("2026-12-13T14:50:00Z")) && sunset.isBefore(Instant.parse("2026-12-13T15:05:00Z"))) {
            "západ $sunset"
        }
    }

    @Test fun afterSunsetIsDusk() {
        assertEquals(SkyCondition.DUSK, SolarSky.estimate(0.0, lat, lon, Instant.parse("2026-12-13T15:15:00Z")).condition)
    }

    @Test fun morningLowSunIsSunrise() {
        val e = SolarSky.estimate(5.0, lat, lon, Instant.parse("2026-12-13T07:00:00Z"))
        assertEquals(SkyCondition.SUNRISE, e.condition)
        assert(e.eventTime!!.isBefore(Instant.parse("2026-12-13T07:00:00Z")))
    }

    @Test fun beforeSunriseIsDawn() {
        assertEquals(SkyCondition.DAWN, SolarSky.estimate(0.0, lat, lon, Instant.parse("2026-12-13T06:20:00Z")).condition)
    }
}
