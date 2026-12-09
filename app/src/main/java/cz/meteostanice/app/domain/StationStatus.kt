package cz.meteostanice.app.domain

import java.time.Duration
import java.time.Instant

enum class StationStatus { ONLINE, OFFLINE }

/** Výchozí práh: bez nového měření déle než 15 minut = stanice offline. */
val DEFAULT_OFFLINE_THRESHOLD: Duration = Duration.ofMinutes(15)

/**
 * Stanice je offline, když je poslední měření starší než [threshold].
 * Měření „z budoucnosti“ (posunuté hodiny) se bere jako čerstvé.
 */
fun stationStatus(
    observedAt: Instant,
    now: Instant,
    threshold: Duration = DEFAULT_OFFLINE_THRESHOLD,
): StationStatus {
    val age = Duration.between(observedAt, now)
    return if (age > threshold) StationStatus.OFFLINE else StationStatus.ONLINE
}
