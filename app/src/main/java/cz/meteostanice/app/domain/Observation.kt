package cz.meteostanice.app.domain

import java.time.Instant

/**
 * Jedno měření ze stanice, vždy v metrických jednotkách.
 *
 * Každý zdroj dat (veřejná stránka, později API s klíčem) převede svá data
 * na tento model. Zobrazení zná jen tenhle model, ne zdroj.
 * Hodnota, kterou stanice neposlala, je null.
 */
data class Observation(
    val stationId: String,
    /** Čas měření (UTC). */
    val observedAt: Instant,
    /** °C */
    val temperatureC: Double?,
    /** Pocitová teplota, °C */
    val feelsLikeC: Double?,
    /** Rosný bod, °C */
    val dewPointC: Double?,
    /** Relativní vlhkost, % */
    val humidityPercent: Double?,
    /** Průměrná rychlost větru, km/h */
    val windSpeedKmh: Double?,
    /** Nárazy větru, km/h */
    val windGustKmh: Double?,
    /** Odkud vítr fouká, stupně 0–360 (0 = sever) */
    val windDirectionDeg: Double?,
    /** Intenzita srážek, mm/h */
    val precipRateMmPerHour: Double?,
    /** Dnešní úhrn srážek, mm */
    val precipTotalMm: Double?,
    /** Tlak, hPa */
    val pressureHpa: Double?,
    /** UV index */
    val uvIndex: Double?,
    /** Sluneční záření, W/m² */
    val solarRadiationWm2: Double?,
    /** Poloha stanice (pro odhad oblačnosti); null když ji zdroj nezná. */
    val latitude: Double? = null,
    val longitude: Double? = null,
)
