package cz.meteostanice.app.data

import cz.meteostanice.app.domain.Observation
import java.time.Instant

/**
 * Ukázková data pro vývoj a test bez přístupu na web.
 * Hodnoty odpovídají měření stanice IBRNO343 z 9. 12. 2026 v 7:01 SEČ,
 * převedeným na metrické jednotky.
 */
class FakeWeatherSource(
    private val now: () -> Instant = Instant::now,
) : WeatherSource {
    override suspend fun fetchCurrent(stationId: String): Observation = Observation(
        stationId = stationId,
        observedAt = now().minusSeconds(120),
        temperatureC = -2.3,
        feelsLikeC = -2.3,
        dewPointC = -3.2,
        humidityPercent = 92.0,
        windSpeedKmh = 0.0,
        windGustKmh = 0.0,
        windDirectionDeg = 0.0,
        precipRateMmPerHour = 0.0,
        precipTotalMm = 0.0,
        pressureHpa = 1017.3,
        uvIndex = 0.0,
        solarRadiationWm2 = 0.0,
        latitude = 49.218,
        longitude = 16.631,
    )
}
