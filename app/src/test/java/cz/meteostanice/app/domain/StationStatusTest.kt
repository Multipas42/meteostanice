package cz.meteostanice.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class StationStatusTest {
    private val now = Instant.parse("2026-12-09T07:00:00Z")

    @Test fun freshIsOnline() =
        assertEquals(StationStatus.ONLINE, stationStatus(now.minusSeconds(60), now))

    @Test fun exactlyThresholdIsOnline() =
        assertEquals(StationStatus.ONLINE, stationStatus(now.minus(Duration.ofMinutes(15)), now))

    @Test fun olderIsOffline() =
        assertEquals(StationStatus.OFFLINE, stationStatus(now.minus(Duration.ofMinutes(16)), now))

    @Test fun customThreshold() =
        assertEquals(
            StationStatus.OFFLINE,
            stationStatus(now.minus(Duration.ofMinutes(6)), now, Duration.ofMinutes(5)),
        )

    @Test fun futureIsOnline() =
        assertEquals(StationStatus.ONLINE, stationStatus(now.plusSeconds(30), now))
}
