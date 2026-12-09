package cz.meteostanice.app.domain

import java.time.Instant

/** Jedna hodina předpovědi, metrické jednotky. */
data class ForecastHour(
    val time: Instant,
    val temperatureC: Double?,
    /** Srážky za hodinu, mm */
    val precipitationMm: Double?,
    /** Vítr, km/h */
    val windKmh: Double?,
    /** Kód počasí WMO (u modelu ALADIN dopočítaný službou Open-Meteo). */
    val weatherCode: Int?,
)

data class Forecast(val hours: List<ForecastHour>)

/** Ikonka pro kód počasí WMO. */
fun weatherIcon(code: Int?): String = when (code) {
    null -> ""
    0 -> "☀️"
    1, 2 -> "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..57 -> "🌦️"
    in 61..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "🌨️"
    in 95..99 -> "⛈️"
    else -> ""
}
