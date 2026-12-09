package cz.meteostanice.app.ui

import androidx.lifecycle.ViewModel
import cz.meteostanice.app.data.WeatherRepository
import cz.meteostanice.app.domain.WindUnit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Drží stav hlavní obrazovky. Obnovu spouští obrazovka jen když je vidět
 * ([autoRefresh] běží v rámci životního cyklu), takže na pozadí se nic nestahuje.
 */
class MainViewModel(
    private val repository: WeatherRepository,
    private val stationId: String,
    private val stationName: String,
    private val refreshInterval: Duration,
    private val windUnit: WindUnit,
    private val clock: () -> Instant = Instant::now,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val now = MutableStateFlow(clock())

    val screen = combine(repository.state, now) { state, t ->
        buildScreenState(state, stationId, stationName, t, refreshInterval, windUnit, zone)
    }

    /** Stahuje podle intervalu a každých 15 s posouvá „před X min“. Běží, dokud ji neukončí obrazovka. */
    suspend fun autoRefresh() = coroutineScope {
        launch {
            while (true) {
                now.value = clock()
                delay(15_000)
            }
        }
        while (true) {
            val last = repository.state.value.fetchedAt
            val due = last == null || Duration.between(last, clock()) >= refreshInterval
            if (due) {
                repository.refresh()
                now.value = clock()
            }
            delay(nextDelayMs())
        }
    }

    private fun nextDelayMs(): Long {
        val last = repository.state.value.fetchedAt ?: return refreshInterval.toMillis()
        val wait = refreshInterval.minus(Duration.between(last, clock())).toMillis()
        // po neúspěchu fetchedAt zůstává staré → zkusit znovu nejdřív za interval
        return if (wait <= 0) refreshInterval.toMillis() else wait
    }

    /** Ruční obnova stažením dolů, nejvýš jednou za [MIN_MANUAL_GAP]. */
    suspend fun manualRefresh() {
        val last = repository.state.value.fetchedAt
        if (last != null && Duration.between(last, clock()) < MIN_MANUAL_GAP &&
            repository.state.value.error == null
        ) return
        repository.refresh()
        now.value = clock()
    }

    companion object {
        val MIN_MANUAL_GAP: Duration = Duration.ofSeconds(60)
    }
}
