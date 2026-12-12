package cz.meteostanice.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.meteostanice.app.data.WeatherRepository
import cz.meteostanice.app.data.forecast.ForecastRepository
import cz.meteostanice.app.data.update.UpdateStatus
import cz.meteostanice.app.settings.AppSettings
import cz.meteostanice.app.settings.SettingsRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Drží stav aplikace. Obnovu spouští obrazovka jen když je vidět
 * ([autoRefresh] běží v rámci životního cyklu), takže na pozadí se nic nestahuje.
 */
class MainViewModel(
    val settingsRepository: SettingsRepository,
    private val repository: WeatherRepository,
    private val forecastRepository: ForecastRepository,
    settingsFlow: Flow<AppSettings>,
    private val checkLatest: (suspend () -> UpdateStatus)? = null,
    /** Uložení úspěšně staženého měření do historie (sběr dat). */
    private val record: (cz.meteostanice.app.domain.Observation) -> Unit = {},
    private val clock: () -> Instant = Instant::now,
    private val zone: ZoneId = ZoneId.systemDefault(),
    /** Tablet: model pevně pro jednu stanici ze seznamu (index); null = vybraná stanice (telefon). */
    private val stationIndex: Int? = null,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val now = MutableStateFlow(clock())

    /** Stanice, kterou tento model zobrazuje. */
    private fun stationOf(s: AppSettings) =
        stationIndex?.let { s.stations.getOrNull(it) } ?: s.station

    /** ID stanice, kterou tento model stahuje. */
    fun stationId(): String = stationOf(settings.value).id

    /** Poslední pokus o stažení (úspěšný i neúspěšný). */
    private val lastAttempt = MutableStateFlow<Instant?>(null)
    private var lastAttemptAt: Instant?
        get() = lastAttempt.value
        set(v) { lastAttempt.value = v }

    val screen = combine(
        repository.state, now, settings, lastAttempt, forecastRepository.state,
    ) { state, t, s, attempt, fc ->
        val st = stationOf(s)
        buildScreenState(
            state, st.id, st.displayName, t, s.refreshInterval, s.windUnit, zone,
            s.offlineThreshold, nextAttemptAt = attempt?.plus(s.refreshInterval), forecast = fc,
        )
    }

    /** Je k dispozici novější verze aplikace? */
    val updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Unknown)

    init {
        // Kontrola verze při spuštění a pak jednou za 6 hodin.
        checkLatest?.let { check ->
            viewModelScope.launch {
                while (true) {
                    val result = runCatching { check() }.getOrDefault(UpdateStatus.Unknown)
                    // Chyba sítě nepřepíše dříve zjištěný stav.
                    if (result != UpdateStatus.Unknown || updateStatus.value == UpdateStatus.Unknown) {
                        updateStatus.value = result
                    }
                    delay(UPDATE_CHECK_EVERY_MS)
                }
            }
        }
        // Jiný zdroj nebo stanice = stará data neplatí, stáhne se hned znovu.
        viewModelScope.launch {
            settings.map { it.source to stationOf(it).id }.distinctUntilChanged().drop(1)
                .collect {
                    repository.reset()
                    lastAttemptAt = null
                }
        }
    }

    /** Stahuje podle intervalu z nastavení a průběžně posouvá „před X min“. */
    suspend fun autoRefresh() = coroutineScope {
        launch {
            while (true) {
                now.value = clock()
                delay(15_000)
            }
        }
        while (true) {
            val last = lastAttemptAt
            // Zobrazená data jiné stanice (přepnutí, start aplikace) = stáhnout hned.
            val shown = repository.state.value.observation?.stationId
            val otherStation = shown != null && shown != stationId()
            val due = last == null || otherStation || elapsed(last) >= settings.value.refreshInterval
            if (due) refreshNow()
            // krátké kroky, aby se změna intervalu nebo zdroje projevila hned
            delay(CHECK_EVERY_MS)
        }
    }


    /** Poslední načtené měření (kvůli poloze stanice pro radar). */
    fun observation() = repository.state.value.observation

    private fun elapsed(since: Instant): Duration = Duration.between(since, clock())

    private suspend fun refreshNow() {
        lastAttemptAt = clock()
        repository.refresh()
        now.value = clock()
        if (settings.value.source != cz.meteostanice.app.settings.SourceType.DEMO) {
            repository.state.value.observation?.let { runCatching { record(it) } }
        }
        // Předpověď pro polohu stanice (ze stránky), jinak výchozí poloha IBRNO343.
        val o = repository.state.value.observation
        forecastRepository.refreshIfDue(o?.latitude ?: DEFAULT_LAT, o?.longitude ?: DEFAULT_LON)
    }

    /** Ruční obnova stažením dolů, nejvýš jednou za [MIN_MANUAL_GAP]. */
    suspend fun manualRefresh() {
        // stažením dolů se zkontroluje i nová verze aplikace (přání Radka), vždy
        checkLatest?.let { check ->
            viewModelScope.launch {
                val result = runCatching { check() }.getOrDefault(UpdateStatus.Unknown)
                if (result != UpdateStatus.Unknown) updateStatus.value = result
            }
        }
        val last = lastAttemptAt
        if (last != null && elapsed(last) < MIN_MANUAL_GAP) return
        refreshNow()
    }


    companion object {
        const val DEFAULT_LAT = 49.218
        const val DEFAULT_LON = 16.631
        val MIN_MANUAL_GAP: Duration = Duration.ofSeconds(60)
        const val CHECK_EVERY_MS = 5_000L
        const val UPDATE_CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
    }
}
