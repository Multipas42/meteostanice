package cz.meteostanice.app.settings

import cz.meteostanice.app.domain.WindUnit
import java.time.Duration

/** Odkud aplikace bere data. */
enum class SourceType(val label: String, val available: Boolean) {
    DEMO("Ukázková data", true),
    PUBLIC_PAGE("Veřejná stránka stanice", true),
    API("API s klíčem (později)", false),
}

/** Jedna sledovaná stanice: popisek přepínače (Doma, Práce, Chata…), ID na WU a název. */
data class Station(val label: String, val id: String, val name: String = "") {
    /** Název k zobrazení; když ho stanice nemá, použije se ID. */
    val displayName: String get() = name.ifBlank { id }
}

/** Uložení seznamu stanic do jednoho textu (řádek = stanice, pole oddělená tabulátorem). */
object StationCodec {
    fun encode(list: List<Station>): String =
        list.joinToString("\n") { listOf(it.label, it.id, it.name).joinToString("\t") { f -> f.replace('\t', ' ').replace('\n', ' ') } }

    fun decode(text: String): List<Station> = text.lines().mapNotNull { line ->
        val f = line.split('\t')
        val id = f.getOrNull(1)?.trim()?.uppercase().orEmpty()
        if (id.isEmpty()) null else Station(f[0].trim().ifEmpty { id }, id, f.getOrNull(2)?.trim().orEmpty())
    }
}

/** Vše, co jde nastavit bez zásahu do kódu. Ukládá se v telefonu. */
data class AppSettings(
    val source: SourceType = SourceType.PUBLIC_PAGE,
    val refreshMinutes: Int = DEFAULT_REFRESH_MINUTES,
    val windUnit: WindUnit = WindUnit.METERS_PER_SECOND,
    val offlineMinutes: Int = DEFAULT_OFFLINE_MINUTES,
    val apiKey: String = "",
    /** Sledované stanice (nejméně jedna); [selected] je ta, která se právě zobrazuje. */
    val stations: List<Station> = DEFAULT_STATIONS,
    val selected: Int = 0,
    /** Tablet: jas ztlumené obrazovky v % (stolní režim). */
    val dimPercent: Int = DEFAULT_DIM_PERCENT,
) {
    val station: Station get() = stations.getOrElse(selected) { stations.first() }
    val stationId: String get() = station.id
    val stationName: String get() = station.displayName

    val refreshInterval: Duration get() = Duration.ofMinutes(refreshMinutes.toLong())
    val offlineThreshold: Duration get() = Duration.ofMinutes(offlineMinutes.toLong())

    companion object {
        /** Telefon 5 min, tablet 10 min (přání Radka) – viz productFlavors. */
        const val DEFAULT_REFRESH_MINUTES = cz.meteostanice.app.BuildConfig.DEFAULT_REFRESH_MINUTES
        val REFRESH_RANGE = 2..60
        const val DEFAULT_OFFLINE_MINUTES = 15
        /** Stolní režim tabletu: ztlumení na 20–40 % (přání Radka), výchozí 30 %. */
        const val DEFAULT_DIM_PERCENT = 30
        val DIM_RANGE = 5..60
        val OFFLINE_RANGE = 5..120
        const val DEFAULT_STATION_ID = "IBRNO343"
        const val DEFAULT_STATION_NAME = "Slezak Hill"
        const val MAX_STATIONS = 8
        /** Popisek první stanice (přání Radka 1. 1. 2027); dřív se jmenovala [OLD_HOME_LABEL]. */
        const val HOME_LABEL = "Doma"
        const val OLD_HOME_LABEL = "Domov"
        /** Doma = stanice kamaráda, Práce = nejbližší veřejná stanice u Jahodové (přání Radka). */
        val DEFAULT_STATIONS = listOf(
            Station(HOME_LABEL, DEFAULT_STATION_ID, DEFAULT_STATION_NAME),
            Station("Práce", "IBRNO816", ""),
            Station("Luha", "IPOZLO9", "Luha"),
            Station("Okrou", "IJIHLA105", "Okrou"),
        )
        /** Zvýšit, když přibudou výchozí stanice – doplní se i těm, kdo už seznam uložili. */
        const val DEFAULTS_VERSION = 3
        /** Vyměněné stanice: stará → nová (IJIHLA59 neměla všechna čidla). */
        val REPLACED_IDS = mapOf("IJIHLA59" to "IJIHLA105")
    }
}
