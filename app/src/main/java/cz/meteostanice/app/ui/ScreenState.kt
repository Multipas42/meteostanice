package cz.meteostanice.app.ui

import cz.meteostanice.app.data.WeatherState
import cz.meteostanice.app.domain.DEFAULT_OFFLINE_THRESHOLD
import cz.meteostanice.app.data.forecast.ForecastState
import cz.meteostanice.app.domain.BikeIndicator
import cz.meteostanice.app.domain.SkyCondition
import cz.meteostanice.app.domain.bikeIndicator
import cz.meteostanice.app.domain.weatherIcon
import cz.meteostanice.app.domain.SolarSky
import cz.meteostanice.app.domain.StationStatus
import cz.meteostanice.app.domain.Units
import cz.meteostanice.app.domain.WindUnit
import cz.meteostanice.app.domain.compassDirection
import cz.meteostanice.app.domain.stationStatus
import cz.meteostanice.app.domain.uvLevel
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Hotové texty pro obrazovku. Čistá data bez Androidu, aby šla testovat. */
data class ScreenState(
    val stationTitle: String,
    /** null = ještě nebylo nic načteno */
    val stationOnline: Boolean?,
    val statusLine: String,
    /** Červený pruh, když se data nedaří načíst; null = vše v pořádku. Řádek 1: co se stalo. */
    val loadProblem: String?,
    /** Řádek 2: proč. */
    val loadReason: String?,
    /** Řádek 3: co dál. */
    val loadNext: String?,
    val temperature: String,
    val feelsLike: String,
    val windSpeed: String,
    val windDetail: String,
    /** Podbarvení dlaždice větru podle rychlosti. */
    val windTone: TileTone,
    /** Úhel šipky větru: kam vítr fouká (odkud + 180°); null = neznámý. */
    val windArrowDeg: Float?,
    val precipRate: String,
    val precipTotal: String,
    /** Podbarvení dlaždice srážek: prší / neprší. */
    val rainTone: TileTone,
    val pressure: String,
    val humidity: String,
    val dewPoint: String,
    val uvIndex: String,
    val uvLevel: String,
    val solar: String,
    /** Odhad oblačnosti ze záření, např. „zataženo · 16 % jasna“; prázdné když nejde určit. */
    val solarSub: String,
    /** Ikonka oblačnosti, prázdná když nejde určit. */
    val solarIcon: String,
    /** Jen slovo odhadu, např. „zataženo“. */
    val solarCondition: String = "",
    /** Jen procento, např. „14 % jasna“. */
    val solarPercent: String = "",
    val solarTone: TileTone,
    val isLoading: Boolean,
    /** Nejbližší hodiny předpovědi; prázdné když ještě není načtená. */
    val forecastRows: List<ForecastRow> = emptyList(),
    /** Stav předpovědi, když není co ukázat nebo selhala. */
    val forecastNote: String? = null,
    /** Ukazatel pro kolo pod teplotou; null bez dat. */
    val bike: BikeIndicator? = null,
    /** Pod nulou (po zaokrouhlení na desetiny) – teplota se píše tmavě modře. */
    val freezing: Boolean = false,
)

data class ForecastRow(
    val time: String,
    val icon: String,
    val temperature: String,
    val precipitation: String,
    val wind: String,
)

/** Kolik hodin předpovědi ukázat. */
const val FORECAST_ROWS = 4

/** Barva dlaždice podle hodnoty. Konkrétní odstín volí obrazovka (světlý/tmavý režim). */
enum class TileTone { NEUTRAL, GREEN, YELLOW, RED, PINK, BLUE, GREY }

/** Hranice větru pro podbarvení, v m/s (průměrná rychlost). */
const val WIND_YELLOW_FROM_MS = 5.0
const val WIND_RED_ABOVE_MS = 10.0

fun windTone(speedKmh: Double?): TileTone {
    val ms = speedKmh?.let { Units.kmhToMs(it) } ?: return TileTone.NEUTRAL
    return when {
        ms > WIND_RED_ABOVE_MS -> TileTone.RED
        ms >= WIND_YELLOW_FROM_MS -> TileTone.YELLOW
        else -> TileTone.GREEN
    }
}

/** Růžová, když právě prší (intenzita nad 0), jinak zelená. */
fun rainTone(rateMmPerHour: Double?): TileTone = when {
    rateMmPerHour == null -> TileTone.NEUTRAL
    rateMmPerHour > 0.0 -> TileTone.PINK
    else -> TileTone.GREEN
}

/** Oddělovač m/s a km/h; obrazovka ho kreslí tučně a černě. */
const val UNIT_SEPARATOR = " | "

/** Poloha IBRNO343, když ji stránka neposlala. */
private const val STATION_LAT = 49.218
private const val STATION_LON = 16.631

/** Rychlost větru textem podle zvolené jednotky; u „obojí“ m/s, [separator] a km/h. */
fun formatWind(kmh: Double?, unit: WindUnit, separator: String = UNIT_SEPARATOR): String = when (unit) {
    WindUnit.BOTH -> "${formatNumber(kmh?.let { Units.kmhToMs(it) }, 1)} m/s$separator${formatNumber(kmh, 1)} km/h"
    else -> "${formatNumber(kmh?.let { unit.fromKmh(it) }, 1)} ${unit.label}"
}

private val CS = Locale.forLanguageTag("cs-CZ")
private const val DASH = "–"
private val TIME = DateTimeFormatter.ofPattern("H:mm", CS)

/** Číslo s daným počtem desetinných míst, desetinná čárka, skutečné minus. */
fun formatNumber(value: Double?, decimals: Int): String {
    if (value == null || value.isNaN()) return DASH
    val text = String.format(CS, "%.${decimals}f", value).replace('-', '−')
    // "−0,0" nechceme
    return if (text.trimStart('−').all { it == '0' || it == ',' }) text.trimStart('−') else text
}

fun formatAge(age: Duration): String {
    val minutes = age.toMinutes().coerceAtLeast(0)
    return when {
        minutes < 1 -> "právě teď"
        minutes < 60 -> "před $minutes min"
        else -> "před ${minutes / 60} h ${minutes % 60} min"
    }
}

/**
 * Kdy je načtení dat „pozdě“: poslední úspěšné stažení je starší než
 * interval obnovy + rezerva na samotné stažení.
 */
val LOAD_GRACE: Duration = Duration.ofSeconds(30)

fun buildScreenState(
    state: WeatherState,
    stationId: String,
    stationName: String,
    now: Instant,
    refreshInterval: Duration,
    windUnit: WindUnit,
    zone: ZoneId,
    offlineThreshold: Duration = DEFAULT_OFFLINE_THRESHOLD,
    nextAttemptAt: Instant? = null,
    forecast: ForecastState? = null,
): ScreenState {
    // Měření jiné stanice (těsně po přepnutí) nezobrazovat pod názvem té nové.
    val o = state.observation?.takeIf { it.stationId == stationId }
    fun time(i: Instant) = TIME.format(i.atZone(zone))

    val late = state.fetchedAt != null &&
        Duration.between(state.fetchedAt, now) > refreshInterval.plus(LOAD_GRACE)
    val hasProblem = state.error != null || late
    val loadProblem = when {
        !hasProblem -> null
        state.fetchedAt == null -> "Data se nepodařilo načíst"
        else -> "Data se nepodařilo načíst od ${time(state.fetchedAt)}"
    }
    val loadReason = if (!hasProblem) null else state.error ?: "Data nepřišla v nastaveném intervalu."
    val loadNext = if (!hasProblem) null else buildString {
        if (nextAttemptAt != null && nextAttemptAt.isAfter(now)) append("Další pokus v ${time(nextAttemptAt)}.")
        else append("Zkouším znovu.")
        if (o != null) append(" Zobrazuju poslední načtené hodnoty.")
    }

    val online = o?.let { stationStatus(it.observedAt, now, offlineThreshold) == StationStatus.ONLINE }
    val statusLine = when {
        o == null && state.isLoading -> "Načítám…"
        o == null -> "Zatím žádná data"
        online == true -> "online · změřeno ${time(o.observedAt)} (${formatAge(Duration.between(o.observedAt, now))})"
        else -> "Stanice neposílá data od ${time(o.observedAt)} (${formatAge(Duration.between(o.observedAt, now))})"
    }

    val dir = o?.windDirectionDeg
    val dirText = dir?.let { "${compassDirection(it)} (${formatNumber(it, 0)}°)" } ?: DASH

    val sky = if (o?.solarRadiationWm2 != null && o.latitude != null && o.longitude != null) {
        SolarSky.estimate(o.solarRadiationWm2, o.latitude, o.longitude, o.observedAt)
    } else null

    val windShort = if (windUnit == WindUnit.KILOMETERS_PER_HOUR) windUnit else WindUnit.METERS_PER_SECOND
    val forecastRows = forecast?.forecast?.hours.orEmpty()
        .filter { it.time.isAfter(now) }
        .take(FORECAST_ROWS)
        .map { h ->
            ForecastRow(
                time = time(h.time),
                // noc = slunce pod obzorem v místě stanice
                icon = weatherIcon(
                    h.weatherCode,
                    night = SolarSky.elevationDeg(
                        o?.latitude ?: STATION_LAT, o?.longitude ?: STATION_LON, h.time,
                    ) < 0.0,
                ),
                temperature = "${formatNumber(h.temperatureC, 0)}°",
                precipitation = "${formatNumber(h.precipitationMm, 1)} mm",
                wind = "${formatNumber(h.windKmh?.let { windShort.fromKmh(it) }, 0)} ${windShort.label}",
            )
        }
    val forecastNote = when {
        forecastRows.isNotEmpty() -> null
        forecast?.error != null -> "Předpověď se nepodařilo načíst. ${forecast.error}"
        else -> "Načítám předpověď…"
    }

    return ScreenState(
        stationTitle = "$stationName · $stationId",
        stationOnline = online,
        statusLine = statusLine,
        loadProblem = loadProblem,
        loadReason = loadReason,
        loadNext = loadNext,
        temperature = "${formatNumber(o?.temperatureC, 1)} °C",
        feelsLike = "pocitově ${formatNumber(o?.feelsLikeC, 1)} °C",
        // u „obojí“ každá jednotka na vlastním řádku (přání Radka)
        windSpeed = formatWind(o?.windSpeedKmh, windUnit, separator = "\n"),
        windDetail = "nárazy ${formatWind(o?.windGustKmh, windUnit, separator = " · ")}\nsměr $dirText",
        windTone = windTone(o?.windSpeedKmh),
        windArrowDeg = dir?.let { ((it + 180.0) % 360.0).toFloat() },
        precipRate = "${formatNumber(o?.precipRateMmPerHour, 1)} mm/h",
        precipTotal = "dnes ${formatNumber(o?.precipTotalMm, 1)} mm",
        rainTone = rainTone(o?.precipRateMmPerHour),
        pressure = "${formatNumber(o?.pressureHpa, 1)} hPa",
        humidity = "${formatNumber(o?.humidityPercent, 0)} %",
        dewPoint = "${formatNumber(o?.dewPointC, 1)} °C",
        uvIndex = formatNumber(o?.uvIndex, 0),
        uvLevel = o?.uvIndex?.let { uvLevel(it) } ?: "",
        solar = "${formatNumber(o?.solarRadiationWm2, 1)} W/m²",
        solarSub = sky?.let { e -> skyLabel(e, ::time) + (e.percentOfClear?.let { " · $it % jasna" } ?: "") } ?: "",
        solarIcon = sky?.condition?.icon ?: "",
        solarCondition = sky?.let { skyLabel(it, ::time) } ?: "",
        solarPercent = sky?.percentOfClear?.let { "$it % jasna" } ?: "",
        solarTone = when (sky?.condition) {
            SkyCondition.SUNNY -> TileTone.YELLOW
            SkyCondition.PARTLY -> TileTone.BLUE
            SkyCondition.OVERCAST -> TileTone.GREY
            SkyCondition.SUNSET, SkyCondition.SUNRISE -> TileTone.YELLOW
            SkyCondition.DUSK, SkyCondition.DAWN, SkyCondition.NIGHT, null -> TileTone.NEUTRAL
        },
        isLoading = state.isLoading,
        forecastRows = forecastRows,
        forecastNote = forecastNote,
        bike = o?.let { bikeIndicator(it.temperatureC, it.precipRateMmPerHour) },
        freezing = o?.temperatureC?.let { it < -0.05 } == true,
    )
}

/** Popisek stavu oblohy; u východu a západu i s časem („zapadá v 15:58“). */
internal fun skyLabel(e: cz.meteostanice.app.domain.SkyEstimate, time: (java.time.Instant) -> String): String =
    when (e.condition) {
        SkyCondition.SUNSET, SkyCondition.SUNRISE ->
            e.eventTime?.let { "${e.condition.label} v ${time(it)}" } ?: e.condition.label
        else -> e.condition.label
    }
