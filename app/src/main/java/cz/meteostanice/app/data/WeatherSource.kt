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

/** Proč se nepodařilo načíst data. */
enum class FailureReason {
    NO_INTERNET, TIMEOUT, REFUSED, SERVER_ERROR, NOT_FOUND, PAGE_CHANGED, OTHER,
}

class WeatherSourceException(
    val reason: FailureReason,
    message: String,
    val httpCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Srozumitelný český důvod chyby pro červený pruh. */
fun describeFailure(e: Throwable, stationId: String): String {
    if (e !is WeatherSourceException) return "Neočekávaná chyba: ${e.message ?: e.javaClass.simpleName}"
    val code = e.httpCode
    return when (e.reason) {
        FailureReason.NO_INTERNET -> "Telefon není připojený k internetu."
        FailureReason.TIMEOUT -> "Weather Underground neodpovídá."
        FailureReason.REFUSED ->
            "Weather Underground odmítl požadavek (kód $code). Možná omezuje automatické stahování."
        FailureReason.SERVER_ERROR -> "Weather Underground má technické potíže (kód $code)."
        FailureReason.NOT_FOUND -> "Stanice $stationId nebyla nalezena. Zkontroluj ID v Nastavení."
        FailureReason.PAGE_CHANGED ->
            "Stránka stanice změnila podobu a aplikace z ní neumí přečíst data. Je potřeba upravit aplikaci."
        FailureReason.OTHER -> "Neočekávaná chyba: ${e.message}" + (code?.let { " (kód $it)" } ?: "")
    }
}
