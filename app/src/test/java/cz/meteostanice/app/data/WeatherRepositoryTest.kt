package cz.meteostanice.app.data

import cz.meteostanice.app.domain.Observation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class WeatherRepositoryTest {
    private val now = Instant.parse("2026-12-09T07:00:00Z")

    /** Zdroj, který napoprvé uspěje a pak selže. */
    private class FlakySource(private val ok: WeatherSource) : WeatherSource {
        var calls = 0
        override suspend fun fetchCurrent(stationId: String): Observation {
            calls++
            if (calls > 1) throw WeatherSourceException(FailureReason.TIMEOUT, "test")
            return ok.fetchCurrent(stationId)
        }
    }

    @Test fun refreshLoadsObservation() = runTest {
        val repo = WeatherRepository(FakeWeatherSource { now }, "IBRNO343") { now }
        repo.refresh()
        val s = repo.state.value
        assertEquals("IBRNO343", s.observation?.stationId)
        assertEquals(-2.3, s.observation?.temperatureC!!, 0.001)
        assertEquals(now, s.fetchedAt)
        assertNull(s.error)
        assertFalse(s.isLoading)
    }

    @Test fun errorKeepsLastObservation() = runTest {
        val repo = WeatherRepository(FlakySource(FakeWeatherSource { now }), "IBRNO343") { now }
        repo.refresh()
        repo.refresh()
        val s = repo.state.value
        assertNotNull(s.observation)
        assertEquals("Weather Underground neodpovídá.", s.error)
        assertFalse(s.isLoading)
    }
}
