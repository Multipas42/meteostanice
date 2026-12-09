package cz.meteostanice.app.domain

import kotlin.math.roundToInt

/** Převody z imperiálních jednotek (veřejná stránka) do metrických. */
object Units {
    fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0
    fun mphToKmh(mph: Double): Double = mph * 1.609344
    fun inHgToHpa(inHg: Double): Double = inHg * 33.8638866667
    fun inchesToMm(inches: Double): Double = inches * 25.4
    fun kmhToMs(kmh: Double): Double = kmh / 3.6
}

/** Jednotka větru na displeji, volí se v Nastavení. */
enum class WindUnit(val label: String) {
    METERS_PER_SECOND("m/s"),
    KILOMETERS_PER_HOUR("km/h"),
    /** m/s velkým písmem a vedle km/h */
    BOTH("obojí");

    /** Model drží vítr v km/h, tady se převede pro zobrazení (u BOTH hlavní hodnota v m/s). */
    fun fromKmh(kmh: Double): Double = when (this) {
        METERS_PER_SECOND, BOTH -> Units.kmhToMs(kmh)
        KILOMETERS_PER_HOUR -> kmh
    }
}

/** Český zkrácený směr větru (S = sever) pro úhel ve stupních, 8 směrů. */
fun compassDirection(degrees: Double): String {
    val names = listOf("S", "SV", "V", "JV", "J", "JZ", "Z", "SZ")
    val normalized = ((degrees % 360.0) + 360.0) % 360.0
    val index = (normalized / 45.0).roundToInt() % 8
    return names[index]
}

/** Slovní stupeň UV indexu podle stupnice WHO. */
fun uvLevel(uvIndex: Double): String = when {
    uvIndex < 3.0 -> "nízký"
    uvIndex < 6.0 -> "střední"
    uvIndex < 8.0 -> "vysoký"
    uvIndex < 11.0 -> "velmi vysoký"
    else -> "extrémní"
}
