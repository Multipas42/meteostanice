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
    /** Slunce pod 5°, ale ještě nad obzorem – odpoledne (k popisku se přidá čas západu). */
    SUNSET("zapadá", "🌇"),
    /** Slunce pod 5°, ale už nad obzorem – ráno (k popisku se přidá čas východu). */
    SUNRISE("vyšlo", "🌅"),
    /** Po západu, slunce do 6° pod obzorem (občanský soumrak). */
    DUSK("soumrak", "🌆"),
    /** Před východem, slunce do 6° pod obzorem. */
    DAWN("svítání", "🌄"),
    NIGHT("noc", "🌙"),
}

data class SkyEstimate(
    val condition: SkyCondition,
    /** Naměřeno v % toho, co by svítilo za jasna; null v noci. */
    val percentOfClear: Int?,
    /** U SUNSET čas západu, u SUNRISE čas východu slunce. */
    val eventTime: Instant? = null,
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
    /** Východ / západ: horní okraj slunce na obzoru (s lomem světla). */
    const val HORIZON_DEG = -0.833
    /** Konec občanského soumraku. */
    const val TWILIGHT_DEG = -6.0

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

    /**
     * Čas, kdy výška slunce protne [targetDeg], hledaný od [from] dopředu (forward)
     * nebo dozadu, nejvýš 8 hodin. Null, když k tomu v tom okně nedojde.
     */
    fun crossing(latDeg: Double, lonDeg: Double, from: Instant, targetDeg: Double, forward: Boolean): Instant? {
        val span = if (forward) 8 * 3600L else -8 * 3600L
        var a = from
        var b = from.plusSeconds(span)
        val fa = elevationDeg(latDeg, lonDeg, a) - targetDeg
        val fb = elevationDeg(latDeg, lonDeg, b) - targetDeg
        if (fa * fb > 0) return null
        repeat(30) {
            val mid = Instant.ofEpochSecond((a.epochSecond + b.epochSecond) / 2)
            val fm = elevationDeg(latDeg, lonDeg, mid) - targetDeg
            if (fm * fa > 0) a = mid else b = mid
        }
        return b
    }

    fun estimate(measuredWm2: Double, latDeg: Double, lonDeg: Double, time: Instant): SkyEstimate {
        val elev = elevationDeg(latDeg, lonDeg, time)
        if (elev < MIN_ELEVATION_DEG) {
            // ráno slunce stoupá, odpoledne klesá
            val rising = elevationDeg(latDeg, lonDeg, time.plusSeconds(600)) > elev
            return when {
                elev >= HORIZON_DEG -> if (rising) {
                    SkyEstimate(SkyCondition.SUNRISE, null, crossing(latDeg, lonDeg, time, HORIZON_DEG, forward = false))
                } else {
                    SkyEstimate(SkyCondition.SUNSET, null, crossing(latDeg, lonDeg, time, HORIZON_DEG, forward = true))
                }
                elev >= TWILIGHT_DEG -> SkyEstimate(if (rising) SkyCondition.DAWN else SkyCondition.DUSK, null)
                else -> SkyEstimate(SkyCondition.NIGHT, null)
            }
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
