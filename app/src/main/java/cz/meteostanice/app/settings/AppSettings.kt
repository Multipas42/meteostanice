package cz.meteostanice.app.settings

import cz.meteostanice.app.domain.WindUnit
import java.time.Duration

/** Odkud aplikace bere data. */
enum class SourceType(val label: String, val available: Boolean) {
    DEMO("Ukázková data", true),
    PUBLIC_PAGE("Veřejná stránka stanice", false), // krok 6
    API("API s klíčem (později)", false),
}

/** Vše, co jde nastavit bez zásahu do kódu. Ukládá se v telefonu. */
data class AppSettings(
    val source: SourceType = SourceType.DEMO,
    val refreshMinutes: Int = DEFAULT_REFRESH_MINUTES,
    val windUnit: WindUnit = WindUnit.METERS_PER_SECOND,
    val offlineMinutes: Int = DEFAULT_OFFLINE_MINUTES,
    val apiKey: String = "",
    val stationId: String = DEFAULT_STATION_ID,
    val stationName: String = DEFAULT_STATION_NAME,
) {
    val refreshInterval: Duration get() = Duration.ofMinutes(refreshMinutes.toLong())
    val offlineThreshold: Duration get() = Duration.ofMinutes(offlineMinutes.toLong())

    companion object {
        const val DEFAULT_REFRESH_MINUTES = 5
        val REFRESH_RANGE = 2..60
        const val DEFAULT_OFFLINE_MINUTES = 15
        val OFFLINE_RANGE = 5..120
        const val DEFAULT_STATION_ID = "IBRNO343"
        const val DEFAULT_STATION_NAME = "Slezak Hill"
    }
}
