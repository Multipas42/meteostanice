package cz.meteostanice.app.domain

/**
 * Ukazatel „kolo“ – první verze podle Radka (12/2026), hranice se budou zpřesňovat.
 *
 * Barva kola podle teploty: pod 0 modrá, 0–5 žlutá, 5–20 zelená, 20–25 oranžová, nad 25 červená.
 * Kroužek: šedý; modrý když prší; červený s vykřičníkem když sněží.
 * Stanice déšť a sníh nerozliší, proto: srážky a teplota do [SNOW_MAX_C] = sníh.
 */
enum class BikeColor { BLUE, YELLOW, GREEN, ORANGE, RED, UNKNOWN }
enum class BikeRing { GREY, BLUE, RED }

data class BikeIndicator(val color: BikeColor, val ring: BikeRing, val warning: Boolean)

const val SNOW_MAX_C = 1.0

fun bikeIndicator(temperatureC: Double?, precipRateMmPerHour: Double?): BikeIndicator {
    val color = when {
        temperatureC == null -> BikeColor.UNKNOWN
        temperatureC < 0.0 -> BikeColor.BLUE
        temperatureC < 5.0 -> BikeColor.YELLOW
        temperatureC <= 20.0 -> BikeColor.GREEN
        temperatureC <= 25.0 -> BikeColor.ORANGE
        else -> BikeColor.RED
    }
    val precipitating = (precipRateMmPerHour ?: 0.0) > 0.0
    val snowing = precipitating && temperatureC != null && temperatureC <= SNOW_MAX_C
    val ring = when {
        snowing -> BikeRing.RED
        precipitating -> BikeRing.BLUE
        else -> BikeRing.GREY
    }
    return BikeIndicator(color, ring, warning = snowing)
}
