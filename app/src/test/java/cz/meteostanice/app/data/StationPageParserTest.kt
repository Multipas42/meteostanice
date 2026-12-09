package cz.meteostanice.app.data

import cz.meteostanice.app.data.page.StationPageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class StationPageParserTest {
    private val parser = StationPageParser()
    private val now = Instant.parse("2026-12-09T08:03:30Z")
    private val eps = 0.01

    private fun resource(name: String) =
        javaClass.classLoader!!.getResource(name)!!.readText()

    /** Skutečná stránka z 9. 12. 2026, metrické jednotky. */
    @Test fun realMetricPage() {
        val o = parser.parse(resource("ibrno343-metric.html"), "IBRNO343", now)
        assertEquals(Instant.parse("2026-12-09T08:03:16Z"), o.observedAt)
        assertEquals(-1.8, o.temperatureC!!, eps)
        assertEquals(-1.8, o.feelsLikeC!!, eps)
        assertEquals(-3.0, o.dewPointC!!, eps)
        assertEquals(90.0, o.humidityPercent!!, eps)
        assertEquals(0.0, o.windSpeedKmh!!, eps)
        assertEquals(0.0, o.windGustKmh!!, eps)
        assertEquals(60.0, o.windDirectionDeg!!, eps)
        assertEquals(0.0, o.precipRateMmPerHour!!, eps)
        assertEquals(0.0, o.precipTotalMm!!, eps)
        assertEquals(1016.59, o.pressureHpa!!, eps)
        assertEquals(0.0, o.uvIndex!!, eps)
        assertEquals(51.7, o.solarRadiationWm2!!, eps)
        assertEquals(49.2178, o.latitude!!, 0.001)
        assertEquals(16.6309, o.longitude!!, 0.001)
    }

    /** Uměle sestavená stránka ve stejném tvaru, ale imperiální (data-unit="e"). */
    @Test fun imperialIsConverted() {
        val html = """
            <pws-status data-status="connected" data-obs-time-utc="Wed Dec 09 2026 06:01:00 GMT+0000 (Coordinated Universal Time)"></pws-status>
            <temp-widget-view data-unit="e"data-temp="27.8"data-feels-like="27.8"></temp-widget-view>
            <humidity-widget-view data-unit="e"data-humidity="92"data-dew-point="26.2"></humidity-widget-view>
            <wind-widget-view data-unit="e"data-wind-speed="10"data-wind-gust="20"data-wind-dir="270"></wind-widget-view>
            <rain-widget-view data-unit="e"data-precip-rate="0.1"data-precip-total="1"></rain-widget-view>
            <pressure-widget-view data-unit="e"data-pressure="30.04"></pressure-widget-view>
        """.trimIndent()
        val o = parser.parse(html, "IBRNO343", now)
        assertEquals(-2.33, o.temperatureC!!, eps)
        assertEquals(-3.22, o.dewPointC!!, eps)
        assertEquals(16.09, o.windSpeedKmh!!, eps)
        assertEquals(32.19, o.windGustKmh!!, eps)
        assertEquals(2.54, o.precipRateMmPerHour!!, eps)
        assertEquals(25.4, o.precipTotalMm!!, eps)
        assertEquals(1017.27, o.pressureHpa!!, eps)
        assertNull(o.uvIndex)
        assertNull(o.solarRadiationWm2)
    }

    @Test fun hybridConvertsOnlyWind() {
        val html = """
            <pws-status data-obs-time-utc="Wed Dec 09 2026 08:00:00 GMT+0000"></pws-status>
            <temp-widget-view data-unit="h"data-temp="5"></temp-widget-view>
            <wind-widget-view data-unit="h"data-wind-speed="10"></wind-widget-view>
            <pressure-widget-view data-unit="h"data-pressure="1010"></pressure-widget-view>
        """.trimIndent()
        val o = parser.parse(html, "IBRNO343", now)
        assertEquals(5.0, o.temperatureC!!, eps)
        assertEquals(16.09, o.windSpeedKmh!!, eps)
        assertEquals(1010.0, o.pressureHpa!!, eps)
    }

    @Test fun missingValuesAreNull() {
        val html = """
            <pws-status data-obs-time-utc="Wed Dec 09 2026 08:00:00 GMT+0000"></pws-status>
            <temp-widget-view data-unit="m"data-temp=""data-feels-like="--"></temp-widget-view>
        """.trimIndent()
        val o = parser.parse(html, "IBRNO343", now)
        assertNull(o.temperatureC)
        assertNull(o.feelsLikeC)
        assertNull(o.windSpeedKmh)
    }

    @Test fun obsTimeWithOffset() {
        assertEquals(
            Instant.parse("2026-12-09T08:03:16Z"),
            parser.parseObsTime("Wed Dec 09 2026 09:03:16 GMT+0100 (Central European Standard Time)"),
        )
    }

    @Test(expected = WeatherSourceException::class)
    fun unexpectedPageFails() {
        parser.parse("<html><body>Access denied</body></html>", "IBRNO343", now)
    }
}
