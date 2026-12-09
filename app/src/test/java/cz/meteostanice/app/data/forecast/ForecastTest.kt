package cz.meteostanice.app.data.forecast

import cz.meteostanice.app.data.WeatherState
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.ui.buildScreenState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class ForecastTest {
    // Uměle sestavená odpověď ve tvaru Open-Meteo (hourly pole, unixtime).
    private val json = """
        {"latitude":49.22,"longitude":16.63,"hourly_units":{"time":"unixtime","temperature_2m":"°C"},
         "hourly":{
           "time":[1796806800,1796810400,1796814000,1796817600,1796821200,1796824800],
           "temperature_2m":[-0.6,-0.4,0.2,0.5,0.1,null],
           "precipitation":[0.0,0.0,0.4,1.2,0.0,0.0],
           "wind_speed_10m":[7.2,10.8,14.4,18.0,3.6,0.0],
           "weather_code":[3,3,71,73,2,0]}}
    """.trimIndent()

    @Test fun parse() {
        val f = parseOpenMeteo(json)
        assertEquals(6, f.hours.size)
        assertEquals(Instant.ofEpochSecond(1796806800), f.hours[0].time)
        assertEquals(-0.6, f.hours[0].temperatureC!!, 0.001)
        assertNull(f.hours[5].temperatureC)
        assertEquals(71, f.hours[2].weatherCode)
    }

    @Test fun rowsAreNextHoursOnly() {
        val f = parseOpenMeteo(json)
        val now = Instant.ofEpochSecond(1796806800).plusSeconds(600) // 10 min po první hodině
        val s = buildScreenState(
            WeatherState(), "IBRNO343", "Slezak Hill", now, Duration.ofMinutes(5),
            WindUnit.METERS_PER_SECOND, ZoneId.of("Europe/Prague"),
            forecast = ForecastState(f, now, null),
        )
        assertEquals(4, s.forecastRows.size)
        val first = s.forecastRows[0]
        assertEquals("0 °C", first.temperature) // −0,4 zaokrouhleno bez znaménka
        assertEquals("0,0 mm", first.precipitation)
        assertEquals("3 m/s", first.wind)
        assertEquals("🌨️", s.forecastRows[1].icon)
        assertEquals("1,2 mm", s.forecastRows[2].precipitation)
        assertNull(s.forecastNote)
    }

    @Test fun errorNote() {
        val s = buildScreenState(
            WeatherState(), "IBRNO343", "Slezak Hill", Instant.EPOCH, Duration.ofMinutes(5),
            WindUnit.METERS_PER_SECOND, ZoneId.of("Europe/Prague"),
            forecast = ForecastState(null, null, "Telefon není připojený k internetu."),
        )
        assertEquals("Předpověď se nepodařilo načíst. Telefon není připojený k internetu.", s.forecastNote)
    }
}
