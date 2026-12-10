package cz.meteostanice.app.data.history

import cz.meteostanice.app.domain.Observation
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Odkud měření přišlo: z otevřené aplikace, nebo ze sběru na pozadí. */
enum class HistoryOrigin(val label: String) { APP("aplikace"), BACKGROUND("pozadi") }

/**
 * Formát CSV pro český Excel: oddělovač středník, desetinná čárka.
 * Čas v UTC (ISO) i místní, vítr v m/s.
 */
object HistoryCsv {
    const val HEADER =
        "cas_utc;cas_mistni;stanice;teplota_c;pocitova_c;rosny_bod_c;vlhkost_pct;" +
            "vitr_ms;narazy_ms;smer_deg;srazky_mmh;srazky_dnes_mm;tlak_hpa;uv;zareni_wm2;zdroj"

    private val local = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun row(o: Observation, origin: HistoryOrigin, zone: ZoneId = ZoneId.of("Europe/Prague")): String {
        fun n(v: Double?, dec: Int = 1) = v?.let { String.format(Locale.US, "%.${dec}f", it).replace('.', ',') } ?: ""
        fun ms(kmh: Double?) = kmh?.let { it / 3.6 }
        return listOf(
            o.observedAt.toString(),
            local.format(o.observedAt.atZone(zone)),
            o.stationId,
            n(o.temperatureC), n(o.feelsLikeC), n(o.dewPointC), n(o.humidityPercent, 0),
            n(ms(o.windSpeedKmh)), n(ms(o.windGustKmh)), n(o.windDirectionDeg, 0),
            n(o.precipRateMmPerHour, 2), n(o.precipTotalMm, 2), n(o.pressureHpa), n(o.uvIndex),
            n(o.solarRadiationWm2), origin.label,
        ).joinToString(";")
    }

    /** Čas měření z řádku (první sloupec), null u hlavičky nebo poškozeného řádku. */
    fun timeOf(line: String): Instant? = runCatching { Instant.parse(line.substringBefore(';')) }.getOrNull()
}

/**
 * Historie měření v jednom CSV souboru v telefonu. Stejné měření (stejný čas)
 * se uloží jen jednou, i když ho stáhne aplikace i sběr na pozadí.
 */
class HistoryStore(val file: File) {
    /** Čas posledního uloženého měření pro každou stanici. */
    private val lastSaved = mutableMapOf<String, Instant>()
    @Volatile private var loaded = false

    @Synchronized
    fun append(o: Observation, origin: HistoryOrigin): Boolean {
        ensureLoaded()
        val last = lastSaved[o.stationId]
        if (last != null && !o.observedAt.isAfter(last)) return false
        if (!file.exists() || file.length() == 0L) file.writeText(HistoryCsv.HEADER + "\n")
        file.appendText(HistoryCsv.row(o, origin) + "\n")
        lastSaved[o.stationId] = o.observedAt
        return true
    }

    /** Počet uložených měření a čas prvního. */
    @Synchronized
    fun summary(): Pair<Int, Instant?> {
        if (!file.exists()) return 0 to null
        var count = 0
        var first: Instant? = null
        file.forEachLine { line ->
            HistoryCsv.timeOf(line)?.let {
                count++
                if (first == null) first = it
            }
        }
        return count to first
    }

    private fun ensureLoaded() {
        if (loaded) return
        if (file.exists()) {
            file.useLines { lines ->
                lines.forEach { l ->
                    val t = HistoryCsv.timeOf(l) ?: return@forEach
                    val id = l.split(';').getOrNull(2) ?: return@forEach
                    lastSaved[id] = t
                }
            }
        }
        loaded = true
    }
}
