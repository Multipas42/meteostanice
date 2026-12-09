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
fun weatherIcon(code: Int?, night: Boolean = false): String = when (code) {
    null -> ""
    // v noci bez sluníčka (Radek: ve 22:00 mráček se sluncem nedává smysl)
    0 -> if (night) "🌙" else "☀️"
    1, 2 -> if (night) "🌙" else "⛅"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..57 -> if (night) "🌧️" else "🌦️"
    in 61..67, in 80..82 -> "🌧️"
    in 71..77, 85, 86 -> "🌨️"
    in 95..99 -> "⛈️"
    else -> ""
}
