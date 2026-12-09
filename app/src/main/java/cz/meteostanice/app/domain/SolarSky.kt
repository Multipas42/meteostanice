package cz.meteostanice.app.domain

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** Odhad oblačnosti ze slunečního záření. */
enum class SkyCondition(val label: String, val icon: String) {
    SUNNY("slunečno", "☀️"),
    PARTLY("polojasno", "⛅"),
    OVERCAST("zataženo", "☁️"),
    NIGHT("noc / soumrak", "🌙"),
}

data class SkyEstimate(
    val condition: SkyCondition,
    /** Naměřeno v % toho, co by svítilo za jasna; null v noci. */
    val percentOfClear: Int?,
)

/**
 * Porovná naměřené záření s modelem jasné oblohy pro polohu stanice a čas.
 * Hranice 70 % a 30 % jsou výchozí odhad, Radek je bude ověřovat pozorováním.
 */
object SolarSky {
    const val SUNNY_FROM = 0.70
    const val PARTLY_FROM = 0.30
    /** Pod touto výškou slunce (°) je odhad nespolehlivý. */
    const val MIN_ELEVATION_DEG = 5.0

    /** Kosinus zenitového úhlu slunce (= sinus výšky nad obzorem), přibližné vzorce NOAA. */
    fun cosZenith(latDeg: Double, lonDeg: Double, time: Instant): Double {
        val utc = time.atOffset(ZoneOffset.UTC)
        val hours = utc.hour + utc.minute / 60.0 + utc.second / 3600.0
        val g = 2 * PI / 365 * (utc.dayOfYear - 1 + (hours - 12) / 24)
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) -
            0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val trueSolarMinutes = hours * 60 + eqTime + 4 * lonDeg
        val hourAngle = Math.toRadians(trueSolarMinutes / 4 - 180)
        val lat = Math.toRadians(latDeg)
        return sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(hourAngle)
    }

    fun elevationDeg(latDeg: Double, lonDeg: Double, time: Instant): Double =
        Math.toDegrees(asin(cosZenith(latDeg, lonDeg, time).coerceIn(-1.0, 1.0)))

    /** Záření za jasné oblohy, W/m² (Haurwitzův model). */
    fun clearSkyWm2(latDeg: Double, lonDeg: Double, time: Instant): Double {
        val cz = cosZenith(latDeg, lonDeg, time)
        return if (cz <= 0) 0.0 else 1098.0 * cz * exp(-0.057 / cz)
    }

    fun estimate(measuredWm2: Double, latDeg: Double, lonDeg: Double, time: Instant): SkyEstimate {
        if (elevationDeg(latDeg, lonDeg, time) < MIN_ELEVATION_DEG) {
            return SkyEstimate(SkyCondition.NIGHT, null)
        }
        val ratio = measuredWm2 / clearSkyWm2(latDeg, lonDeg, time)
        val condition = when {
            ratio > SUNNY_FROM -> SkyCondition.SUNNY
            ratio >= PARTLY_FROM -> SkyCondition.PARTLY
            else -> SkyCondition.OVERCAST
        }
        return SkyEstimate(condition, (ratio * 100).roundToInt())
    }
}
