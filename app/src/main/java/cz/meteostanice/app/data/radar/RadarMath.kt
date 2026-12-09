package cz.meteostanice.app.data.radar

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan

/**
 * Čistá logika radaru bez Androidu (testovatelná): názvy souborů ČHMÚ,
 * Web Mercator a čtení TAR archivu s předpovědí.
 *
 * Data: https://opendata.chmi.cz/meteorology/weather/radar/ (popis v radar_popis_cz.pdf).
 * Sloučený obraz MAX_Z, PNG v projekci EPSG:3857, krok 5 min, rozlišení 1 km.
 */
object ChmiRadar {
    const val BASE = "https://opendata.chmi.cz/meteorology/weather/radar/composite"

    /** Rozsah PNG obrázku podle dokumentace ČHMÚ. */
    const val WEST = 11.267
    const val EAST = 20.770
    const val SOUTH = 48.047
    const val NORTH = 52.167

    /** Časy v názvech souborů bereme jako UTC (neověřeno v dokumentaci). */
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd.HHmm").withZone(ZoneOffset.UTC)

    fun observedUrl(t: Instant) = "$BASE/maxz/png/pacz2gmaps3.z_max3d.${stamp.format(t)}.0.png"

    fun forecastUrl(t: Instant) = "$BASE/fct_maxz/png/pacz2gmaps3.fct_z_max.${stamp.format(t)}.ft60s10.tar"

    /** Zaokrouhlí dolů na celých 5 minut. */
    fun floor5(t: Instant): Instant {
        val s = t.epochSecond
        return Instant.ofEpochSecond(s - s % 300)
    }
}

/** Web Mercator v rozsahu 0..1 (x zleva doprava, y shora dolů), stejně jako dlaždice map. */
object Mercator {
    fun x(lon: Double) = (lon + 180.0) / 360.0
    fun y(lat: Double): Double {
        val r = Math.toRadians(lat)
        return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0
    }

    /** Kolik jednotek Mercatoru odpovídá [km] v dané zeměpisné šířce. */
    fun kmToUnits(km: Double, lat: Double) = km / (40075.016686 * cos(Math.toRadians(lat)))
}

/** Čtvercový výřez mapy v jednotkách Mercatoru. */
data class MapWindow(val left: Double, val top: Double, val size: Double) {
    val right get() = left + size
    val bottom get() = top + size

    companion object {
        fun around(lat: Double, lon: Double, halfKm: Double): MapWindow {
            val h = Mercator.kmToUnits(halfKm, lat)
            return MapWindow(Mercator.x(lon) - h, Mercator.y(lat) - h, 2 * h)
        }
    }
}

/** Jednoduché čtení TAR (ustar): vrátí soubory v pořadí podle názvu. */
fun readTar(bytes: ByteArray): List<Pair<String, ByteArray>> {
    val out = mutableListOf<Pair<String, ByteArray>>()
    var pos = 0
    while (pos + 512 <= bytes.size) {
        val header = bytes.copyOfRange(pos, pos + 512)
        if (header.all { it == 0.toByte() }) break
        val name = String(header, 0, 100, Charsets.US_ASCII).trimEnd('\u0000').trim()
        val sizeText = String(header, 124, 12, Charsets.US_ASCII).trim('\u0000', ' ')
        val size = if (sizeText.isEmpty()) 0 else sizeText.toLong(8).toInt()
        val type = header[156].toInt().toChar()
        val start = pos + 512
        if ((type == '0' || type == '\u0000') && start + size <= bytes.size) {
            out += name to bytes.copyOfRange(start, start + size)
        }
        pos = start + ((size + 511) / 512) * 512
    }
    return out.sortedBy { it.first }
}
