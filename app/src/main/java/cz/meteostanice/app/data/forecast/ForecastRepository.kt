package cz.meteostanice.app.data.forecast

import cz.meteostanice.app.data.describeFailure
import cz.meteostanice.app.domain.Forecast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Duration
import java.time.Instant

data class ForecastState(
    val forecast: Forecast? = null,
    val fetchedAt: Instant? = null,
    val error: String? = null,
)

/** Drží předpověď; obnovuje ji nejvýš jednou za [REFRESH] (model se počítá každých 6 h). */
class ForecastRepository(
    private val source: ForecastSource,
    private val clock: () -> Instant = Instant::now,
) {
    private val _state = MutableStateFlow(ForecastState())
    val state: StateFlow<ForecastState> = _state.asStateFlow()
    private var lastAttempt: Instant? = null
    private var lastPlace: Pair<Double, Double>? = null

    /** Obnoví po [REFRESH], nebo hned, když se změnila poloha (přepnutí na jinou stanici). */
    suspend fun refreshIfDue(latitude: Double, longitude: Double) {
        val last = lastAttempt
        val place = lastPlace
        val moved = place == null ||
            kotlin.math.abs(place.first - latitude) > 0.01 || kotlin.math.abs(place.second - longitude) > 0.01
        if (!moved && last != null && Duration.between(last, clock()) < REFRESH) return
        lastAttempt = clock()
        lastPlace = latitude to longitude
        try {
            val f = source.fetch(latitude, longitude)
            _state.value = ForecastState(f, clock(), null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // vlastní text: předpověď je z Open-Meteo, ne z Weather Underground
            val msg = describeFailure(e, "").replace("Weather Underground", "Open-Meteo")
            _state.update { it.copy(error = msg) }
            // při chybě zkusit znovu za 2 minuty, ne až za půl hodiny
            lastAttempt = clock().minus(REFRESH).plus(RETRY_AFTER_ERROR)
        }
    }

    companion object {
        val REFRESH: Duration = Duration.ofMinutes(30)
        val RETRY_AFTER_ERROR: Duration = Duration.ofMinutes(2)
    }
}
