package cz.meteostanice.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            source = p[Keys.SOURCE]?.let { enumOrNull<SourceType>(it) }?.takeIf { it.available } ?: d.source,
            refreshMinutes = (p[Keys.REFRESH] ?: d.refreshMinutes).coerceIn(AppSettings.REFRESH_RANGE),
            windUnit = p[Keys.WIND]?.let { enumOrNull<WindUnit>(it) } ?: d.windUnit,
            offlineMinutes = (p[Keys.OFFLINE] ?: d.offlineMinutes).coerceIn(AppSettings.OFFLINE_RANGE),
            apiKey = p[Keys.API_KEY] ?: d.apiKey,
            stationId = p[Keys.STATION_ID]?.takeIf { it.isNotBlank() } ?: d.stationId,
            stationName = p[Keys.STATION_NAME]?.takeIf { it.isNotBlank() } ?: d.stationName,
        )
    }

    suspend fun setSource(v: SourceType) = store.edit { it[Keys.SOURCE] = v.name }
    suspend fun setRefreshMinutes(v: Int) =
        store.edit { it[Keys.REFRESH] = v.coerceIn(AppSettings.REFRESH_RANGE) }
    suspend fun setWindUnit(v: WindUnit) = store.edit { it[Keys.WIND] = v.name }
    suspend fun setOfflineMinutes(v: Int) =
        store.edit { it[Keys.OFFLINE] = v.coerceIn(AppSettings.OFFLINE_RANGE) }
    suspend fun setApiKey(v: String) = store.edit { it[Keys.API_KEY] = v.trim() }
    suspend fun setStationId(v: String) = store.edit { it[Keys.STATION_ID] = v.trim().uppercase() }
    suspend fun setStationName(v: String) = store.edit { it[Keys.STATION_NAME] = v.trim() }

    private inline fun <reified E : Enum<E>> enumOrNull(name: String): E? =
        enumValues<E>().firstOrNull { it.name == name }
}
