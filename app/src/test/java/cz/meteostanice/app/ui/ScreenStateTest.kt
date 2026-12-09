package cz.meteostanice.app.ui

import cz.meteostanice.app.data.WeatherState
import cz.meteostanice.app.domain.Observation
import cz.meteostanice.app.domain.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class ScreenStateTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val measured = Instant.parse("2026-12-09T06:01:00Z") // 7:01 SEČ
    private val obs = Observation(
        stationId = "IBRNO343", observedAt = measured,
        temperatureC = -2.33, feelsLikeC = -2.33, dewPointC = -3.22, humidityPercent = 92.0,
        windSpeedKmh = 36.0, windGustKmh = 54.0, windDirectionDeg = 270.0,
        precipRateMmPerHour = 0.0, precipTotalMm = 1.24, pressureHpa = 1017.27,
        uvIndex = 3.0, solarRadiationWm2 = 120.4,
    )
    private val interval = Duration.ofMinutes(5)

    private fun build(state: WeatherState, now: Instant, unit: WindUnit = WindUnit.METERS_PER_SECOND) =
        buildScreenState(state, "IBRNO343", "Slezak Hill", now, interval, unit, zone)

    @Test fun okState() {
        val now = measured.plusSeconds(120)
        val s = build(WeatherState(obs, fetchedAt = now), now)
        assertEquals("Slezak Hill · IBRNO343", s.stationTitle)
        assertEquals(true, s.stationOnline)
        assertEquals("online · změřeno 7:01 (před 2 min)", s.statusLine)
        assertNull(s.loadProblem)
        assertNull(s.loadReason)
        assertNull(s.loadNext)
        assertEquals("−2,3 °C", s.temperature)
        assertEquals(true, s.freezing)
        assertEquals("10,0 m/s", s.windSpeed)
        assertEquals("nárazy 15,0 m/s · směr Z (270°)", s.windDetail)
        assertEquals(90f, s.windArrowDeg)
        assertEquals("1017,3 hPa", s.pressure)
        assertEquals("dnes 1,2 mm", s.precipTotal)
        assertEquals("střední", s.uvLevel)
        assertEquals("120,4 W/m²", s.solar)
    }

    @Test fun kmh() {
        val now = measured.plusSeconds(60)
        val s = build(WeatherState(obs, fetchedAt = now), now, WindUnit.KILOMETERS_PER_HOUR)
        assertEquals("36,0 km/h", s.windSpeed)
    }

    @Test fun both() {
        val now = measured.plusSeconds(60)
        val s = build(WeatherState(obs, fetchedAt = now), now, WindUnit.BOTH)
        assertEquals("10,0 m/s | 36,0 km/h", s.windSpeed)
        assertEquals("nárazy 15,0 m/s | 54,0 km/h · směr Z (270°)", s.windDetail)
    }

    @Test fun windTones() {
        assertEquals(TileTone.NEUTRAL, windTone(null))
        assertEquals(TileTone.GREEN, windTone(4.9 * 3.6))
        assertEquals(TileTone.YELLOW, windTone(5.01 * 3.6))
        assertEquals(TileTone.YELLOW, windTone(9.99 * 3.6))
        assertEquals(TileTone.RED, windTone(10.1 * 3.6))
    }

    @Test fun rainTones() {
        assertEquals(TileTone.NEUTRAL, rainTone(null))
        assertEquals(TileTone.GREEN, rainTone(0.0))
        assertEquals(TileTone.PINK, rainTone(0.1))
    }

    @Test fun okStateTones() {
        val now = measured.plusSeconds(60)
        val s = build(WeatherState(obs, fetchedAt = now), now)
        assertEquals(TileTone.YELLOW, s.windTone) // 36 km/h = 10 m/s
        assertEquals(TileTone.GREEN, s.rainTone)
    }

    @Test fun errorShowsRedProblemWithLastSuccess() {
        val fetched = measured.plusSeconds(60)
        val s = buildScreenState(
            WeatherState(obs, fetchedAt = fetched, error = "Telefon není připojený k internetu."),
            "IBRNO343", "Slezak Hill", fetched.plusSeconds(10), interval, WindUnit.METERS_PER_SECOND, zone,
            nextAttemptAt = fetched.plus(interval),
        )
        assertEquals("Data se nepodařilo načíst od 7:02", s.loadProblem)
        assertEquals("Telefon není připojený k internetu.", s.loadReason)
        assertEquals("Další pokus v 7:07. Zobrazuju poslední načtené hodnoty.", s.loadNext)
    }

    @Test fun lateWithoutErrorIsAlsoProblem() {
        val fetched = measured.plusSeconds(60)
        val now = fetched.plus(interval).plusSeconds(31)
        val s = build(WeatherState(obs, fetchedAt = fetched), now)
        assertEquals("Data se nepodařilo načíst od 7:02", s.loadProblem)
        assertEquals("Data nepřišla v nastaveném intervalu.", s.loadReason)
    }

    @Test fun onTimeIsNoProblem() {
        val fetched = measured.plusSeconds(60)
        val s = build(WeatherState(obs, fetchedAt = fetched), fetched.plus(interval))
        assertNull(s.loadProblem)
    }

    @Test fun neverLoaded() {
        val s = build(WeatherState(error = "Telefon není připojený k internetu."), measured)
        assertEquals("Data se nepodařilo načíst", s.loadProblem)
        assertEquals("Zkouším znovu.", s.loadNext)
        assertEquals("Zatím žádná data", s.statusLine)
        assertEquals("– °C", s.temperature)
        assertNull(s.stationOnline)
    }

    @Test fun stationOffline() {
        val now = measured.plus(Duration.ofMinutes(20))
        val s = build(WeatherState(obs, fetchedAt = now), now)
        assertEquals(false, s.stationOnline)
        assertEquals("Stanice neposílá data od 7:01 (před 20 min)", s.statusLine)
    }

    @Test fun numbers() {
        assertEquals("0,0", formatNumber(-0.01, 1))
        assertEquals("−1,5", formatNumber(-1.5, 1))
        assertEquals("–", formatNumber(null, 1))
        assertEquals("před 1 h 5 min", formatAge(Duration.ofMinutes(65)))
    }
}
