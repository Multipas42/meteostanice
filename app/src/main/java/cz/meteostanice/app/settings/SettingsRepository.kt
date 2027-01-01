package cz.meteostanice.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import cz.meteostanice.app.domain.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Čte a ukládá [AppSettings] v úložišti telefonu (DataStore). */
class SettingsRepository(private val store: DataStore<Preferences>) {

    private object Keys {
        val SOURCE = stringPreferencesKey("source")
        val REFRESH = intPreferencesKey("refresh_minutes")
        val WIND = stringPreferencesKey("wind_unit")
        val OFFLINE = intPreferencesKey("offline_minutes")
        val API_KEY = stringPreferencesKey("api_key")
        val STATION_ID = stringPreferencesKey("station_id")
        val STATION_NAME = stringPreferencesKey("station_name")
        val STATIONS = stringPreferencesKey("stations")
        val SELECTED = intPreferencesKey("selected_station")
        val DEFAULTS_SEEN = intPreferencesKey("stations_defaults_version")
        val HOME_RENAMED = booleanPreferencesKey("home_label_renamed")
        val DIM = intPreferencesKey("dim_percent")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            source = p[Keys.SOURCE]?.let { enumOrNull<SourceType>(it) }?.takeIf { it.available } ?: d.source,
            refreshMinutes = (p[Keys.REFRESH] ?: d.refreshMinutes).coerceIn(AppSettings.REFRESH_RANGE),
            windUnit = p[Keys.WIND]?.let { enumOrNull<WindUnit>(it) } ?: d.windUnit,
            offlineMinutes = (p[Keys.OFFLINE] ?: d.offlineMinutes).coerceIn(AppSettings.OFFLINE_RANGE),
            apiKey = p[Keys.API_KEY] ?: d.apiKey,
            stations = stationsFrom(p),
            selected = (p[Keys.SELECTED] ?: 0).coerceIn(0, stationsFrom(p).lastIndex),
            dimPercent = (p[Keys.DIM] ?: d.dimPercent).coerceIn(AppSettings.DIM_RANGE),
        )
    }

    /** Seznam stanic; starší verze měla jednu stanici (station_id/name) → ta se stane stanicí „Doma“. */
    private fun stationsFrom(p: Preferences): List<Station> {
        p[Keys.STATIONS]?.let { StationCodec.decode(it) }?.takeIf { it.isNotEmpty() }?.let { stored ->
            val saved = if (p[Keys.HOME_RENAMED] == true) stored else renameHome(stored)
            // Nové výchozí stanice doplnit jen jednou; když je pak Radek odebere, už se nevrátí.
            if ((p[Keys.DEFAULTS_SEEN] ?: 1) >= AppSettings.DEFAULTS_VERSION) return saved
            val upgraded = saved.map { st -> AppSettings.REPLACED_IDS[st.id]?.let { st.copy(id = it) } ?: st }
            val missing = AppSettings.DEFAULT_STATIONS.filter { d -> upgraded.none { it.id == d.id } }
            return (upgraded + missing).take(AppSettings.MAX_STATIONS)
        }
        val d = AppSettings.DEFAULT_STATIONS
        val oldId = p[Keys.STATION_ID]?.takeIf { it.isNotBlank() } ?: return d
        val oldName = p[Keys.STATION_NAME]?.takeIf { it.isNotBlank() }.orEmpty()
        return listOf(Station(AppSettings.HOME_LABEL, oldId, oldName)) + d.drop(1)
    }

    /** Dřív uložený výchozí popisek „Domov“ → „Doma“; vlastní popisky zůstanou. Po uložení seznamu už neplatí. */
    private fun renameHome(list: List<Station>): List<Station> = list.mapIndexed { i, st ->
        if (i == 0 && st.label == AppSettings.OLD_HOME_LABEL) st.copy(label = AppSettings.HOME_LABEL) else st
    }

    suspend fun setSource(v: SourceType) = store.edit { it[Keys.SOURCE] = v.name }
    suspend fun setRefreshMinutes(v: Int) =
        store.edit { it[Keys.REFRESH] = v.coerceIn(AppSettings.REFRESH_RANGE) }
    suspend fun setWindUnit(v: WindUnit) = store.edit { it[Keys.WIND] = v.name }
    suspend fun setOfflineMinutes(v: Int) =
        store.edit { it[Keys.OFFLINE] = v.coerceIn(AppSettings.OFFLINE_RANGE) }
    suspend fun setApiKey(v: String) = store.edit { it[Keys.API_KEY] = v.trim() }
    suspend fun setDimPercent(v: Int) = store.edit { it[Keys.DIM] = v.coerceIn(AppSettings.DIM_RANGE) }
    /** Uloží seznam stanic (prázdná ID se zahodí; prázdný seznam = výchozí). */
    suspend fun setStations(list: List<Station>) = store.edit {
        val clean = list.map { s -> Station(s.label.trim(), s.id.trim().uppercase(), s.name.trim()) }
            .filter { s -> s.id.isNotEmpty() }
            .take(AppSettings.MAX_STATIONS)
        it[Keys.STATIONS] = StationCodec.encode(clean.ifEmpty { AppSettings.DEFAULT_STATIONS })
        it[Keys.DEFAULTS_SEEN] = AppSettings.DEFAULTS_VERSION
        it[Keys.HOME_RENAMED] = true
        val sel = it[Keys.SELECTED] ?: 0
        if (sel > clean.lastIndex) it[Keys.SELECTED] = 0
    }

    suspend fun selectStation(index: Int) = store.edit { it[Keys.SELECTED] = index.coerceAtLeast(0) }

    private inline fun <reified E : Enum<E>> enumOrNull(name: String): E? =
        enumValues<E>().firstOrNull { it.name == name }
}
