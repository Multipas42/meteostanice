package cz.meteostanice.app.data

import cz.meteostanice.app.domain.Observation

/**
 * Zdroj aktuálních dat ze stanice. Vyměnitelný: veřejná stránka,
 * ukázková data, později oficiální API s klíčem.
 */
interface WeatherSource {
    /** Stáhne poslední měření. Při chybě vyhodí [WeatherSourceException]. */
    suspend fun fetchCurrent(stationId: String): Observation
}

class WeatherSourceException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
