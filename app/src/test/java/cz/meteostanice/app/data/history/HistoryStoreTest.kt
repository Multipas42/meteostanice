package cz.meteostanice.app.data.history

import cz.meteostanice.app.domain.Observation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

class HistoryStoreTest {
    private fun obs(t: String) = Observation(
        stationId = "IBRNO343", observedAt = Instant.parse(t), temperatureC = -2.34, feelsLikeC = null,
        dewPointC = -3.0, humidityPercent = 94.0, windSpeedKmh = 36.0, windGustKmh = null,
        windDirectionDeg = 270.0, precipRateMmPerHour = 0.0, precipTotalMm = 1.2, pressureHpa = 1012.94,
        uvIndex = 0.0, solarRadiationWm2 = 25.1,
    )

    @Test fun rowIsCzechExcelFriendly() {
        val r = HistoryCsv.row(obs("2026-12-09T13:10:00Z"), HistoryOrigin.BACKGROUND)
        assertEquals(
            "2026-12-09T13:10:00Z;2026-12-09 14:10:00;IBRNO343;-2,3;;-3,0;94;10,0;;270;0,00;1,20;1012,9;0,0;25,1;pozadi",
            r,
        )
        assertEquals(HistoryCsv.HEADER.split(';').size, r.split(';').size)
    }

    @Test fun skipsDuplicatesAndOlder() {
        val f = File.createTempFile("historie", ".csv").apply { delete() }
        val s = HistoryStore(f)
        assertTrue(s.append(obs("2026-12-09T13:10:00Z"), HistoryOrigin.APP))
        assertFalse(s.append(obs("2026-12-09T13:10:00Z"), HistoryOrigin.BACKGROUND))
        assertTrue(s.append(obs("2026-12-09T13:15:00Z"), HistoryOrigin.BACKGROUND))
        // nová instance načte poslední čas ze souboru
        assertFalse(HistoryStore(f).append(obs("2026-12-09T13:15:00Z"), HistoryOrigin.APP))
        assertEquals(2 to Instant.parse("2026-12-09T13:10:00Z"), HistoryStore(f).summary())
        // jiná stanice se stejným časem se uloží
        assertTrue(HistoryStore(f).append(obs("2026-12-09T13:15:00Z").copy(stationId = "IBRNO816"), HistoryOrigin.APP))
        f.delete()
    }
}
