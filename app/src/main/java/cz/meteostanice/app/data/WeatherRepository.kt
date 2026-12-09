package cz.meteostanice.app.data

import cz.meteostanice.app.domain.Observation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant

/** Co ví aplikace o stanici v danou chvíli. */
data class WeatherState(
    /** Poslední úspěšně stažené měření; zůstává i po chybě dalšího stažení. */
    val observation: Observation? = null,
    /** Kdy se naposledy podařilo stáhnout data. */
    val fetchedAt: Instant? = null,
    /** Text poslední chyby, null když poslední stažení prošlo. */
    val error: String? = null,
    val isLoading: Boolean = false,
)

/**
 * Jediné místo, odkud zobrazení bere data. Zdroj a stanici si bere při každém
 * stažení z nastavení, takže výměna zdroje se zobrazení nedotkne.
 */
class WeatherRepository(
    private val sourceProvider: () -> WeatherSource,
    private val stationIdProvider: () -> String,
    private val clock: () -> Instant = Instant::now,
) {
    constructor(source: WeatherSource, stationId: String, clock: () -> Instant = Instant::now) :
        this({ source }, { stationId }, clock)

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    suspend fun refresh() {
        _state.update { it.copy(isLoading = true) }
        try {
            val observation = sourceProvider().fetchCurrent(stationIdProvider())
            _state.value = WeatherState(
                observation = observation,
                fetchedAt = clock(),
                error = null,
                isLoading = false,
            )
        } catch (e: CancellationException) {
            _state.update { it.copy(isLoading = false) }
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(error = describeFailure(e, stationIdProvider()), isLoading = false)
            }
        }
    }

    /** Zapomene stará data, např. po změně zdroje nebo stanice. */
    fun reset() {
        _state.value = WeatherState()
    }
}
