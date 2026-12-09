package cz.meteostanice.app.data.page

import cz.meteostanice.app.data.FailureReason
import cz.meteostanice.app.data.WeatherSourceException
import cz.meteostanice.app.domain.Observation
import cz.meteostanice.app.domain.Units
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Čte aktuální hodnoty z HTML veřejné stránky stanice.
 *
 * Stránka (stav 12/2026) má hodnoty v atributech značek, např.
 * `<temp-widget-view data-unit="m" data-temp="-1.8" data-feels-like="-1.8">`
 * a čas měření v `<pws-status data-obs-time-utc="Wed Dec 09 2026 08:03:16 GMT+0000 (…)">`.
 *
 * Jednotky určuje `data-unit`: `m` metrické (°C, km/h, mm, hPa),
 * `e` imperiální (°F, mph, in, inHg), `h` britské (°C, mph, mm, hPa).
 * Jaké jednotky stránka pošle, záleží na požadavku, proto se převádí podle atributu.
 */
class StationPageParser {

    fun parse(html: String, stationId: String, now: Instant): Observation {
        val status = tag(html, "pws-status")
            ?: throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Chybí stav stanice")
        val temp = tag(html, "temp-widget-view")
            ?: throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Chybí teplota")
        val humidity = tag(html, "humidity-widget-view")
        val wind = tag(html, "wind-widget-view")
        val rain = tag(html, "rain-widget-view")
        val pressure = tag(html, "pressure-widget-view")
        val uv = tag(html, "uv-widget-view")
        val solar = tag(html, "solar-radiation-widget-view")
        val map = tag(html, "wundermap-view")

        val unit = temp["data-unit"] ?: "e"
        if (unit !in setOf("e", "m", "h")) {
            throw WeatherSourceException(FailureReason.PAGE_CHANGED, "Neznámé jednotky: $unit")
        }
        val imperialTemp = unit == "e"
        val imperialWind = unit == "e" || unit == "h"
        val imperialRainPressure = unit == "e"

        fun t(v: Double?) = v?.let { if (imperialTemp) Units.fahrenheitToCelsius(it) else it }
        fun w(v: Double?) = v?.let { if (imperialWind) Units.mphToKmh(it) else it }
        fun mm(v: Double?) = v?.let { if (imperialRainPressure) Units.inchesToMm(it) else it }
        fun hpa(v: Double?) = v?.let { if (imperialRainPressure) Units.inHgToHpa(it) else it }

        val observedAt = status["data-obs-time-utc"]?.let(::parseObsTime) ?: now

        return Observation(
            stationId = stationId,
            observedAt = observedAt,
            temperatureC = t(temp.num("data-temp")),
            feelsLikeC = t(temp.num("data-feels-like")),
            dewPointC = t(humidity?.num("data-dew-point")),
            humidityPercent = humidity?.num("data-humidity"),
            windSpeedKmh = w(wind?.num("data-wind-speed")),
            windGustKmh = w(wind?.num("data-wind-gust")),
            windDirectionDeg = wind?.num("data-wind-dir"),
            precipRateMmPerHour = mm(rain?.num("data-precip-rate")),
            precipTotalMm = mm(rain?.num("data-precip-total")),
            pressureHpa = hpa(pressure?.num("data-pressure")),
            uvIndex = uv?.num("data-uv"),
            solarRadiationWm2 = solar?.num("data-solar-radiation"),
            latitude = map?.num("data-latitude"),
            longitude = map?.num("data-longitude"),
        )
    }

    /** Atributy první značky daného jména, nebo null když na stránce není. */
    private fun tag(html: String, name: String): Map<String, String>? {
        val match = Regex("<$name\\b([^>]*)>").find(html) ?: return null
        return ATTR.findAll(match.groupValues[1])
            .associate { it.groupValues[1] to unescape(it.groupValues[2]) }
    }

    private fun Map<String, String>.num(key: String): Double? =
        this[key]?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun unescape(s: String) = s
        .replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    /** „Wed Dec 09 2026 08:03:16 GMT+0000 (Coordinated Universal Time)“ → Instant. */
    internal fun parseObsTime(text: String): Instant? {
        val m = OBS_TIME.find(text) ?: return null
        return try {
            val local = ZonedDateTime.parse(
                "${m.groupValues[1]} ${m.groupValues[2]}",
                DateTimeFormatter.ofPattern("MMM dd yyyy HH:mm:ss", Locale.US).withZone(ZoneOffset.UTC),
            )
            val offset = m.groupValues[3]
            val sign = if (offset[0] == '-') -1 else 1
            val minutes = sign * (offset.substring(1, 3).toInt() * 60 + offset.substring(3, 5).toInt())
            local.toInstant().minusSeconds(minutes * 60L)
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        val ATTR = Regex("([a-zA-Z0-9-]+)=\"([^\"]*)\"")
        val OBS_TIME = Regex("""\w{3} (\w{3} \d{2} \d{4}) (\d{2}:\d{2}:\d{2}) GMT([+-]\d{4})""")
    }
}
